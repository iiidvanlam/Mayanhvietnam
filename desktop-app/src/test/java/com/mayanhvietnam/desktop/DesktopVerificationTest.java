package com.mayanhvietnam.desktop;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JPanel;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Bộ kiểm thử đơn vị và kiểm thử tích hợp CSDL MySQL cho phần mềm Desktop Máy Ảnh Việt Nam.
 */
class DesktopVerificationTest {

    @Test
    @DisplayName("TC01: Kiểm thử công thức tính tiền cọc theo từng mốc giá trị đơn hàng")
    void testCalculateDepositBoundaries() {
        assertEquals(0L, CartPanel.calculateDeposit(0L));
        assertEquals(0L, CartPanel.calculateDeposit(-500_000L));
        assertEquals(50_000L, CartPanel.calculateDeposit(50_000L));
        assertEquals(99_999L, CartPanel.calculateDeposit(99_999L));
        assertEquals(100_000L, CartPanel.calculateDeposit(100_000L));
        assertEquals(360_000L, CartPanel.calculateDeposit(3_600_000L));
        assertEquals(750_000L, CartPanel.calculateDeposit(5_000_000L));
        assertEquals(1_980_000L, CartPanel.calculateDeposit(13_200_000L));
        assertEquals(3_000_000L, CartPanel.calculateDeposit(24_400_000L));
        assertEquals(5_000_000L, CartPanel.calculateDeposit(38_900_000L));
        assertEquals(5_000_000L, CartPanel.calculateDeposit(100_000_000L));
    }

    @Test
    @DisplayName("TC02: Kiểm thử StoreState (so sánh tối đa 3 SP, xem gần đây tối đa 12, giỏ vãng lai)")
    void testStoreStateLimitsAndGuestCart() {
        StoreState state = new StoreState();
        assertTrue(state.toggleCompare(1L));
        assertTrue(state.toggleCompare(2L));
        assertTrue(state.toggleCompare(3L));
        assertFalse(state.toggleCompare(4L), "Không được vượt quá 3 sản phẩm so sánh");
        assertEquals(3, state.compareCount());
        assertTrue(state.toggleCompare(2L), "Bỏ chọn sản phẩm đang so sánh phải thành công");
        assertEquals(2, state.compareCount());

        for (long i = 1; i <= 15; i++) state.recordViewed(i);
        assertEquals(12, state.recentlyViewedIds().size());
        assertEquals(15L, state.recentlyViewedIds().get(0));

        assertTrue(state.toggleGuestWishlist(10L));
        assertFalse(state.toggleGuestWishlist(10L));

        Product p = new Product();
        p.id = 99L;
        p.name = "Sony Alpha A7 IV";
        p.officialPrice = 50_000_000L;
        p.stockQuantity = 5;
        state.addGuestCartNew(p, null, "official", 2);
        state.addGuestCartNew(p, null, "official", 2);
        assertEquals(1, state.guestCart().size());
        assertEquals(4, state.guestCart().get(0).quantity);

        UsedUnit u = new UsedUnit();
        u.id = 501L;
        u.productId = 99L;
        u.price = 38_000_000L;
        assertTrue(state.addGuestCartUsed(p, u));
        assertFalse(state.addGuestCartUsed(p, u), "Không được thêm trùng cùng một máy cũ");
    }

    @Test
    @DisplayName("TC03: Kiểm thử kiến trúc thuần Java Swing (không phụ thuộc Web/Android)")
    void testPureJavaSwingHierarchy() {
        assertTrue(JFrame.class.isAssignableFrom(MainFrame.class));
        assertTrue(JPanel.class.isAssignableFrom(FeaturePanel.class));
        assertTrue(JPanel.class.isAssignableFrom(HomePanel.class));
        assertTrue(JPanel.class.isAssignableFrom(ShopPanel.class));
        assertTrue(JPanel.class.isAssignableFrom(CartPanel.class));
        assertTrue(JPanel.class.isAssignableFrom(DashboardPanel.class));
        assertTrue(JPanel.class.isAssignableFrom(PosPanel.class));
        assertTrue(JPanel.class.isAssignableFrom(OrderPanel.class));
        assertTrue(JPanel.class.isAssignableFrom(ProductPanel.class));
        assertTrue(JPanel.class.isAssignableFrom(UsedUnitsPanel.class));
        assertTrue(JPanel.class.isAssignableFrom(BarChart.class));
        assertTrue(JDialog.class.isAssignableFrom(ProductDetailDialog.class));
        assertTrue(JDialog.class.isAssignableFrom(CompareDialog.class));
        assertTrue(JDialog.class.isAssignableFrom(OrderSuccessDialog.class));
        assertTrue(JDialog.class.isAssignableFrom(ProductDialog.class));
        assertTrue(JDialog.class.isAssignableFrom(ForgotPasswordDialog.class));
    }

