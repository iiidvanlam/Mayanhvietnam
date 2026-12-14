package com.mayanhvietnam.desktop;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Lớp truy cập cơ sở dữ liệu MySQL thuần JDBC (Connection, PreparedStatement, CallableStatement, Transaction).
 * Hỗ trợ đầy đủ 4 chế độ truy cập: Khách vãng lai (guest), Khách hàng (customer), Nhân viên (staff) và Quản trị viên (admin).
 */
public final class DatabaseClient {
    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter ORDER_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final Type STRING_LIST_TYPE = new TypeToken<List<String>>() {}.getType();
    private static final Type STRING_MAP_TYPE = new TypeToken<LinkedHashMap<String, String>>() {}.getType();
    private static final int PBKDF2_ITERATIONS = 65536;
    private static final int PBKDF2_KEY_BITS = 256;

    private final DatabaseConfig config;
    private final Gson gson = new Gson();
    private final SecureRandom random = new SecureRandom();
    private UserSession session;

    public DatabaseClient(DatabaseConfig config) {
        this.config = config;
    }

    public DatabaseConfig config() { return config; }

    public String currentUserId() { return session == null ? null : session.userId(); }

    public UserSession session() { return session; }

    public boolean isAuthenticated() { return session != null && !session.isGuest() && session.userId() != null; }

    /** Kiểm tra kết nối tới MySQL khi khởi động phần mềm. */
    public void testConnection() throws IOException {
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT 1");
             ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) throw new IOException("MySQL không phản hồi.");
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    // ------------------------------------------------------------------ Đăng nhập & Đăng ký