    @Test
    @DisplayName("TC04: Kiểm thử kết nối MySQL JDBC, xác thực PBKDF2-SHA256 và phân quyền 3 vai trò")
    void testDatabaseAuthAndDashboardStoredProcedure() throws Exception {
        DatabaseConfig config = DatabaseConfig.load();
        DatabaseClient client = new DatabaseClient(config);
        client.testConnection();

        UserSession admin = client.signIn("admin@mayanhvietnam.com", "123456");
        assertTrue(admin.isAdmin());
        assertFalse(admin.isGuest());

        DatabaseClient.DashboardStats stats = client.loadDashboardStats();
        assertTrue(stats.totalProducts() > 0);
        assertTrue(stats.availableUsedUnits() > 0);
        assertTrue(stats.totalOrders() > 0);
        assertTrue(stats.totalRevenue() >= 0);

        UserSession staff = client.signIn("nhanvien@mayanhvietnam.com", "123456");
        assertTrue(staff.isStaff());

        UserSession customer = client.signIn("nguoidung@mayanhvietnam.com", "123456");
        assertTrue(customer.isCustomer());

        assertThrows(IOException.class, () -> client.signIn("admin@mayanhvietnam.com", "sai_mat_khau"));
        assertThrows(IOException.class, () -> client.signIn("khongtontai@example.com", "123456"));
    }

    @Test
    @DisplayName("TC05: Kiểm thử Transaction đặt hàng, Trigger chặn giao chưa cọc, Stored Procedure xác nhận cọc và hoàn kho khi hủy")
    void testOrderTransactionTriggerStoredProcedureAndRollbackRestore() throws Exception {
        DatabaseConfig config = DatabaseConfig.load();
        DatabaseClient client = new DatabaseClient(config);
        client.signIn("admin@mayanhvietnam.com", "123456");

        List<Product> active = client.loadActiveProducts();
        Product target = active.stream()
                .filter(p -> p.stockQuantity >= 2 && p.officialPrice >= 5_000_000L)
                .findFirst()
                .orElseThrow();
        int initialStock = target.stockQuantity;

        CartItem cartItem = new CartItem();
        cartItem.productId = target.id;
        cartItem.itemType = "new";
        cartItem.pricingTier = "official";
        cartItem.quantity = 1;
        cartItem.product = target;

        DatabaseClient.OrderResult created = null;
        try {
            // 1. Đặt hàng mới trong Transaction -> trừ tồn kho đi 1
            created = client.placeOrder(
                    "Anh", "Khách Kiểm Thử JUnit", "0909123456",
                    "test@mayanhvietnam.com", "123 Nguyễn Văn Cừ, Ninh Kiều, Cần Thơ",
                    "Đơn kiểm thử tự động", "BANK_TRANSFER", List.of(cartItem));
            assertNotNull(created);
            assertEquals("pending", created.status());
            assertEquals("pending_qr", created.paymentStatus());
            assertTrue(created.depositAmount() > 0);
            assertEquals(initialStock - 1, queryProductStock(config, target.id));

            // 2. Trigger trg_orders_enforce_deposit_before_shipping phải chặn chuyển sang shipping khi chưa cọc
            final long createdId = created.orderId();
            IOException triggerEx = assertThrows(IOException.class,
                    () -> client.updateOrderStatus(createdId, "shipping"));
            assertTrue(triggerEx.getMessage().contains("tiền cọc") || triggerEx.getMessage().contains("Đang giao"),
                    "Thông báo lỗi từ Trigger phải giải thích rõ chưa nhận tiền cọc: " + triggerEx.getMessage());

            // 3. Gọi Stored Procedure sp_confirm_order_deposit qua confirmQrDeposit
            DatabaseClient.DepositStatusResult paid = client.confirmQrDeposit(created.orderCode(), created.paymentAccessToken());
            assertEquals("deposit_paid", paid.paymentStatus());
            assertEquals("confirmed", paid.status());
            assertFalse(paid.transactionCode().isBlank());

            // 4. Hủy đơn hàng -> Transaction tự động hoàn lại tồn kho về ban đầu
            client.updateOrderStatus(createdId, "cancelled");
            assertEquals(initialStock, queryProductStock(config, target.id));
        } finally {
            // Dọn sạch đơn kiểm thử để không làm thay đổi dữ liệu mẫu của đồ án
            if (created != null) {
                try (Connection conn = DriverManager.getConnection(config.jdbcUrl(), config.user(), config.password());
                     PreparedStatement ps = conn.prepareStatement("DELETE FROM orders WHERE id = ?")) {
                    ps.setLong(1, created.orderId());
                    ps.executeUpdate();
                }
            }
        }
    }