    public UserSession signIn(String email, String password) throws IOException {
        String cleanEmail = nonNull(email).trim().toLowerCase(Locale.ROOT);
        if (cleanEmail.isBlank() || password == null || password.isEmpty()) {
            throw new IOException("Vui lòng nhập đầy đủ email và mật khẩu.");
        }
        String sql = "SELECT id, email, password_hash, full_name, phone, salutation, default_address, role "
                + "FROM users WHERE LOWER(email) = ? LIMIT 1";
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, cleanEmail);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new IOException("Email hoặc mật khẩu không đúng.");
                }
                String storedHash = rs.getString("password_hash");
                if (!verifyPassword(password, storedHash)) {
                    throw new IOException("Email hoặc mật khẩu không đúng.");
                }
                session = new UserSession(
                        rs.getString("id"),
                        nonNull(rs.getString("email")),
                        nonNull(rs.getString("full_name")),
                        nonNull(rs.getString("phone")),
                        blankDefault(rs.getString("salutation"), "Anh"),
                        nonNull(rs.getString("default_address")),
                        blankDefault(rs.getString("role"), "customer"));
                return session;
            }
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    public SignUpResult signUp(String email, String password, String fullName, String phone) throws IOException {
        String cleanEmail = nonNull(email).trim().toLowerCase(Locale.ROOT);
        if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
            throw new IOException("Email không hợp lệ.");
        }
        if (password == null || password.length() < 6) {
            throw new IOException("Mật khẩu cần tối thiểu 6 ký tự.");
        }
        String id = UUID.randomUUID().toString();
        String hash = hashPassword(password);
        String sql = "INSERT INTO users (id, email, password_hash, full_name, phone, salutation, default_address, role) "
                + "VALUES (?, ?, ?, ?, ?, 'Anh', '', 'customer')";
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, id);
            ps.setString(2, cleanEmail);
            ps.setString(3, hash);
            ps.setString(4, nonNull(fullName).trim());
            ps.setString(5, nonNull(phone).trim());
            ps.executeUpdate();
            session = new UserSession(id, cleanEmail, nonNull(fullName).trim(), nonNull(phone).trim(), "Anh", "", "customer");
            return new SignUpResult(session, false);
        } catch (SQLException e) {
            if (e.getErrorCode() == 1062) {
                throw new IOException("Email này đã được đăng ký trước đó.");
            }
            throw wrapSql(e);
        }
    }

    public UserSession enterGuestMode() {
        session = UserSession.guest();
        return session;
    }

    public void signOut() {
        session = null;
    }

    public record SignUpResult(UserSession session, boolean needsEmailConfirmation) {}

    public record PasswordResetChallenge(String email, String fullName, String otpCode, int expiresInMinutes) {}

    public record PasswordResetDelivery(String email, String fullName, int expiresInMinutes) {}

    /**
     * Bước 1 Quên mật khẩu qua Gmail SMTP: xác minh email tồn tại trong MySQL, sinh mã OTP 6 chữ số
     * (lưu bản băm PBKDF2 vào bảng password_resets, hạn 5 phút), gửi email thật qua Gmail SMTP rồi mới commit.
     * Không bao giờ trả mã OTP thuần về giao diện.
     */
    public PasswordResetDelivery sendPasswordResetOtpEmail(String email) throws IOException {
        String cleanEmail = nonNull(email).trim().toLowerCase(Locale.ROOT);
        if (cleanEmail.isBlank() || !cleanEmail.contains("@") || !cleanEmail.contains(".")) {
            throw new IOException("Vui lòng nhập địa chỉ email hợp lệ đã đăng ký.");
        }
        DatabaseConfig.SmtpConfig smtp = DatabaseConfig.loadSmtpConfig();
        if (!smtp.isConfigured()) {
            throw new IOException(
                    "Chưa cấu hình tài khoản Gmail gửi OTP trong tệp local.properties.\n"
                    + "Hãy mở tệp d:\\MayAnh\\local.properties và điền:\n"
                    + "  SMTP_EMAIL=email_cua_ban@gmail.com\n"
                    + "  SMTP_APP_PASSWORD=mat_khau_ung_dung_16_ky_tu\n"
                    + "(Tạo App Password tại: myaccount.google.com/apppasswords sau khi bật Xác minh 2 bước).");
        }
        try (Connection conn = openConnection()) {
            conn.setAutoCommit(false);
            try {
                String userId;
                String fullName;
                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT id, full_name FROM users WHERE LOWER(email) = ? LIMIT 1 FOR UPDATE")) {
                    ps.setString(1, cleanEmail);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            throw new IOException("Không tìm thấy tài khoản nào khớp với email này.");
                        }
                        userId = rs.getString("id");
                        fullName = nonNull(rs.getString("full_name"));
                    }
                }

                try (PreparedStatement inv = conn.prepareStatement(
                        "UPDATE password_resets SET used_at = ? WHERE user_id = ? AND used_at IS NULL")) {
                    inv.setTimestamp(1, Timestamp.valueOf(LocalDateTime.now(VIETNAM)));
                    inv.setString(2, userId);
                    inv.executeUpdate();
                }

                String otp = String.format("%06d", random.nextInt(1_000_000));
                String otpHash = hashPassword(otp);
                LocalDateTime expiresAt = LocalDateTime.now(VIETNAM).plusMinutes(5);
                try (PreparedStatement ins = conn.prepareStatement(
                        "INSERT INTO password_resets (user_id, otp_hash, attempts, expires_at) VALUES (?, ?, 0, ?)")) {
                    ins.setString(1, userId);
                    ins.setString(2, otpHash);
                    ins.setTimestamp(3, Timestamp.valueOf(expiresAt));
                    ins.executeUpdate();
                }

                OtpMailService.sendPasswordResetOtp(smtp, cleanEmail, fullName, otp, 5);
                conn.commit();
                return new PasswordResetDelivery(cleanEmail, fullName, 5);
            } catch (Exception ex) {
                conn.rollback();
                if (ex instanceof IOException ioe) throw ioe;
                if (ex instanceof SQLException sqle) throw wrapSql(sqle);
                throw new IOException(ex.getMessage(), ex);
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    /**
     * Bước 1 Quên mật khẩu (xác minh nội bộ dùng cho kiểm thử tự động): xác minh Email + SĐT,
     * sinh mã OTP 6 chữ số có hạn 5 phút và lưu bản băm PBKDF2 vào bảng password_resets trên MySQL.
     */
    public PasswordResetChallenge requestPasswordReset(String email, String phone) throws IOException {
        String cleanEmail = nonNull(email).trim().toLowerCase(Locale.ROOT);
        String cleanPhone = normalizePhone(phone);
        if (cleanEmail.isBlank() || cleanPhone.isBlank()) {
            throw new IOException("Vui lòng nhập đầy đủ Email và Số điện thoại đã đăng ký.");
        }
        try (Connection conn = openConnection()) {
            conn.setAutoCommit(false);
            try {
                String userId;
                String storedPhone;
                String fullName;
                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT id, full_name, phone FROM users WHERE LOWER(email) = ? LIMIT 1 FOR UPDATE")) {
                    ps.setString(1, cleanEmail);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            throw new IOException("Không tìm thấy tài khoản nào khớp với email này.");
                        }
                        userId = rs.getString("id");
                        fullName = nonNull(rs.getString("full_name"));
                        storedPhone = normalizePhone(rs.getString("phone"));
                    }
                }
                if (storedPhone.isBlank()) {
                    throw new IOException("Tài khoản này chưa cập nhật số điện thoại. Vui lòng liên hệ Quản trị viên để đặt lại mật khẩu.");
                }
                if (!storedPhone.equals(cleanPhone)) {
                    throw new IOException("Số điện thoại không khớp với hồ sơ tài khoản đã đăng ký.");
                }

                // Vô hiệu hóa các mã OTP cũ chưa sử dụng của tài khoản này
                try (PreparedStatement inv = conn.prepareStatement(
                        "UPDATE password_resets SET used_at = ? WHERE user_id = ? AND used_at IS NULL")) {
                    inv.setTimestamp(1, Timestamp.valueOf(LocalDateTime.now(VIETNAM)));
                    inv.setString(2, userId);
                    inv.executeUpdate();
                }

                String otp = String.format("%06d", random.nextInt(1_000_000));
                String otpHash = hashPassword(otp);
                LocalDateTime expiresAt = LocalDateTime.now(VIETNAM).plusMinutes(5);
                try (PreparedStatement ins = conn.prepareStatement(
                        "INSERT INTO password_resets (user_id, otp_hash, attempts, expires_at) VALUES (?, ?, 0, ?)")) {
                    ins.setString(1, userId);
                    ins.setString(2, otpHash);
                    ins.setTimestamp(3, Timestamp.valueOf(expiresAt));
                    ins.executeUpdate();
                }

                conn.commit();
                return new PasswordResetChallenge(cleanEmail, fullName, otp, 5);
            } catch (Exception ex) {
                conn.rollback();
                if (ex instanceof IOException ioe) throw ioe;
                if (ex instanceof SQLException sqle) throw wrapSql(sqle);
                throw new IOException(ex.getMessage(), ex);
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    /**
     * Bước 2 Quên mật khẩu: Kiểm tra mã OTP 6 chữ số (còn hạn, chưa dùng, không vượt quá 5 lần thử),
     * băm mật khẩu mới bằng PBKDF2-SHA256 và cập nhật trong Transaction MySQL.
     */
    public void resetPasswordWithOtp(String email, String otpCode, String newPassword) throws IOException {
        String cleanEmail = nonNull(email).trim().toLowerCase(Locale.ROOT);
        String cleanOtp = nonNull(otpCode).trim();
        if (cleanEmail.isBlank() || cleanOtp.isBlank()) {
            throw new IOException("Vui lòng nhập đầy đủ Email và mã OTP 6 chữ số.");
        }
        if (newPassword == null || newPassword.length() < 6) {
            throw new IOException("Mật khẩu mới cần tối thiểu 6 ký tự.");
        }

        try (Connection conn = openConnection()) {
            conn.setAutoCommit(false);
            try {
                String userId;
                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT id FROM users WHERE LOWER(email) = ? LIMIT 1 FOR UPDATE")) {
                    ps.setString(1, cleanEmail);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) throw new IOException("Không tìm thấy tài khoản tương ứng.");
                        userId = rs.getString("id");
                    }
                }

                long resetId;
                String otpHash;
                int attempts;
                Timestamp expiresTs;
                String selOtp = "SELECT id, otp_hash, attempts, expires_at FROM password_resets "
                        + "WHERE user_id = ? AND used_at IS NULL ORDER BY id DESC LIMIT 1 FOR UPDATE";
                try (PreparedStatement ps = conn.prepareStatement(selOtp)) {
                    ps.setString(1, userId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            throw new IOException("Chưa có yêu cầu đặt lại mật khẩu hợp lệ hoặc mã OTP đã được sử dụng.");
                        }
                        resetId = rs.getLong("id");
                        otpHash = rs.getString("otp_hash");
                        attempts = rs.getInt("attempts");
                        expiresTs = rs.getTimestamp("expires_at");
                    }
                }

                LocalDateTime now = LocalDateTime.now(VIETNAM);
                if (expiresTs == null || now.isAfter(expiresTs.toLocalDateTime())) {
                    try (PreparedStatement exp = conn.prepareStatement("UPDATE password_resets SET used_at = ? WHERE id = ?")) {
                        exp.setTimestamp(1, Timestamp.valueOf(now));
                        exp.setLong(2, resetId);
                        exp.executeUpdate();
                    }
                    conn.commit();
                    throw new IOException("Mã OTP đã hết hạn (quá 5 phút). Vui lòng yêu cầu gửi lại mã mới.");
                }

                if (attempts >= 5) {
                    try (PreparedStatement exp = conn.prepareStatement("UPDATE password_resets SET used_at = ? WHERE id = ?")) {
                        exp.setTimestamp(1, Timestamp.valueOf(now));
                        exp.setLong(2, resetId);
                        exp.executeUpdate();
                    }
                    conn.commit();
                    throw new IOException("Bạn đã nhập sai mã OTP quá 5 lần. Vui lòng yêu cầu mã mới.");
                }

                if (!verifyPassword(cleanOtp, otpHash)) {
                    int nextAttempts = attempts + 1;
                    boolean exhausted = nextAttempts >= 5;
                    String updErr = exhausted
                            ? "UPDATE password_resets SET attempts = ?, used_at = ? WHERE id = ?"
                            : "UPDATE password_resets SET attempts = ? WHERE id = ?";
                    try (PreparedStatement ps = conn.prepareStatement(updErr)) {
                        ps.setInt(1, nextAttempts);
                        if (exhausted) {
                            ps.setTimestamp(2, Timestamp.valueOf(now));
                            ps.setLong(3, resetId);
                        } else {
                            ps.setLong(2, resetId);
                        }
                        ps.executeUpdate();
                    }
                    conn.commit();
                    int left = Math.max(0, 5 - nextAttempts);
                    throw new IOException(exhausted
                            ? "Mã OTP không đúng và đã quá 5 lần thử. Vui lòng yêu cầu mã mới."
                            : "Mã OTP không đúng (còn " + left + " lần thử).");
                }

                String newHash = hashPassword(newPassword);
                try (PreparedStatement updUser = conn.prepareStatement("UPDATE users SET password_hash = ? WHERE id = ?")) {
                    updUser.setString(1, newHash);
                    updUser.setString(2, userId);
                    updUser.executeUpdate();
                }
                try (PreparedStatement markUsed = conn.prepareStatement("UPDATE password_resets SET used_at = ? WHERE id = ?")) {
                    markUsed.setTimestamp(1, Timestamp.valueOf(now));
                    markUsed.setLong(2, resetId);
                    markUsed.executeUpdate();
                }

                conn.commit();
            } catch (Exception ex) {
                try { conn.rollback(); } catch (SQLException ignored) {}
                if (ex instanceof IOException ioe) throw ioe;
                if (ex instanceof SQLException sqle) throw wrapSql(sqle);
                throw new IOException(ex.getMessage(), ex);
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    /** Đổi mật khẩu cho tài khoản đang đăng nhập (Khách hàng, Nhân viên hoặc Quản trị viên). */
    public void changePassword(String currentPassword, String newPassword) throws IOException {
        requireAuthenticated();
        if (currentPassword == null || currentPassword.isEmpty()) {
            throw new IOException("Vui lòng nhập mật khẩu hiện tại.");
        }
        if (newPassword == null || newPassword.length() < 6) {
            throw new IOException("Mật khẩu mới cần tối thiểu 6 ký tự.");
        }
        if (newPassword.equals(currentPassword)) {
            throw new IOException("Mật khẩu mới phải khác mật khẩu hiện tại.");
        }
        try (Connection conn = openConnection()) {
            String storedHash;
            try (PreparedStatement ps = conn.prepareStatement("SELECT password_hash FROM users WHERE id = ? LIMIT 1")) {
                ps.setString(1, currentUserId());
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) throw new IOException("Không tìm thấy tài khoản hiện tại.");
                    storedHash = rs.getString("password_hash");
                }
            }
            if (!verifyPassword(currentPassword, storedHash)) {
                throw new IOException("Mật khẩu hiện tại không đúng.");
            }
            String newHash = hashPassword(newPassword);
            try (PreparedStatement upd = conn.prepareStatement("UPDATE users SET password_hash = ? WHERE id = ?")) {
                upd.setString(1, newHash);
                upd.setString(2, currentUserId());
                upd.executeUpdate();
            }
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    // ------------------------------------------------------------------ Hồ sơ cá nhân

    public Customer loadMyProfile() throws IOException {
        requireAuthenticated();
        String sql = "SELECT id, email, full_name, phone, salutation, default_address, role, created_at "
                + "FROM users WHERE id = ? LIMIT 1";
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, currentUserId());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new IOException("Không tìm thấy hồ sơ tài khoản.");
                return mapCustomer(rs);
            }
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    public UserSession updateMyProfile(Customer profile) throws IOException {
        requireAuthenticated();
        String sql = "UPDATE users SET full_name = ?, phone = ?, salutation = ?, default_address = ? WHERE id = ?";
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, nonNull(profile.fullName).trim());
            ps.setString(2, nonNull(profile.phone).trim());
            ps.setString(3, blankDefault(profile.salutation, "Anh"));
            ps.setString(4, nonNull(profile.defaultAddress).trim());
            ps.setString(5, currentUserId());
            ps.executeUpdate();
            session = session.withProfile(profile);
            return session;
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    // ------------------------------------------------------------------ Sản phẩm, Biến thể, Máy cũ & Lưu ảnh cục bộ

    public List<Product> loadProducts() throws IOException {
        return queryProducts(false);
    }

    public List<Product> loadActiveProducts() throws IOException {
        return queryProducts(true);
    }

    private List<Product> queryProducts(boolean activeOnly) throws IOException {
        String sql = "SELECT p.*, b.name AS brand_name, c.name AS category_name "
                + "FROM products p "
                + "LEFT JOIN brands b ON b.id = p.brand_id "
                + "LEFT JOIN categories c ON c.id = p.category_id "
                + (activeOnly ? "WHERE p.is_active = 1 " : "")
                + "ORDER BY p.name ASC";
        List<Product> list = new ArrayList<>();
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapProduct(rs));
            }
            return list;
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    public void saveProduct(Product p) throws IOException {
        requireAdmin();
        if (p.id == 0) {
            String sql = "INSERT INTO products (sku, name, slug, category_id, brand_id, product_type, sub_type, "
                    + "official_price, original_price, import_price, cash_discount, stock_quantity, warranty_months, "
                    + "is_featured, is_flash_sale, promo_badge, promo_gifts, highlight_specs, specs_json, in_the_box, "
                    + "description, thumbnail_url, gallery_urls, video_review_url, is_active) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
            try (Connection conn = openConnection();
                 PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                bindProductParams(ps, p);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) p.id = keys.getLong(1);
                }
            } catch (SQLException e) {
                throw wrapSql(e);
            }
        } else {
            String sql = "UPDATE products SET sku=?, name=?, slug=?, category_id=?, brand_id=?, product_type=?, sub_type=?, "
                    + "official_price=?, original_price=?, import_price=?, cash_discount=?, stock_quantity=?, warranty_months=?, "
                    + "is_featured=?, is_flash_sale=?, promo_badge=?, promo_gifts=?, highlight_specs=?, specs_json=?, in_the_box=?, "
                    + "description=?, thumbnail_url=?, gallery_urls=?, video_review_url=?, is_active=? WHERE id=?";
            try (Connection conn = openConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                bindProductParams(ps, p);
                ps.setLong(26, p.id);
                ps.executeUpdate();
            } catch (SQLException e) {
                throw wrapSql(e);
            }
        }
    }

    private void bindProductParams(PreparedStatement ps, Product p) throws SQLException {
        ps.setString(1, nonNull(p.sku).trim());
        ps.setString(2, nonNull(p.name).trim());
        ps.setString(3, nonNull(p.slug).trim());
        ps.setLong(4, p.categoryId);
        ps.setLong(5, p.brandId);
        ps.setString(6, blankDefault(p.productType, "camera"));
        ps.setString(7, nonNull(p.subType).trim());
        ps.setLong(8, p.officialPrice);
        ps.setLong(9, p.originalPrice);
        ps.setLong(10, p.importPrice);
        ps.setLong(11, p.cashDiscount);
        ps.setInt(12, p.stockQuantity);
        ps.setInt(13, p.warrantyMonths);
        ps.setBoolean(14, p.featured);
        ps.setBoolean(15, p.flashSale);
        ps.setString(16, nonNull(p.promoBadge).trim());
        ps.setString(17, gson.toJson(cleanList(p.promoGifts)));
        ps.setString(18, gson.toJson(cleanList(p.highlightSpecs)));
        ps.setString(19, gson.toJson(cleanMap(p.specsJson)));
        ps.setString(20, gson.toJson(cleanList(p.inTheBox)));
        ps.setString(21, nonNull(p.description));
        ps.setString(22, nonNull(p.thumbnailUrl).trim());
        ps.setString(23, gson.toJson(cleanList(p.galleryUrls)));
        ps.setString(24, nonNull(p.videoReviewUrl).trim());
        ps.setBoolean(25, p.active);
    }

    public void deleteProduct(long id) throws IOException {
        requireAdmin();
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM products WHERE id = ?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    /** Sao chép ảnh sản phẩm từ máy tính vào thư mục cục bộ desktop-app/assets/images/uploads/. */
    public String uploadProductImage(Path file) throws IOException {
        requireAdmin();
        if (file == null || !Files.isRegularFile(file)) throw new IOException("Không tìm thấy file ảnh đã chọn.");
        long size = Files.size(file);
        if (size == 0) throw new IOException("File ảnh rỗng.");
        if (size > 10L * 1024 * 1024) throw new IOException("File ảnh vượt quá 10 MB.");
        String original = file.getFileName().toString().toLowerCase(Locale.ROOT);
        String ext = original.endsWith(".png") ? "png" : original.endsWith(".webp") ? "webp" : "jpg";
        String fileName = "prod_" + System.currentTimeMillis() + "." + ext;
        Path dir = config.uploadsDir();
        Files.createDirectories(dir);
        Path target = dir.resolve(fileName);
        Files.copy(file, target, StandardCopyOption.REPLACE_EXISTING);
        return "assets/images/uploads/" + fileName;
    }

    public List<ProductVariant> loadProductVariants(long productId) throws IOException {
        String sql = "SELECT id, product_id, label, color_hex, price_override, stock_quantity, thumbnail_url, sort_order "
                + "FROM product_variants WHERE product_id = ? ORDER BY sort_order ASC, id ASC";
        List<ProductVariant> list = new ArrayList<>();
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(mapVariant(rs));
            }
            return list;
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    public void saveProductVariant(ProductVariant v) throws IOException {
        requireAdmin();
        if (v.id == 0) {
            String sql = "INSERT INTO product_variants (product_id, label, color_hex, price_override, stock_quantity, thumbnail_url, sort_order) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?)";
            try (Connection conn = openConnection();
                 PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, v.productId);
                ps.setString(2, nonNull(v.label).trim());
                ps.setString(3, blankDefault(v.colorHex, "#151414"));
                ps.setLong(4, v.priceOverride);
                ps.setInt(5, v.stockQuantity);
                ps.setString(6, nonNull(v.thumbnailUrl).trim());
                ps.setInt(7, v.sortOrder);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) v.id = keys.getLong(1);
                }
            } catch (SQLException e) {
                throw wrapSql(e);
            }
        } else {
            String sql = "UPDATE product_variants SET product_id=?, label=?, color_hex=?, price_override=?, "
                    + "stock_quantity=?, thumbnail_url=?, sort_order=? WHERE id=?";
            try (Connection conn = openConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, v.productId);
                ps.setString(2, nonNull(v.label).trim());
                ps.setString(3, blankDefault(v.colorHex, "#151414"));
                ps.setLong(4, v.priceOverride);
                ps.setInt(5, v.stockQuantity);
                ps.setString(6, nonNull(v.thumbnailUrl).trim());
                ps.setInt(7, v.sortOrder);
                ps.setLong(8, v.id);
                ps.executeUpdate();
            } catch (SQLException e) {
                throw wrapSql(e);
            }
        }
    }

    public void deleteProductVariant(long id) throws IOException {
        requireAdmin();
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM product_variants WHERE id = ?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    public List<UsedUnit> loadAvailableUsedUnits(long productId) throws IOException {
        return queryUsedUnits("WHERE u.product_id = ? AND u.is_available = 1 ORDER BY u.price ASC", productId);
    }

    public List<UsedUnit> loadAllUsedUnitsForProduct(long productId) throws IOException {
        return queryUsedUnits("WHERE u.product_id = ? ORDER BY u.created_at DESC", productId);
    }

    public List<UsedUnit> loadAllAvailableUsedUnits() throws IOException {
        return queryUsedUnits("WHERE u.is_available = 1 ORDER BY u.price ASC", null);
    }

    public List<UsedUnit> loadAllUsedUnits() throws IOException {
        return queryUsedUnits("ORDER BY u.created_at DESC", null);
    }

    private List<UsedUnit> queryUsedUnits(String whereAndOrder, Long productId) throws IOException {
        String sql = "SELECT u.*, br.name AS branch_name, p.sku AS prod_sku, p.name AS prod_name, p.thumbnail_url AS prod_thumb "
                + "FROM used_units u "
                + "LEFT JOIN branches br ON br.id = u.branch_id "
                + "LEFT JOIN products p ON p.id = u.product_id "
                + whereAndOrder;
        List<UsedUnit> list = new ArrayList<>();
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (productId != null) ps.setLong(1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(mapUsedUnit(rs));
            }
            return list;
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    public void saveUsedUnit(UsedUnit u) throws IOException {
        requireAdmin();
        if (u.id == 0) {
            String sql = "INSERT INTO used_units (product_id, branch_id, condition_grade, serial_number, shutter_count, "
                    + "price, warranty_months, test_days, included_accessories, notes, is_available) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
            try (Connection conn = openConnection();
                 PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                bindUsedUnitParams(ps, u);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) u.id = keys.getLong(1);
                }
            } catch (SQLException e) {
                throw wrapSql(e);
            }
        } else {
            String sql = "UPDATE used_units SET product_id=?, branch_id=?, condition_grade=?, serial_number=?, shutter_count=?, "
                    + "price=?, warranty_months=?, test_days=?, included_accessories=?, notes=?, is_available=? WHERE id=?";
            try (Connection conn = openConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                bindUsedUnitParams(ps, u);
                ps.setLong(12, u.id);
                ps.executeUpdate();
            } catch (SQLException e) {
                throw wrapSql(e);
            }
        }
    }

    private static void bindUsedUnitParams(PreparedStatement ps, UsedUnit u) throws SQLException {
        ps.setLong(1, u.productId);
        ps.setLong(2, u.branchId);
        ps.setString(3, blankDefault(u.conditionGrade, "Like new"));
        ps.setString(4, nonNull(u.serialNumber).trim());
        ps.setString(5, nonNull(u.shutterCount).trim());
        ps.setLong(6, u.price);
        ps.setInt(7, u.warrantyMonths);
        ps.setInt(8, u.testDays);
        ps.setString(9, nonNull(u.includedAccessories));
        ps.setString(10, nonNull(u.notes));
        ps.setBoolean(11, u.isAvailable);
    }

    public void toggleUsedUnitAvailable(long id, boolean available) throws IOException {
        requireAdmin();
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement("UPDATE used_units SET is_available = ? WHERE id = ?")) {
            ps.setBoolean(1, available);
            ps.setLong(2, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    public void deleteUsedUnit(long id) throws IOException {
        requireAdmin();
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM used_units WHERE id = ?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    // ------------------------------------------------------------------ Danh mục, Thương hiệu, Chi nhánh

    public List<Category> loadCategories() throws IOException {
        String sql = "SELECT id, parent_id, name, slug, description, sort_order, is_active "
                + "FROM categories ORDER BY sort_order ASC, name ASC";
        List<Category> list = new ArrayList<>();
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Category c = new Category();
                c.id = rs.getLong("id");
                long pid = rs.getLong("parent_id");
                c.parentId = rs.wasNull() ? null : pid;
                c.name = nonNull(rs.getString("name"));
                c.slug = nonNull(rs.getString("slug"));
                c.description = nonNull(rs.getString("description"));
                c.sortOrder = rs.getInt("sort_order");
                c.isActive = rs.getBoolean("is_active");
                list.add(c);
            }
            return list;
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    public void saveCategory(Category c) throws IOException {
        requireAdmin();
        if (c.id == 0) {
            String sql = "INSERT INTO categories (parent_id, name, slug, description, sort_order, is_active) VALUES (?, ?, ?, ?, ?, ?)";
            try (Connection conn = openConnection();
                 PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                setNullableLong(ps, 1, c.parentId);
                ps.setString(2, nonNull(c.name).trim());
                ps.setString(3, nonNull(c.slug).trim());
                ps.setString(4, nonNull(c.description));
                ps.setInt(5, c.sortOrder);
                ps.setBoolean(6, c.isActive);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) c.id = keys.getLong(1);
                }
            } catch (SQLException e) {
                throw wrapSql(e);
            }
        } else {
            String sql = "UPDATE categories SET parent_id=?, name=?, slug=?, description=?, sort_order=?, is_active=? WHERE id=?";
            try (Connection conn = openConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                setNullableLong(ps, 1, c.parentId);
                ps.setString(2, nonNull(c.name).trim());
                ps.setString(3, nonNull(c.slug).trim());
                ps.setString(4, nonNull(c.description));
                ps.setInt(5, c.sortOrder);
                ps.setBoolean(6, c.isActive);
                ps.setLong(7, c.id);
                ps.executeUpdate();
            } catch (SQLException e) {
                throw wrapSql(e);
            }
        }
    }

    public void deleteCategory(long id) throws IOException {
        requireAdmin();
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM categories WHERE id = ?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    public List<Brand> loadBrands() throws IOException {
        String sql = "SELECT id, name, slug, country, sort_order, is_active FROM brands ORDER BY sort_order ASC, name ASC";
        List<Brand> list = new ArrayList<>();
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Brand b = new Brand();
                b.id = rs.getLong("id");
                b.name = nonNull(rs.getString("name"));
                b.slug = nonNull(rs.getString("slug"));
                b.country = nonNull(rs.getString("country"));
                b.sortOrder = rs.getInt("sort_order");
                b.isActive = rs.getBoolean("is_active");
                list.add(b);
            }
            return list;
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    public void saveBrand(Brand b) throws IOException {
        requireAdmin();
        if (b.id == 0) {
            String sql = "INSERT INTO brands (name, slug, country, sort_order, is_active) VALUES (?, ?, ?, ?, ?)";
            try (Connection conn = openConnection();
                 PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, nonNull(b.name).trim());
                ps.setString(2, nonNull(b.slug).trim());
                ps.setString(3, nonNull(b.country).trim());
                ps.setInt(4, b.sortOrder);
                ps.setBoolean(5, b.isActive);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) b.id = keys.getLong(1);
                }
            } catch (SQLException e) {
                throw wrapSql(e);
            }
        } else {
            String sql = "UPDATE brands SET name=?, slug=?, country=?, sort_order=?, is_active=? WHERE id=?";
            try (Connection conn = openConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, nonNull(b.name).trim());
                ps.setString(2, nonNull(b.slug).trim());
                ps.setString(3, nonNull(b.country).trim());
                ps.setInt(4, b.sortOrder);
                ps.setBoolean(5, b.isActive);
                ps.setLong(6, b.id);
                ps.executeUpdate();
            } catch (SQLException e) {
                throw wrapSql(e);
            }
        }
    }

    public void deleteBrand(long id) throws IOException {
        requireAdmin();
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM brands WHERE id = ?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    public List<Branch> loadBranches() throws IOException {
        String sql = "SELECT id, name, city, address, phone, zalo_phone, opening_hours, maps_url, sort_order, is_active "
                + "FROM branches ORDER BY sort_order ASC, name ASC";
        List<Branch> list = new ArrayList<>();
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Branch b = new Branch();
                b.id = rs.getLong("id");
                b.name = nonNull(rs.getString("name"));
                b.city = nonNull(rs.getString("city"));
                b.address = nonNull(rs.getString("address"));
                b.phone = nonNull(rs.getString("phone"));
                b.zaloPhone = nonNull(rs.getString("zalo_phone"));
                b.openingHours = nonNull(rs.getString("opening_hours"));
                b.mapsUrl = nonNull(rs.getString("maps_url"));
                b.sortOrder = rs.getInt("sort_order");
                b.isActive = rs.getBoolean("is_active");
                list.add(b);
            }
            return list;
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    public void saveBranch(Branch b) throws IOException {
        requireAdmin();
        if (b.id == 0) {
            String sql = "INSERT INTO branches (name, city, address, phone, zalo_phone, opening_hours, maps_url, sort_order, is_active) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
            try (Connection conn = openConnection();
                 PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                bindBranchParams(ps, b);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) b.id = keys.getLong(1);
                }
            } catch (SQLException e) {
                throw wrapSql(e);
            }
        } else {
            String sql = "UPDATE branches SET name=?, city=?, address=?, phone=?, zalo_phone=?, opening_hours=?, "
                    + "maps_url=?, sort_order=?, is_active=? WHERE id=?";
            try (Connection conn = openConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                bindBranchParams(ps, b);
                ps.setLong(10, b.id);
                ps.executeUpdate();
            } catch (SQLException e) {
                throw wrapSql(e);
            }
        }
    }

    private static void bindBranchParams(PreparedStatement ps, Branch b) throws SQLException {
        ps.setString(1, nonNull(b.name).trim());
        ps.setString(2, nonNull(b.city).trim());
        ps.setString(3, nonNull(b.address).trim());
        ps.setString(4, nonNull(b.phone).trim());
        ps.setString(5, nonNull(b.zaloPhone).trim());
        ps.setString(6, nonNull(b.openingHours).trim());
        ps.setString(7, nonNull(b.mapsUrl).trim());
        ps.setInt(8, b.sortOrder);
        ps.setBoolean(9, b.isActive);
    }

    public void deleteBranch(long id) throws IOException {
        requireAdmin();
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM branches WHERE id = ?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    // ------------------------------------------------------------------ Yêu thích & Giỏ hàng

    public Set<Long> loadWishlistProductIds() throws IOException {
        if (!isAuthenticated()) return new HashSet<>();
        Set<Long> ids = new HashSet<>();
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT product_id FROM wishlists WHERE user_id = ?")) {
            ps.setString(1, currentUserId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) ids.add(rs.getLong("product_id"));
            }
            return ids;
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    public void addWishlist(long productId) throws IOException {
        requireAuthenticated();
        String sql = "INSERT IGNORE INTO wishlists (user_id, product_id) VALUES (?, ?)";
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, currentUserId());
            ps.setLong(2, productId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    public void removeWishlist(long productId) throws IOException {
        requireAuthenticated();
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM wishlists WHERE user_id = ? AND product_id = ?")) {
            ps.setString(1, currentUserId());
            ps.setLong(2, productId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    public List<CartItem> loadCart() throws IOException {
        if (!isAuthenticated()) return List.of();
        String sql = "SELECT ci.id, ci.user_id, ci.product_id, ci.variant_id, ci.used_unit_id, ci.item_type, ci.pricing_tier, ci.quantity, "
                + "p.sku AS p_sku, p.name AS p_name, p.official_price AS p_official, p.import_price AS p_import, "
                + "p.cash_discount AS p_discount, p.stock_quantity AS p_stock, p.warranty_months AS p_warranty, "
                + "p.promo_gifts AS p_gifts, p.thumbnail_url AS p_thumb, p.is_active AS p_active, "
                + "v.label AS v_label, v.color_hex AS v_color, v.price_override AS v_price, v.stock_quantity AS v_stock, "
                + "v.thumbnail_url AS v_thumb, v.sort_order AS v_sort, "
                + "u.branch_id AS u_branch_id, u.condition_grade AS u_grade, u.serial_number AS u_serial, "
                + "u.price AS u_price, u.warranty_months AS u_warranty, u.included_accessories AS u_acc, u.is_available AS u_avail, "
                + "br.name AS u_branch_name "
                + "FROM cart_items ci "
                + "LEFT JOIN products p ON p.id = ci.product_id "
                + "LEFT JOIN product_variants v ON v.id = ci.variant_id "
                + "LEFT JOIN used_units u ON u.id = ci.used_unit_id "
                + "LEFT JOIN branches br ON br.id = u.branch_id "
                + "WHERE ci.user_id = ? ORDER BY ci.created_at ASC";
        List<CartItem> list = new ArrayList<>();
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, currentUserId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    CartItem item = new CartItem();
                    item.id = rs.getLong("id");
                    item.userId = rs.getString("user_id");
                    item.productId = rs.getLong("product_id");
                    item.variantId = getNullableLong(rs, "variant_id");
                    item.usedUnitId = getNullableLong(rs, "used_unit_id");
                    item.itemType = blankDefault(rs.getString("item_type"), "new");
                    item.pricingTier = blankDefault(rs.getString("pricing_tier"), "official");
                    item.quantity = rs.getInt("quantity");

                    if (rs.getString("p_name") != null) {
                        Product p = new Product();
                        p.id = item.productId;
                        p.sku = nonNull(rs.getString("p_sku"));
                        p.name = nonNull(rs.getString("p_name"));
                        p.officialPrice = rs.getLong("p_official");
                        p.importPrice = rs.getLong("p_import");
                        p.cashDiscount = rs.getLong("p_discount");
                        p.stockQuantity = rs.getInt("p_stock");
                        p.warrantyMonths = rs.getInt("p_warranty");
                        p.promoGifts = parseStringList(rs.getString("p_gifts"));
                        p.thumbnailUrl = nonNull(rs.getString("p_thumb"));
                        p.active = rs.getBoolean("p_active");
                        item.product = p;
                    }
                    if (item.variantId != null && rs.getString("v_label") != null) {
                        ProductVariant v = new ProductVariant();
                        v.id = item.variantId;
                        v.productId = item.productId;
                        v.label = nonNull(rs.getString("v_label"));
                        v.colorHex = nonNull(rs.getString("v_color"));
                        v.priceOverride = rs.getLong("v_price");
                        v.stockQuantity = rs.getInt("v_stock");
                        v.thumbnailUrl = nonNull(rs.getString("v_thumb"));
                        v.sortOrder = rs.getInt("v_sort");
                        item.variant = v;
                    }
                    if (item.usedUnitId != null && rs.getString("u_grade") != null) {
                        UsedUnit u = new UsedUnit();
                        u.id = item.usedUnitId;
                        u.productId = item.productId;
                        u.branchId = rs.getLong("u_branch_id");
                        u.conditionGrade = nonNull(rs.getString("u_grade"));
                        u.serialNumber = nonNull(rs.getString("u_serial"));
                        u.price = rs.getLong("u_price");
                        u.warrantyMonths = rs.getInt("u_warranty");
                        u.includedAccessories = nonNull(rs.getString("u_acc"));
                        u.isAvailable = rs.getBoolean("u_avail");
                        Branch br = new Branch();
                        br.id = u.branchId;
                        br.name = nonNull(rs.getString("u_branch_name"));
                        u.branch = br;
                        item.usedUnit = u;
                    }
                    list.add(item);
                }
            }
            return list;
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    public void addToCartNew(long productId, int quantity) throws IOException {
        addToCartNew(productId, null, "official", quantity);
    }

    public void addToCartNew(long productId, Long variantId, String pricingTier, int quantity) throws IOException {
        requireAuthenticated();
        String tier = "import".equals(pricingTier) ? "import" : "official";
        int qty = Math.max(1, quantity);
        String checkSql = variantId == null
                ? "SELECT id, quantity FROM cart_items WHERE user_id=? AND product_id=? AND item_type='new' AND pricing_tier=? AND variant_id IS NULL LIMIT 1"
                : "SELECT id, quantity FROM cart_items WHERE user_id=? AND product_id=? AND item_type='new' AND pricing_tier=? AND variant_id=? LIMIT 1";
        try (Connection conn = openConnection();
             PreparedStatement check = conn.prepareStatement(checkSql)) {
            check.setString(1, currentUserId());
            check.setLong(2, productId);
            check.setString(3, tier);
            if (variantId != null) check.setLong(4, variantId);
            try (ResultSet rs = check.executeQuery()) {
                if (rs.next()) {
                    long existingId = rs.getLong("id");
                    int newQty = rs.getInt("quantity") + qty;
                    try (PreparedStatement upd = conn.prepareStatement("UPDATE cart_items SET quantity = ? WHERE id = ?")) {
                        upd.setInt(1, newQty);
                        upd.setLong(2, existingId);
                        upd.executeUpdate();
                    }
                    return;
                }
            }
            String insSql = "INSERT INTO cart_items (user_id, product_id, variant_id, item_type, pricing_tier, quantity) VALUES (?, ?, ?, 'new', ?, ?)";
            try (PreparedStatement ins = conn.prepareStatement(insSql)) {
                ins.setString(1, currentUserId());
                ins.setLong(2, productId);
                setNullableLong(ins, 3, variantId);
                ins.setString(4, tier);
                ins.setInt(5, qty);
                ins.executeUpdate();
            }
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    public void addToCartUsed(long productId, long usedUnitId) throws IOException {
        requireAuthenticated();
        try (Connection conn = openConnection()) {
            try (PreparedStatement check = conn.prepareStatement("SELECT id FROM cart_items WHERE user_id=? AND used_unit_id=? LIMIT 1")) {
                check.setString(1, currentUserId());
                check.setLong(2, usedUnitId);
                try (ResultSet rs = check.executeQuery()) {
                    if (rs.next()) throw new IOException("Máy cũ này đã có trong giỏ hàng của bạn.");
                }
            }
            String sql = "INSERT INTO cart_items (user_id, product_id, used_unit_id, item_type, pricing_tier, quantity) VALUES (?, ?, ?, 'used', 'official', 1)";
            try (PreparedStatement ins = conn.prepareStatement(sql)) {
                ins.setString(1, currentUserId());
                ins.setLong(2, productId);
                ins.setLong(3, usedUnitId);
                ins.executeUpdate();
            }
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    public void updateCartQuantity(long cartItemId, int quantity) throws IOException {
        requireAuthenticated();
        if (quantity <= 0) {
            removeCartItem(cartItemId);
            return;
        }
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement("UPDATE cart_items SET quantity = ? WHERE id = ? AND user_id = ?")) {
            ps.setInt(1, quantity);
            ps.setLong(2, cartItemId);
            ps.setString(3, currentUserId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    public void removeCartItem(long cartItemId) throws IOException {
        requireAuthenticated();
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM cart_items WHERE id = ? AND user_id = ?")) {
            ps.setLong(1, cartItemId);
            ps.setString(2, currentUserId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    public void clearCart() throws IOException {
        requireAuthenticated();
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM cart_items WHERE user_id = ?")) {
            ps.setString(1, currentUserId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    // ------------------------------------------------------------------ Đơn hàng, POS & Thanh toán cọc QR nội bộ

    public List<Order> loadOrders() throws IOException {
        requireStaffOrAdmin();
        return queryOrders("ORDER BY created_at DESC", null);
    }

    public List<Order> loadMyOrders() throws IOException {
        requireAuthenticated();
        return queryOrders("WHERE user_id = ? ORDER BY created_at DESC", currentUserId());
    }

    private List<Order> queryOrders(String whereAndOrder, String userId) throws IOException {
        String sql = "SELECT id, order_code, user_id, salutation, customer_name, customer_phone, customer_email, "
                + "shipping_address, note, payment_method, subtotal, discount_total, total_amount, deposit_amount, "
                + "remaining_amount, payment_status, payment_review_required, status, payment_access_token, created_at, paid_at "
                + "FROM orders " + whereAndOrder;
        List<Order> list = new ArrayList<>();
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (userId != null) ps.setString(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(mapOrder(rs));
            }
            return list;
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    public List<OrderItem> loadOrderItems(long orderId) throws IOException {
        String sql = "SELECT id, order_id, product_id, product_name_snapshot, item_type, condition_label, "
                + "unit_price, discount_amount, quantity, line_total FROM order_items WHERE order_id = ? ORDER BY id ASC";
        List<OrderItem> list = new ArrayList<>();
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(mapOrderItem(rs));
            }
            return list;
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    public List<OrderItem> loadAllOrderItems() throws IOException {
        requireStaffOrAdmin();
        String sql = "SELECT id, order_id, product_id, product_name_snapshot, item_type, condition_label, "
                + "unit_price, discount_amount, quantity, line_total FROM order_items ORDER BY id ASC";
        List<OrderItem> list = new ArrayList<>();
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(mapOrderItem(rs));
            return list;
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    /** Đặt hàng trực tuyến (cả khách đăng nhập và khách vãng lai) trong Transaction MySQL an toàn tồn kho. */
    public OrderResult placeOrder(String salutation, String customerName, String customerPhone, String customerEmail,
                                  String shippingAddress, String note, String paymentMethod, List<CartItem> items) throws IOException {
        if (items == null || items.isEmpty()) throw new IOException("Giỏ hàng đang trống.");
        String cleanName = nonNull(customerName).trim();
        String cleanPhone = nonNull(customerPhone).trim();
        String cleanAddress = nonNull(shippingAddress).trim();
        if (cleanName.isBlank() || cleanPhone.isBlank() || cleanAddress.isBlank()) {
            throw new IOException("Vui lòng nhập đầy đủ họ tên, số điện thoại và địa chỉ giao hàng.");
        }

        try (Connection conn = openConnection()) {
            conn.setAutoCommit(false);
            try {
                List<PreparedOrderLine> lines = new ArrayList<>();
                long subtotal = 0;
                long discountTotal = 0;

                for (CartItem req : items) {
                    int qty = Math.max(1, req.quantity);
                    if ("used".equals(req.itemType) && req.usedUnitId != null && req.usedUnitId > 0) {
                        PreparedOrderLine line = reserveUsedUnit(conn, req.usedUnitId);
                        lines.add(line);
                        subtotal += line.unitPrice;
                    } else {
                        String tier = "import".equals(req.pricingTier) ? "import" : "official";
                        PreparedOrderLine line = reserveNewProduct(conn, req.productId, req.variantId, tier, qty);
                        lines.add(line);
                        subtotal += line.unitPrice * (long) line.quantity;
                        discountTotal += line.discountAmount * (long) line.quantity;
                    }
                }

                long totalAmount = Math.max(subtotal - discountTotal, 0);
                long depositAmount = CartPanel.calculateDeposit(totalAmount);
                long remainingAmount = Math.max(totalAmount - depositAmount, 0);
                String orderCode = generateOrderCode("MAVN");
                String accessToken = randomHex(16);
                String method = blankDefault(paymentMethod, "COD");
                String payStatus = "BANK_TRANSFER".equals(method) ? "pending_qr" : "unpaid";

                String insOrder = "INSERT INTO orders (order_code, user_id, salutation, customer_name, customer_phone, "
                        + "customer_email, shipping_address, note, payment_method, subtotal, discount_total, total_amount, "
                        + "deposit_amount, remaining_amount, payment_status, payment_review_required, status, payment_access_token) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0, 'pending', ?)";
                long orderId;
                try (PreparedStatement ps = conn.prepareStatement(insOrder, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, orderCode);
                    if (isAuthenticated()) ps.setString(2, currentUserId());
                    else ps.setNull(2, Types.CHAR);
                    ps.setString(3, blankDefault(salutation, "Anh"));
                    ps.setString(4, cleanName);
                    ps.setString(5, cleanPhone);
                    ps.setString(6, nonNull(customerEmail).trim());
                    ps.setString(7, cleanAddress);
                    ps.setString(8, nonNull(note).trim());
                    ps.setString(9, method);
                    ps.setLong(10, subtotal);
                    ps.setLong(11, discountTotal);
                    ps.setLong(12, totalAmount);
                    ps.setLong(13, depositAmount);
                    ps.setLong(14, remainingAmount);
                    ps.setString(15, payStatus);
                    ps.setString(16, accessToken);
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (!keys.next()) throw new SQLException("Không tạo được mã đơn hàng.");
                        orderId = keys.getLong(1);
                    }
                }

                insertOrderItems(conn, orderId, lines);

                if (isAuthenticated()) {
                    try (PreparedStatement clr = conn.prepareStatement("DELETE FROM cart_items WHERE user_id = ?")) {
                        clr.setString(1, currentUserId());
                        clr.executeUpdate();
                    }
                }

                conn.commit();
                return new OrderResult(orderId, orderCode, totalAmount, depositAmount, remainingAmount,
                        method, payStatus, "pending", accessToken);
            } catch (Exception ex) {
                conn.rollback();
                if (ex instanceof IOException ioe) throw ioe;
                if (ex instanceof SQLException sqle) throw wrapSql(sqle);
                throw new IOException(ex.getMessage(), ex);
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    /** Xác nhận thanh toán tiền cọc qua mã QR mô phỏng nội bộ (100% offline, gọi Stored Procedure sp_confirm_order_deposit). */
    public DepositStatusResult confirmQrDeposit(String orderCode, String paymentAccessToken) throws IOException {
        try (Connection conn = openConnection()) {
            try (PreparedStatement chk = conn.prepareStatement(
                    "SELECT id, payment_access_token, payment_method FROM orders WHERE order_code = ? LIMIT 1")) {
                chk.setString(1, orderCode);
                try (ResultSet rs = chk.executeQuery()) {
                    if (!rs.next()) throw new IOException("Không tìm thấy đơn hàng " + orderCode);
                    String expected = nonNull(rs.getString("payment_access_token"));
                    if (!expected.isEmpty() && !expected.equals(nonNull(paymentAccessToken)) && !isStaffOrAdmin()) {
                        throw new IOException("Mã xác thực thanh toán không hợp lệ.");
                    }
                }
            }
            try (CallableStatement cs = conn.prepareCall("{CALL sp_confirm_order_deposit(?, ?, ?, ?)}")) {
                cs.setString(1, orderCode);
                cs.setString(2, "QR_TRANSFER");
                if (isAuthenticated()) cs.setString(3, currentUserId());
                else cs.setNull(3, Types.CHAR);
                cs.setString(4, "Khách xác nhận chuyển khoản cọc qua mã QR trên phần mềm Desktop");
                cs.execute();
            }
            return checkOrderDepositStatus(orderCode, paymentAccessToken);
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    /** Đọc lại trạng thái thanh toán tiền cọc mới nhất của đơn hàng từ MySQL. */
    public DepositStatusResult checkOrderDepositStatus(String orderCode, String paymentAccessToken) throws IOException {
        String sql = "SELECT o.order_code, o.payment_status, o.status, o.payment_review_required, "
                + "o.total_amount, o.deposit_amount, o.remaining_amount, o.payment_access_token, "
                + "(SELECT transaction_code FROM payment_transactions pt WHERE pt.order_id = o.id ORDER BY pt.id DESC LIMIT 1) AS tx_code "
                + "FROM orders o WHERE o.order_code = ? LIMIT 1";
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, orderCode);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new IOException("Không tìm thấy đơn hàng " + orderCode);
                String expected = nonNull(rs.getString("payment_access_token"));
                if (!expected.isEmpty() && paymentAccessToken != null && !paymentAccessToken.isBlank()
                        && !expected.equals(paymentAccessToken) && !isStaffOrAdmin()) {
                    throw new IOException("Không có quyền xem trạng thái thanh toán đơn này.");
                }
                return new DepositStatusResult(
                        rs.getString("order_code"),
                        rs.getString("payment_status"),
                        rs.getString("status"),
                        rs.getBoolean("payment_review_required"),
                        rs.getLong("total_amount"),
                        rs.getLong("deposit_amount"),
                        rs.getLong("remaining_amount"),
                        nonNull(rs.getString("tx_code")));
            }
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    /** Nhân viên / Admin tạo đơn bán hàng tại quầy (POS) trong Transaction MySQL. */
    public OrderResult createPosOrder(String customerId, String salutation, String customerName, String customerPhone,
                                      String customerEmail, String shippingAddress, String note, String paymentMethod,
                                      List<PosLine> items, boolean markPaid) throws IOException {
        requireStaffOrAdmin();
        if (items == null || items.isEmpty()) throw new IOException("Chưa có sản phẩm nào trong hóa đơn POS.");
        String cleanName = nonNull(customerName).trim();
        String cleanPhone = nonNull(customerPhone).trim();
        if (cleanName.isBlank() || cleanPhone.isBlank()) {
            throw new IOException("Vui lòng nhập tên và số điện thoại khách hàng.");
        }

        try (Connection conn = openConnection()) {
            conn.setAutoCommit(false);
            try {
                List<PreparedOrderLine> lines = new ArrayList<>();
                long subtotal = 0;
                long discountTotal = 0;

                for (PosLine item : items) {
                    if (item.usedUnitId() != null && item.usedUnitId() > 0) {
                        PreparedOrderLine line = reserveUsedUnit(conn, item.usedUnitId());
                        lines.add(line);
                        subtotal += line.unitPrice;
                    } else {
                        PreparedOrderLine line = reserveNewProduct(conn, item.productId(), null, "official", Math.max(1, item.quantity()));
                        lines.add(line);
                        subtotal += line.unitPrice * (long) line.quantity;
                        discountTotal += line.discountAmount * (long) line.quantity;
                    }
                }

                long totalAmount = Math.max(subtotal - discountTotal, 0);
                long depositAmount = markPaid ? totalAmount : CartPanel.calculateDeposit(totalAmount);
                long remainingAmount = markPaid ? 0 : Math.max(totalAmount - depositAmount, 0);
                String payStatus = markPaid ? "paid" : "unpaid";
                String orderStatus = markPaid ? "completed" : "pending";
                String orderCode = generateOrderCode("POS");
                String accessToken = randomHex(16);
                String method = blankDefault(paymentMethod, "COD");
                String addr = blankDefault(shippingAddress, "Mua trực tiếp tại cửa hàng Máy Ảnh Việt Nam");

                String insOrder = "INSERT INTO orders (order_code, user_id, salutation, customer_name, customer_phone, "
                        + "customer_email, shipping_address, note, payment_method, subtotal, discount_total, total_amount, "
                        + "deposit_amount, remaining_amount, payment_status, payment_review_required, status, payment_access_token, paid_at) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0, ?, ?, ?)";
                long orderId;
                try (PreparedStatement ps = conn.prepareStatement(insOrder, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, orderCode);
                    if (customerId != null && !customerId.isBlank()) ps.setString(2, customerId.trim());
                    else ps.setNull(2, Types.CHAR);
                    ps.setString(3, blankDefault(salutation, "Anh"));
                    ps.setString(4, cleanName);
                    ps.setString(5, cleanPhone);
                    ps.setString(6, nonNull(customerEmail).trim());
                    ps.setString(7, addr);
                    ps.setString(8, nonNull(note).trim());
                    ps.setString(9, method);
                    ps.setLong(10, subtotal);
                    ps.setLong(11, discountTotal);
                    ps.setLong(12, totalAmount);
                    ps.setLong(13, depositAmount);
                    ps.setLong(14, remainingAmount);
                    ps.setString(15, payStatus);
                    ps.setString(16, orderStatus);
                    ps.setString(17, accessToken);
                    if (markPaid) ps.setTimestamp(18, Timestamp.valueOf(LocalDateTime.now(VIETNAM)));
                    else ps.setNull(18, Types.TIMESTAMP);
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (!keys.next()) throw new SQLException("Không tạo được đơn hàng POS.");
                        orderId = keys.getLong(1);
                    }
                }

                insertOrderItems(conn, orderId, lines);

                if (markPaid) {
                    String txCode = "POS-TX-" + System.currentTimeMillis() + "-" + orderId;
                    String insTx = "INSERT INTO payment_transactions (order_id, transaction_code, method, amount, status, confirmed_by, note) "
                            + "VALUES (?, ?, ?, ?, 'success', ?, 'Thu tiền trực tiếp tại quầy POS')";
                    try (PreparedStatement ps = conn.prepareStatement(insTx)) {
                        ps.setLong(1, orderId);
                        ps.setString(2, txCode);
                        ps.setString(3, method);
                        ps.setLong(4, totalAmount);
                        ps.setString(5, currentUserId());
                        ps.executeUpdate();
                    }
                }

                conn.commit();
                return new OrderResult(orderId, orderCode, totalAmount, depositAmount, remainingAmount,
                        method, payStatus, orderStatus, accessToken);
            } catch (Exception ex) {
                conn.rollback();
                if (ex instanceof IOException ioe) throw ioe;
                if (ex instanceof SQLException sqle) throw wrapSql(sqle);
                throw new IOException(ex.getMessage(), ex);
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    /** Cập nhật trạng thái đơn hàng; tự động hoàn lại tồn kho và máy cũ nếu chuyển sang Đã hủy (cancelled). */
    public void updateOrderStatus(long orderId, String newStatus) throws IOException {
        requireStaffOrAdmin();
        try (Connection conn = openConnection()) {
            conn.setAutoCommit(false);
            try {
                String oldStatus;
                try (PreparedStatement sel = conn.prepareStatement("SELECT status FROM orders WHERE id = ? FOR UPDATE")) {
                    sel.setLong(1, orderId);
                    try (ResultSet rs = sel.executeQuery()) {
                        if (!rs.next()) throw new IOException("Không tìm thấy đơn hàng #" + orderId);
                        oldStatus = rs.getString("status");
                    }
                }
                if (oldStatus.equals(newStatus)) {
                    conn.rollback();
                    return;
                }
                if ("cancelled".equals(oldStatus)) {
                    throw new IOException("Đơn hàng đã hủy trước đó, không thể khôi phục trạng thái.");
                }

                // Trigger trg_orders_enforce_deposit_before_shipping sẽ tự kiểm tra tiền cọc trước khi cho shipping/completed
                try (PreparedStatement upd = conn.prepareStatement("UPDATE orders SET status = ? WHERE id = ?")) {
                    upd.setString(1, newStatus);
                    upd.setLong(2, orderId);
                    upd.executeUpdate();
                }

                if ("cancelled".equals(newStatus)) {
                    restoreInventoryForOrder(conn, orderId);
                }

                conn.commit();
            } catch (Exception ex) {
                conn.rollback();
                if (ex instanceof IOException ioe) throw ioe;
                if (ex instanceof SQLException sqle) throw wrapSql(sqle);
                throw new IOException(ex.getMessage(), ex);
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    /** Khách hàng tự hủy đơn của chính mình khi đơn còn Chờ xác nhận và chưa thanh toán cọc (tự hoàn tồn kho). */
    public void cancelMyOrder(long orderId) throws IOException {
        requireAuthenticated();
        try (Connection conn = openConnection()) {
            conn.setAutoCommit(false);
            try {
                String ownerId;
                String oldStatus;
                String payStatus;
                try (PreparedStatement sel = conn.prepareStatement(
                        "SELECT user_id, status, payment_status FROM orders WHERE id = ? FOR UPDATE")) {
                    sel.setLong(1, orderId);
                    try (ResultSet rs = sel.executeQuery()) {
                        if (!rs.next()) throw new IOException("Không tìm thấy đơn hàng #" + orderId);
                        ownerId = rs.getString("user_id");
                        oldStatus = nonNull(rs.getString("status"));
                        payStatus = nonNull(rs.getString("payment_status"));
                    }
                }
                if (!currentUserId().equals(ownerId)) {
                    throw new IOException("Bạn không có quyền hủy đơn hàng của tài khoản khác.");
                }
                if (!"pending".equals(oldStatus)) {
                    throw new IOException("Chỉ có thể tự hủy đơn hàng khi đang ở trạng thái Chờ xác nhận.");
                }
                if ("deposit_paid".equals(payStatus) || "paid".equals(payStatus)) {
                    throw new IOException("Đơn hàng đã thanh toán tiền cọc, vui lòng liên hệ cửa hàng để được hỗ trợ hủy và hoàn tiền.");
                }
                try (PreparedStatement upd = conn.prepareStatement("UPDATE orders SET status = 'cancelled' WHERE id = ?")) {
                    upd.setLong(1, orderId);
                    upd.executeUpdate();
                }
                restoreInventoryForOrder(conn, orderId);
                conn.commit();
            } catch (Exception ex) {
                conn.rollback();
                if (ex instanceof IOException ioe) throw ioe;
                if (ex instanceof SQLException sqle) throw wrapSql(sqle);
                throw new IOException(ex.getMessage(), ex);
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    public void confirmManualDeposit(String orderCode) throws IOException {
        requireStaffOrAdmin();
        try (Connection conn = openConnection();
             CallableStatement cs = conn.prepareCall("{CALL sp_confirm_order_deposit(?, ?, ?, ?)}")) {
            cs.setString(1, orderCode);
            cs.setString(2, "MANUAL_CONFIRM");
            cs.setString(3, currentUserId());
            cs.setString(4, "Nhân viên xác nhận đã nhận tiền cọc thủ công");
            cs.execute();
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    private PreparedOrderLine reserveNewProduct(Connection conn, long productId, Long variantId, String tier, int qty)
            throws SQLException, IOException {
        String sql = "SELECT id, name, official_price, import_price, cash_discount, stock_quantity, warranty_months, is_active "
                + "FROM products WHERE id = ? FOR UPDATE";
        String name;
        long officialPrice;
        long importPrice;
        long cashDiscount;
        int stock;
        int warranty;
        boolean active;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new IOException("Không tìm thấy sản phẩm #" + productId);
                name = rs.getString("name");
                officialPrice = rs.getLong("official_price");
                importPrice = rs.getLong("import_price");
                cashDiscount = rs.getLong("cash_discount");
                stock = rs.getInt("stock_quantity");
                warranty = rs.getInt("warranty_months");
                active = rs.getBoolean("is_active");
            }
        }
        if (!active) throw new IOException("Sản phẩm \"" + name + "\" hiện đã ngừng bán.");
        if (stock < qty) throw new IOException("Sản phẩm \"" + name + "\" chỉ còn " + stock + " trong kho.");

        long unitPrice = ("import".equals(tier) && importPrice > 0) ? importPrice : officialPrice;
        long discount = cashDiscount;
        String varLabel = "";
        Long finalVariantId = null;

        if (variantId != null && variantId > 0) {
            String vSql = "SELECT id, label, price_override, stock_quantity FROM product_variants WHERE id = ? AND product_id = ? FOR UPDATE";
            try (PreparedStatement ps = conn.prepareStatement(vSql)) {
                ps.setLong(1, variantId);
                ps.setLong(2, productId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        int vStock = rs.getInt("stock_quantity");
                        varLabel = nonNull(rs.getString("label"));
                        if (vStock < qty) {
                            throw new IOException("Phiên bản \"" + varLabel + "\" chỉ còn " + vStock + " trong kho.");
                        }
                        long priceOverride = rs.getLong("price_override");
                        if (!"import".equals(tier) && priceOverride > 0 && priceOverride != officialPrice) {
                            unitPrice = priceOverride;
                            discount = 0;
                        }
                        finalVariantId = variantId;
                    }
                }
            }
        }
        if (unitPrice <= 0) {
            throw new IOException("Sản phẩm \"" + name + "\" chưa có giá bán hợp lệ nên không thể đặt mua.");
        }

        try (PreparedStatement upd = conn.prepareStatement("UPDATE products SET stock_quantity = stock_quantity - ? WHERE id = ?")) {
            upd.setInt(1, qty);
            upd.setLong(2, productId);
            upd.executeUpdate();
        }
        if (finalVariantId != null) {
            try (PreparedStatement updV = conn.prepareStatement("UPDATE product_variants SET stock_quantity = stock_quantity - ? WHERE id = ?")) {
                updV.setInt(1, qty);
                updV.setLong(2, finalVariantId);
                updV.executeUpdate();
            }
        }

        String displayName = varLabel.isBlank() ? name : (name + " (" + varLabel + ")");
        String tierLabel = "import".equals(tier) ? "Nhập khẩu" : "Chính hãng";
        String cond = "Hàng mới 100% - " + tierLabel + (varLabel.isBlank() ? "" : " · " + varLabel) + " (BH " + warranty + " tháng)";
        long lineTotal = Math.max(unitPrice - discount, 0) * (long) qty;
        return new PreparedOrderLine(productId, finalVariantId, null, displayName, "new", cond, unitPrice, discount, qty, lineTotal);
    }

    private PreparedOrderLine reserveUsedUnit(Connection conn, long usedUnitId) throws SQLException, IOException {
        String sql = "SELECT u.id, u.product_id, u.condition_grade, u.price, u.is_available, "
                + "p.name AS product_name, br.name AS branch_name "
                + "FROM used_units u "
                + "INNER JOIN products p ON p.id = u.product_id "
                + "LEFT JOIN branches br ON br.id = u.branch_id "
                + "WHERE u.id = ? FOR UPDATE";
        long productId;
        String grade;
        long price;
        boolean available;
        String productName;
        String branchName;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, usedUnitId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new IOException("Không tìm thấy máy cũ #" + usedUnitId);
                productId = rs.getLong("product_id");
                grade = nonNull(rs.getString("condition_grade"));
                price = rs.getLong("price");
                available = rs.getBoolean("is_available");
                productName = nonNull(rs.getString("product_name"));
                branchName = nonNull(rs.getString("branch_name"));
            }
        }
        if (!available) throw new IOException("Máy cũ \"" + productName + "\" vừa được khách khác đặt mua.");

        // Trigger trg_used_units_after_update sẽ tự động đồng bộ lại used_count & min_used_price
        try (PreparedStatement upd = conn.prepareStatement("UPDATE used_units SET is_available = 0 WHERE id = ?")) {
            upd.setLong(1, usedUnitId);
            upd.executeUpdate();
        }
        String cond = "Máy cũ (" + grade + ")" + (branchName.isBlank() ? "" : " - " + branchName);
        return new PreparedOrderLine(productId, null, usedUnitId, productName, "used", cond, price, 0, 1, price);
    }

    private void insertOrderItems(Connection conn, long orderId, List<PreparedOrderLine> lines) throws SQLException {
        String sql = "INSERT INTO order_items (order_id, product_id, variant_id, used_unit_id, product_name_snapshot, "
                + "item_type, condition_label, unit_price, discount_amount, quantity, line_total) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (PreparedOrderLine line : lines) {
                ps.setLong(1, orderId);
                ps.setLong(2, line.productId);
                setNullableLong(ps, 3, line.variantId);
                setNullableLong(ps, 4, line.usedUnitId);
                ps.setString(5, line.productNameSnapshot);
                ps.setString(6, line.itemType);
                ps.setString(7, line.conditionLabel);
                ps.setLong(8, line.unitPrice);
                ps.setLong(9, line.discountAmount);
                ps.setInt(10, line.quantity);
                ps.setLong(11, line.lineTotal);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private void restoreInventoryForOrder(Connection conn, long orderId) throws SQLException {
        String sql = "SELECT product_id, variant_id, used_unit_id, item_type, quantity FROM order_items WHERE order_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String type = rs.getString("item_type");
                    Long productId = getNullableLong(rs, "product_id");
                    Long variantId = getNullableLong(rs, "variant_id");
                    Long usedUnitId = getNullableLong(rs, "used_unit_id");
                    int qty = rs.getInt("quantity");
                    if ("used".equals(type) && usedUnitId != null) {
                        try (PreparedStatement upd = conn.prepareStatement("UPDATE used_units SET is_available = 1 WHERE id = ?")) {
                            upd.setLong(1, usedUnitId);
                            upd.executeUpdate();
                        }
                    } else if (productId != null && qty > 0) {
                        try (PreparedStatement upd = conn.prepareStatement("UPDATE products SET stock_quantity = stock_quantity + ? WHERE id = ?")) {
                            upd.setInt(1, qty);
                            upd.setLong(2, productId);
                            upd.executeUpdate();
                        }
                        if (variantId != null) {
                            try (PreparedStatement updV = conn.prepareStatement("UPDATE product_variants SET stock_quantity = stock_quantity + ? WHERE id = ?")) {
                                updV.setInt(1, qty);
                                updV.setLong(2, variantId);
                                updV.executeUpdate();
                            }
                        }
                    }
                }
            }
        }
    }

    private record PreparedOrderLine(
            long productId, Long variantId, Long usedUnitId,
            String productNameSnapshot, String itemType, String conditionLabel,
            long unitPrice, long discountAmount, int quantity, long lineTotal) {}

    public record PosLine(long productId, Long usedUnitId, String productName, String conditionLabel, long unitPrice, long unitDiscount, int quantity) {
        public long lineTotal() { return Math.max(unitPrice - unitDiscount, 0) * (long) quantity; }
    }

    public record OrderResult(
            long orderId,
            String orderCode,
            long totalAmount,
            long depositAmount,
            long remainingAmount,
            String paymentMethod,
            String paymentStatus,
            String status,
            String paymentAccessToken) {}

    public record DepositStatusResult(
            String orderCode,
            String paymentStatus,
            String status,
            boolean paymentReviewRequired,
            long totalAmount,
            long depositAmount,
            long remainingAmount,
            String transactionCode) {}

    // ------------------------------------------------------------------ Khách hàng & Nhân sự

    public List<Customer> loadCustomers() throws IOException {
        requireStaffOrAdmin();
        String sql = "SELECT id, email, full_name, phone, salutation, default_address, role, created_at "
                + "FROM users ORDER BY created_at DESC";
        List<Customer> list = new ArrayList<>();
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(mapCustomer(rs));
            return list;
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    public void saveCustomer(Customer customer) throws IOException {
        requireAdmin();
        String sql = "UPDATE users SET full_name = ?, phone = ?, salutation = ?, default_address = ?, role = ? WHERE id = ?";
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, nonNull(customer.fullName).trim());
            ps.setString(2, nonNull(customer.phone).trim());
            ps.setString(3, blankDefault(customer.salutation, "Anh"));
            ps.setString(4, nonNull(customer.defaultAddress).trim());
            ps.setString(5, blankDefault(customer.role, "customer"));
            ps.setString(6, customer.id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    /** Quản trị viên tạo trực tiếp tài khoản Khách hàng, Nhân viên hoặc Quản trị viên mới. */
    public Customer adminCreateUser(String email, String password, String salutation, String fullName,
                                    String phone, String defaultAddress, String role) throws IOException {
        requireAdmin();
        String cleanEmail = nonNull(email).trim().toLowerCase(Locale.ROOT);
        String cleanName = nonNull(fullName).trim();
        if (cleanEmail.isBlank() || !cleanEmail.contains("@")) throw new IOException("Email không hợp lệ.");
        if (cleanName.isBlank()) throw new IOException("Vui lòng nhập họ tên tài khoản.");
        if (password == null || password.length() < 6) throw new IOException("Mật khẩu cần tối thiểu 6 ký tự.");
        String cleanRole = ("admin".equals(role) || "staff".equals(role)) ? role : "customer";
        String id = UUID.randomUUID().toString();
        String hash = hashPassword(password);
        String sql = "INSERT INTO users (id, email, password_hash, full_name, phone, salutation, default_address, role) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, id);
            ps.setString(2, cleanEmail);
            ps.setString(3, hash);
            ps.setString(4, cleanName);
            ps.setString(5, nonNull(phone).trim());
            ps.setString(6, blankDefault(salutation, "Anh"));
            ps.setString(7, nonNull(defaultAddress).trim());
            ps.setString(8, cleanRole);
            ps.executeUpdate();
            Customer created = new Customer();
            created.id = id;
            created.email = cleanEmail;
            created.fullName = cleanName;
            created.phone = nonNull(phone).trim();
            created.salutation = blankDefault(salutation, "Anh");
            created.defaultAddress = nonNull(defaultAddress).trim();
            created.role = cleanRole;
            return created;
        } catch (SQLException e) {
            if (e.getErrorCode() == 1062) throw new IOException("Email này đã tồn tại trong hệ thống.");
            throw wrapSql(e);
        }
    }

    /** Quản trị viên đặt lại mật khẩu trực tiếp cho tài khoản khách hàng hoặc nhân viên. */
    public void adminResetUserPassword(String userId, String newPassword) throws IOException {
        requireAdmin();
        if (userId == null || userId.isBlank()) throw new IOException("Chưa chọn tài khoản cần đặt lại mật khẩu.");
        if (newPassword == null || newPassword.length() < 6) throw new IOException("Mật khẩu mới cần tối thiểu 6 ký tự.");
        try (Connection conn = openConnection()) {
            conn.setAutoCommit(false);
            try {
                String hash = hashPassword(newPassword);
                int updated;
                try (PreparedStatement upd = conn.prepareStatement("UPDATE users SET password_hash = ? WHERE id = ?")) {
                    upd.setString(1, hash);
                    upd.setString(2, userId);
                    updated = upd.executeUpdate();
                }
                if (updated == 0) throw new IOException("Không tìm thấy tài khoản cần đặt lại mật khẩu.");
                try (PreparedStatement inv = conn.prepareStatement(
                        "UPDATE password_resets SET used_at = ? WHERE user_id = ? AND used_at IS NULL")) {
                    inv.setTimestamp(1, Timestamp.valueOf(LocalDateTime.now(VIETNAM)));
                    inv.setString(2, userId);
                    inv.executeUpdate();
                }
                conn.commit();
            } catch (Exception ex) {
                conn.rollback();
                if (ex instanceof IOException ioe) throw ioe;
                if (ex instanceof SQLException sqle) throw wrapSql(sqle);
                throw new IOException(ex.getMessage(), ex);
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    // ------------------------------------------------------------------ Thống kê Dashboard (Admin - Stored Procedure)

    public DashboardStats loadDashboardStats() throws IOException {
        requireAdmin();
        try (Connection conn = openConnection();
             CallableStatement cs = conn.prepareCall("{CALL sp_get_admin_dashboard_stats()}");
             ResultSet rs = cs.executeQuery()) {
            if (!rs.next()) return new DashboardStats(0, 0, 0, 0, 0);
            return new DashboardStats(
                    rs.getInt("total_products"),
                    rs.getInt("available_used_units"),
                    rs.getInt("pending_orders"),
                    rs.getInt("total_orders"),
                    rs.getLong("total_revenue"));
        } catch (SQLException e) {
            throw wrapSql(e);
        }
    }

    public record DashboardStats(int totalProducts, int availableUsedUnits, int pendingOrders, int totalOrders, long totalRevenue) {}

    // ------------------------------------------------------------------ Hạ tầng JDBC, Phân quyền & Bảo mật mật khẩu

    private Connection openConnection() throws SQLException {
        return DriverManager.getConnection(config.jdbcUrl(), config.user(), config.password());
    }

    private boolean isStaffOrAdmin() {
        return session != null && (session.isStaff() || session.isAdmin());
    }

    private void requireAuthenticated() throws IOException {
        if (!isAuthenticated()) throw new IOException("Vui lòng đăng nhập để thực hiện thao tác này.");
    }

    private void requireStaffOrAdmin() throws IOException {
        if (!isStaffOrAdmin()) throw new IOException("Chỉ Nhân viên hoặc Quản trị viên mới có quyền thực hiện thao tác này.");
    }

    private void requireAdmin() throws IOException {
        if (session == null || !session.isAdmin()) throw new IOException("Chỉ Quản trị viên mới có quyền thực hiện thao tác này.");
    }

    private Product mapProduct(ResultSet rs) throws SQLException {
        Product p = new Product();
        p.id = rs.getLong("id");
        p.sku = nonNull(rs.getString("sku"));
        p.name = nonNull(rs.getString("name"));
        p.slug = nonNull(rs.getString("slug"));
        p.categoryId = rs.getLong("category_id");
        p.brandId = rs.getLong("brand_id");
        p.productType = blankDefault(rs.getString("product_type"), "camera");
        p.subType = nonNull(rs.getString("sub_type"));
        p.officialPrice = rs.getLong("official_price");
        p.originalPrice = rs.getLong("original_price");
        p.importPrice = rs.getLong("import_price");
        p.cashDiscount = rs.getLong("cash_discount");
        p.stockQuantity = rs.getInt("stock_quantity");
        p.warrantyMonths = rs.getInt("warranty_months");
        p.featured = rs.getBoolean("is_featured");
        p.flashSale = rs.getBoolean("is_flash_sale");
        p.promoBadge = nonNull(rs.getString("promo_badge"));
        p.promoEndAt = formatTimestamp(rs.getTimestamp("promo_end_at"));
        p.promoGifts = parseStringList(rs.getString("promo_gifts"));
        p.highlightSpecs = parseStringList(rs.getString("highlight_specs"));
        p.specsJson = parseStringMap(rs.getString("specs_json"));
        p.inTheBox = parseStringList(rs.getString("in_the_box"));
        p.usedCount = rs.getInt("used_count");
        p.minUsedPrice = rs.getLong("min_used_price");
        p.description = nonNull(rs.getString("description"));
        p.thumbnailUrl = nonNull(rs.getString("thumbnail_url"));
        p.galleryUrls = parseStringList(rs.getString("gallery_urls"));
        p.videoReviewUrl = nonNull(rs.getString("video_review_url"));
        p.active = rs.getBoolean("is_active");
        p.brand = new Brand(p.brandId, nonNull(rs.getString("brand_name")));
        p.category = new Category(p.categoryId, nonNull(rs.getString("category_name")));
        return p;
    }

    private static ProductVariant mapVariant(ResultSet rs) throws SQLException {
        ProductVariant v = new ProductVariant();
        v.id = rs.getLong("id");
        v.productId = rs.getLong("product_id");
        v.label = nonNull(rs.getString("label"));
        v.colorHex = blankDefault(rs.getString("color_hex"), "#151414");
        v.priceOverride = rs.getLong("price_override");
        v.stockQuantity = rs.getInt("stock_quantity");
        v.thumbnailUrl = nonNull(rs.getString("thumbnail_url"));
        v.sortOrder = rs.getInt("sort_order");
        return v;
    }

    private static UsedUnit mapUsedUnit(ResultSet rs) throws SQLException {
        UsedUnit u = new UsedUnit();
        u.id = rs.getLong("id");
        u.productId = rs.getLong("product_id");
        u.branchId = rs.getLong("branch_id");
        u.conditionGrade = nonNull(rs.getString("condition_grade"));
        u.serialNumber = nonNull(rs.getString("serial_number"));
        u.shutterCount = nonNull(rs.getString("shutter_count"));
        u.price = rs.getLong("price");
        u.warrantyMonths = rs.getInt("warranty_months");
        u.testDays = rs.getInt("test_days");
        u.includedAccessories = nonNull(rs.getString("included_accessories"));
        u.notes = nonNull(rs.getString("notes"));
        u.isAvailable = rs.getBoolean("is_available");
        Branch br = new Branch();
        br.id = u.branchId;
        br.name = nonNull(rs.getString("branch_name"));
        u.branch = br;
        Product p = new Product();
        p.id = u.productId;
        p.sku = nonNull(rs.getString("prod_sku"));
        p.name = nonNull(rs.getString("prod_name"));
        p.thumbnailUrl = nonNull(rs.getString("prod_thumb"));
        u.product = p;
        return u;
    }

    private static Order mapOrder(ResultSet rs) throws SQLException {
        Order o = new Order();
        o.id = rs.getLong("id");
        o.orderCode = nonNull(rs.getString("order_code"));
        o.userId = rs.getString("user_id");
        o.salutation = nonNull(rs.getString("salutation"));
        o.customerName = nonNull(rs.getString("customer_name"));
        o.customerPhone = nonNull(rs.getString("customer_phone"));
        o.customerEmail = nonNull(rs.getString("customer_email"));
        o.shippingAddress = nonNull(rs.getString("shipping_address"));
        o.note = nonNull(rs.getString("note"));
        o.paymentMethod = nonNull(rs.getString("payment_method"));
        o.subtotal = rs.getLong("subtotal");
        o.discountTotal = rs.getLong("discount_total");
        o.totalAmount = rs.getLong("total_amount");
        o.depositAmount = rs.getLong("deposit_amount");
        o.remainingAmount = rs.getLong("remaining_amount");
        o.paymentStatus = nonNull(rs.getString("payment_status"));
        o.paymentReviewRequired = rs.getBoolean("payment_review_required");
        o.status = nonNull(rs.getString("status"));
        o.paymentAccessToken = nonNull(rs.getString("payment_access_token"));
        o.createdAt = formatTimestamp(rs.getTimestamp("created_at"));
        o.paidAt = formatTimestamp(rs.getTimestamp("paid_at"));
        return o;
    }

    private static OrderItem mapOrderItem(ResultSet rs) throws SQLException {
        OrderItem it = new OrderItem();
        it.id = rs.getLong("id");
        it.orderId = rs.getLong("order_id");
        it.productId = getNullableLong(rs, "product_id");
        it.productNameSnapshot = nonNull(rs.getString("product_name_snapshot"));
        it.itemType = blankDefault(rs.getString("item_type"), "new");
        it.conditionLabel = nonNull(rs.getString("condition_label"));
        it.unitPrice = rs.getLong("unit_price");
        it.discountAmount = rs.getLong("discount_amount");
        it.quantity = rs.getInt("quantity");
        it.lineTotal = rs.getLong("line_total");
        return it;
    }

    private static Customer mapCustomer(ResultSet rs) throws SQLException {
        Customer c = new Customer();
        c.id = rs.getString("id");
        c.email = nonNull(rs.getString("email"));
        c.fullName = nonNull(rs.getString("full_name"));
        c.phone = nonNull(rs.getString("phone"));
        c.salutation = blankDefault(rs.getString("salutation"), "Anh");
        c.defaultAddress = nonNull(rs.getString("default_address"));
        c.role = blankDefault(rs.getString("role"), "customer");
        c.createdAt = formatTimestamp(rs.getTimestamp("created_at"));
        return c;
    }

    private List<String> parseStringList(String json) {
        if (json == null || json.isBlank()) return new ArrayList<>();
        try {
            List<String> parsed = gson.fromJson(json, STRING_LIST_TYPE);
            return parsed == null ? new ArrayList<>() : new ArrayList<>(parsed);
        } catch (RuntimeException ignored) {
            return new ArrayList<>();
        }
    }

    private Map<String, String> parseStringMap(String json) {
        if (json == null || json.isBlank()) return new LinkedHashMap<>();
        try {
            Map<String, String> parsed = gson.fromJson(json, STRING_MAP_TYPE);
            return parsed == null ? new LinkedHashMap<>() : new LinkedHashMap<>(parsed);
        } catch (RuntimeException ignored) {
            return new LinkedHashMap<>();
        }
    }

    private static List<String> cleanList(List<String> src) {
        List<String> out = new ArrayList<>();
        if (src != null) {
            for (String s : src) {
                if (s != null && !s.isBlank()) out.add(s.trim());
            }
        }
        return out;
    }

    private static Map<String, String> cleanMap(Map<String, String> src) {
        Map<String, String> out = new LinkedHashMap<>();
        if (src != null) {
            for (Map.Entry<String, String> e : src.entrySet()) {
                if (e.getKey() != null && !e.getKey().isBlank() && e.getValue() != null) {
                    out.put(e.getKey().trim(), e.getValue().trim());
                }
            }
        }
        return out;
    }

    private String generateOrderCode(String prefix) {
        String datePart = LocalDateTime.now(VIETNAM).format(ORDER_DATE_FMT);
        String suffix = randomHex(3).toUpperCase(Locale.ROOT).substring(0, 5);
        return prefix + "-" + datePart + "-" + suffix;
    }

    private String randomHex(int numBytes) {
        byte[] bytes = new byte[numBytes];
        random.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    private String hashPassword(String password) throws IOException {
        byte[] salt = new byte[16];
        random.nextBytes(salt);
        byte[] hash = pbkdf2(password, salt, PBKDF2_ITERATIONS);
        return "pbkdf2$" + PBKDF2_ITERATIONS + "$" + HexFormat.of().formatHex(salt) + "$" + HexFormat.of().formatHex(hash);
    }

    private boolean verifyPassword(String password, String stored) throws IOException {
        if (stored == null || stored.isBlank()) return false;
        if (!stored.startsWith("pbkdf2$")) {
            return MessageDigest.isEqual(password.getBytes(), stored.getBytes());
        }
        String[] parts = stored.split("\\$");
        if (parts.length != 4) return false;
        int iterations = Integer.parseInt(parts[1]);
        byte[] salt = HexFormat.of().parseHex(parts[2]);
        byte[] expected = HexFormat.of().parseHex(parts[3]);
        byte[] actual = pbkdf2(password, salt, iterations);
        return MessageDigest.isEqual(expected, actual);
    }

    private static byte[] pbkdf2(String password, byte[] salt, int iterations) throws IOException {
        try {
            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, iterations, PBKDF2_KEY_BITS);
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IOException("Lỗi mã hóa mật khẩu: " + e.getMessage(), e);
        }
    }

    private static String formatTimestamp(Timestamp ts) {
        if (ts == null) return null;
        return ts.toLocalDateTime().atZone(VIETNAM).toOffsetDateTime().toString();
    }

    private static void setNullableLong(PreparedStatement ps, int index, Long value) throws SQLException {
        if (value == null || value <= 0) ps.setNull(index, Types.BIGINT);
        else ps.setLong(index, value);
    }

    private static Long getNullableLong(ResultSet rs, String col) throws SQLException {
        long v = rs.getLong(col);
        return rs.wasNull() ? null : v;
    }

    private IOException wrapSql(SQLException e) {
        String state = e.getSQLState();
        int code = e.getErrorCode();
        if ("45000".equals(state)) {
            return new IOException(e.getMessage(), e);
        }
        if (code == 1451) {
            return new IOException("Không thể xóa vì dữ liệu này đang được sử dụng ở bảng khác.", e);
        }
        if (code == 1062) {
            return new IOException("Dữ liệu bị trùng (email, mã SKU, slug hoặc bản ghi đã tồn tại).", e);
        }
        if (code == 1045) {
            return new IOException("Sai tài khoản hoặc mật khẩu MySQL trong local.properties (user: " + config.user() + ").", e);
        }
        if (code == 1049) {
            return new IOException("Chưa tạo database '" + config.database() + "'. Hãy nạp file database/01_schema.sql và database/02_seed_data.sql vào MySQL.", e);
        }
        if ("08S01".equals(state) || "08001".equals(state) || (e.getMessage() != null && e.getMessage().contains("Communications link failure"))) {
            return new IOException("Không kết nối được MySQL tại " + config.host() + ":" + config.port()
                    + ". Hãy chạy start-mysql.bat (hoặc mở XAMPP MySQL) rồi thử lại.", e);
        }
        return new IOException("Lỗi MySQL: " + e.getMessage(), e);
    }

    private static String normalizePhone(String value) {
        return value == null ? "" : value.replaceAll("[^0-9]", "");
    }

    private static String nonNull(String value) {
        return value == null ? "" : value;
    }

    private static String blankDefault(String value, String fallback) {
        return (value == null || value.isBlank()) ? fallback : value.trim();
    }
}