    @Test
    @DisplayName("TC06: Kiểm thử Trigger đồng bộ kho máy cũ (used_count & min_used_price)")
    void testUsedUnitTriggersSyncProductStats() throws Exception {
        DatabaseConfig config = DatabaseConfig.load();
        DatabaseClient client = new DatabaseClient(config);
        client.signIn("admin@mayanhvietnam.com", "123456");

        List<Product> products = client.loadActiveProducts();
        Product product = products.get(0);
        int oldUsedCount = product.usedCount;
        long oldMinUsed = product.minUsedPrice;

        long insertedId = -1L;
        try (Connection conn = DriverManager.getConnection(config.jdbcUrl(), config.user(), config.password())) {
            String sql = "INSERT INTO used_units (product_id, branch_id, condition_grade, serial_number, shutter_count, price, warranty_months, test_days, is_available) "
                    + "VALUES (?, 2, 'Like new', 'TEST-SN-9999', '1.200 shots', 1000000, 6, 7, 1)";
            try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, product.id);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    assertTrue(keys.next());
                    insertedId = keys.getLong(1);
                }
            }

            // Trigger trg_used_units_after_insert phải cập nhật used_count + 1 và min_used_price <= 1_000_000
            long[] afterInsert = queryProductUsedStats(conn, product.id);
            assertEquals(oldUsedCount + 1, afterInsert[0]);
            assertEquals(oldMinUsed > 0 ? Math.min(oldMinUsed, 1_000_000L) : 1_000_000L, afterInsert[1]);
        } finally {
            if (insertedId > 0) {
                try (Connection conn = DriverManager.getConnection(config.jdbcUrl(), config.user(), config.password());
                     PreparedStatement del = conn.prepareStatement("DELETE FROM used_units WHERE id = ?")) {
                    del.setLong(1, insertedId);
                    del.executeUpdate();
                    // Trigger trg_used_units_after_delete phải khôi phục lại đúng số liệu cũ
                    long[] afterDelete = queryProductUsedStats(conn, product.id);
                    assertEquals(oldUsedCount, afterDelete[0]);
                    assertEquals(oldMinUsed, afterDelete[1]);
                }
            }
        }
    }

    @Test
    @DisplayName("TC07: Kiểm thử tính giá hợp lệ, toàn bộ SP đang bán có giá dương và chặn đặt hàng giá 0đ")
    void testProductPricingAndZeroPriceGuard() throws Exception {
        Product sample = new Product();
        sample.officialPrice = 24_990_000L;
        sample.importPrice = 22_700_000L;
        sample.cashDiscount = 500_000L;
        assertEquals(24_490_000L, sample.effectivePrice());
        assertEquals(22_200_000L, sample.effectiveImportPrice());
        assertTrue(sample.hasImportPrice());

        Order paidOrder = new Order();
        paidOrder.status = "confirmed";
        paidOrder.paymentStatus = "deposit_paid";
        assertTrue(paidOrder.countsAsRevenue());
        paidOrder.status = "cancelled";
        assertFalse(paidOrder.countsAsRevenue());

        DatabaseConfig config = DatabaseConfig.load();
        DatabaseClient client = new DatabaseClient(config);
        List<Product> active = client.loadActiveProducts();
        assertFalse(active.isEmpty());
        for (Product p : active) {
            assertTrue(p.effectivePrice() > 0, "Sản phẩm đang bán phải có giá dương: " + p.sku + " - " + p.name);
        }

        // Kiểm chứng lớp bảo vệ chặn đặt hàng nếu một sản phẩm bị sửa giá về 0đ trong CSDL
        client.signIn("admin@mayanhvietnam.com", "123456");
        Product target = active.get(0);
        long oldOfficial = target.officialPrice;
        long oldImport = target.importPrice;
        try (Connection conn = DriverManager.getConnection(config.jdbcUrl(), config.user(), config.password())) {
            try (PreparedStatement ps = conn.prepareStatement("UPDATE products SET official_price = 0, import_price = 0 WHERE id = ?")) {
                ps.setLong(1, target.id);
                ps.executeUpdate();
            }
            CartItem item = new CartItem();
            item.productId = target.id;
            item.itemType = "new";
            item.pricingTier = "official";
            item.quantity = 1;
            IOException ex = assertThrows(IOException.class, () -> client.placeOrder(
                    "Anh", "Test Zero Price", "0909000111", "t@test.com", "Cần Thơ", "", "COD", List.of(item)));
            assertTrue(ex.getMessage().contains("giá bán hợp lệ"));
        } finally {
            try (Connection conn = DriverManager.getConnection(config.jdbcUrl(), config.user(), config.password());
                 PreparedStatement ps = conn.prepareStatement("UPDATE products SET official_price = ?, import_price = ? WHERE id = ?")) {
                ps.setLong(1, oldOfficial);
                ps.setLong(2, oldImport);
                ps.setLong(3, target.id);
                ps.executeUpdate();
            }
        }
    }

    @Test
    @DisplayName("TC08: Kiểm thử Quên mật khẩu (OTP 6 số có giới hạn sai), Đổi mật khẩu và Admin đặt lại mật khẩu")
    void testForgotResetChangeAndAdminPasswordFlows() throws Exception {
        DatabaseConfig config = DatabaseConfig.load();
        DatabaseClient client = new DatabaseClient(config);
        client.signIn("admin@mayanhvietnam.com", "123456");

        String testEmail = "junit.reset." + System.currentTimeMillis() + "@mayanhvietnam.com";
        String testPhone = "0988777666";
        Customer created = null;
        try {
            // 1. Admin tạo tài khoản nhân viên mới
            created = client.adminCreateUser(testEmail, "init123", "Anh", "JUnit Reset User", testPhone, "Cần Thơ", "staff");
            assertNotNull(created.id);
            assertEquals("staff", created.role);

            // 2. Đăng xuất -> Quên mật khẩu: sai SĐT bị chặn, đúng SĐT sinh OTP 6 số
            client.signOut();
            assertThrows(IOException.class, () -> client.requestPasswordReset(testEmail, "0900000999"));
            DatabaseClient.PasswordResetChallenge challenge = client.requestPasswordReset(testEmail, "0988 777-666");
            assertTrue(challenge.otpCode().matches("\\d{6}"));
            assertEquals(5, challenge.expiresInMinutes());

            // 3. Nhập sai OTP bị từ chối và báo số lần thử còn lại
            String wrongOtp = "000000".equals(challenge.otpCode()) ? "111111" : "000000";
            IOException wrongEx = assertThrows(IOException.class,
                    () -> client.resetPasswordWithOtp(testEmail, wrongOtp, "newPass123"));
            assertTrue(wrongEx.getMessage().contains("còn 4 lần thử"));

            // 4. Nhập đúng OTP -> đặt lại mật khẩu thành công, mật khẩu cũ hết hiệu lực, OTP không dùng lại được
            client.resetPasswordWithOtp(testEmail, challenge.otpCode(), "newPass123");
            assertThrows(IOException.class, () -> client.signIn(testEmail, "init123"));
            assertThrows(IOException.class, () -> client.resetPasswordWithOtp(testEmail, challenge.otpCode(), "other123"));
            UserSession afterReset = client.signIn(testEmail, "newPass123");
            assertEquals("staff", afterReset.role());

            // 5. Đổi mật khẩu khi đang đăng nhập (sai mật khẩu hiện tại bị chặn, đúng thì đổi thành công)
            assertThrows(IOException.class, () -> client.changePassword("wrongCur", "changed456"));
            client.changePassword("newPass123", "changed456");
            client.signOut();
            assertThrows(IOException.class, () -> client.signIn(testEmail, "newPass123"));
            assertNotNull(client.signIn(testEmail, "changed456"));

            // 6. Admin đặt lại mật khẩu trực tiếp cho tài khoản này
            client.signIn("admin@mayanhvietnam.com", "123456");
            client.adminResetUserPassword(created.id, "adminSet789");
            client.signOut();
            assertThrows(IOException.class, () -> client.signIn(testEmail, "changed456"));
            assertNotNull(client.signIn(testEmail, "adminSet789"));
        } finally {
            if (created != null && created.id != null) {
                try (Connection conn = DriverManager.getConnection(config.jdbcUrl(), config.user(), config.password());
                     PreparedStatement ps = conn.prepareStatement("DELETE FROM users WHERE id = ?")) {
                    ps.setString(1, created.id);
                    ps.executeUpdate();
                }
            }
        }
    }

    @Test
    @DisplayName("TC09: Kiểm thử Khách hàng tự hủy đơn chờ xác nhận (hoàn tồn kho) và chặn hủy đơn đã cọc")
    void testCustomerSelfCancelAndPaidOrderGuard() throws Exception {
        DatabaseConfig config = DatabaseConfig.load();
        DatabaseClient client = new DatabaseClient(config);
        client.signIn("nguoidung@mayanhvietnam.com", "123456");

        Product target = client.loadActiveProducts().stream()
                .filter(p -> p.stockQuantity >= 3 && p.officialPrice >= 2_000_000L)
                .findFirst()
                .orElseThrow();
        int initialStock = target.stockQuantity;

        CartItem item = new CartItem();
        item.productId = target.id;
        item.itemType = "new";
        item.pricingTier = "official";
        item.quantity = 1;
        item.product = target;

        DatabaseClient.OrderResult pendingOrder = null;
        DatabaseClient.OrderResult paidOrder = null;
        try {
            // 1. Đơn COD chờ xác nhận chưa cọc -> khách tự hủy thành công và tồn kho được hoàn nguyên
            pendingOrder = client.placeOrder("Anh", "Người dùng Demo", "0901234567",
                    "nguoidung@mayanhvietnam.com", "123 Nguyễn Huệ", "JUnit self-cancel", "COD", List.of(item));
            assertEquals(initialStock - 1, queryProductStock(config, target.id));
            client.cancelMyOrder(pendingOrder.orderId());
            assertEquals(initialStock, queryProductStock(config, target.id));

            // 2. Đơn chuyển khoản QR đã xác nhận cọc -> chặn khách tự hủy
            paidOrder = client.placeOrder("Anh", "Người dùng Demo", "0901234567",
                    "nguoidung@mayanhvietnam.com", "123 Nguyễn Huệ", "JUnit paid guard", "BANK_TRANSFER", List.of(item));
            client.confirmQrDeposit(paidOrder.orderCode(), paidOrder.paymentAccessToken());
            final long paidId = paidOrder.orderId();
            assertThrows(IOException.class, () -> client.cancelMyOrder(paidId));

            // Admin hủy đơn đã cọc ở cuối test để hoàn lại tồn kho
            client.signIn("admin@mayanhvietnam.com", "123456");
            client.updateOrderStatus(paidId, "cancelled");
            assertEquals(initialStock, queryProductStock(config, target.id));
        } finally {
            try (Connection conn = DriverManager.getConnection(config.jdbcUrl(), config.user(), config.password());
                 PreparedStatement ps = conn.prepareStatement("DELETE FROM orders WHERE id = ?")) {
                if (pendingOrder != null) { ps.setLong(1, pendingOrder.orderId()); ps.executeUpdate(); }
                if (paidOrder != null) { ps.setLong(1, paidOrder.orderId()); ps.executeUpdate(); }
            }
        }
    }

    @Test
    @DisplayName("TC10: Kiểm thử cấu hình Gmail SMTP, chuẩn hóa App Password và mẫu email OTP HTML")
    void testGmailSmtpConfigAndOtpEmailTemplate() {
        DatabaseConfig.SmtpConfig empty = new DatabaseConfig.SmtpConfig("smtp.gmail.com", 587, "", "", "Máy Ảnh Việt Nam");
        assertFalse(empty.isConfigured());
        IOException ex = assertThrows(IOException.class,
                () -> OtpMailService.sendPasswordResetOtp(empty, "user@gmail.com", "Khách", "123456", 5));
        assertTrue(ex.getMessage().contains("local.properties"));

        DatabaseConfig.SmtpConfig valid = new DatabaseConfig.SmtpConfig(
                "smtp.gmail.com", 587, "shop@gmail.com", "abcd efgh ijkl mnop", "Máy Ảnh Việt Nam");
        assertTrue(valid.isConfigured());
        assertEquals("abcdefghijklmnop", valid.cleanAppPassword());

        String html = OtpMailService.buildHtmlBody("Đinh <Lắm>", "654321", 5);
        assertTrue(html.contains("654321"));
        assertTrue(html.contains("MÁY ẢNH VIỆT NAM"));
        assertTrue(html.contains("Đinh &lt;Lắm&gt;"), "Phải escape HTML ký tự đặc biệt");
    }

    private static int queryProductStock(DatabaseConfig config, long productId) throws Exception {
        try (Connection conn = DriverManager.getConnection(config.jdbcUrl(), config.user(), config.password());
             PreparedStatement ps = conn.prepareStatement("SELECT stock_quantity FROM products WHERE id = ?")) {
            ps.setLong(1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next());
                return rs.getInt(1);
            }
        }
    }

    private static long[] queryProductUsedStats(Connection conn, long productId) throws Exception {
        try (PreparedStatement ps = conn.prepareStatement("SELECT used_count, min_used_price FROM products WHERE id = ?")) {
            ps.setLong(1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next());
                return new long[] { rs.getLong(1), rs.getLong(2) };
            }
        }
    }
}
