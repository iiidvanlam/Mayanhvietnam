# Máy Ảnh Việt Nam — Phần mềm Desktop (Java 17 Swing + MySQL JDBC)

Đề tài phần mềm ứng dụng Desktop bán hàng và quản lý cửa hàng máy ảnh, viết bằng **Java 17 (Swing + FlatLaf + Java2D)** kết nối trực tiếp cơ sở dữ liệu **MySQL / MariaDB** qua chuẩn **JDBC (`PreparedStatement`, `CallableStatement`, Transaction)** — hoạt động **100% offline**, không phải website.

## Cấu trúc thư mục đồ án

- `desktop-app/` — Mã nguồn chính ứng dụng Desktop Java 17 (47 file Java + 205 ảnh sản phẩm cục bộ trong `desktop-app/assets/images/`, mở trực tiếp được bằng Eclipse / IntelliJ / VS Code).
- `database/` — Script cơ sở dữ liệu chuẩn MySQL (tương thích XAMPP MariaDB 10.4+, MySQL 5.7+, MySQL 8.0+):
  - [01_schema.sql](database/01_schema.sql) — 13 bảng chuẩn hóa InnoDB (`utf8mb4`), đầy đủ khóa chính, khóa ngoại, 4 Trigger và 3 Stored Procedure.
  - [02_seed_data.sql](database/02_seed_data.sql) — Dữ liệu thực tế gồm 101 sản phẩm (77 đang bán), 83 máy cũ (73 sẵn hàng), 24 danh mục cha-con, 41 thương hiệu, 5 chi nhánh, 11 đơn mẫu và 5 tài khoản demo.
- `start-app.bat` — File chạy nhanh 1 chạm (tự bật XAMPP MySQL cổng `3307` nếu chưa chạy và mở phần mềm).
- `start-mysql.bat` & `import-database.bat` — Bật nhanh XAMPP MySQL cổng `3307` và nạp/reset lại CSDL `mayanh_vietnam`.
- `local.properties.example` — File mẫu cấu hình kết nối MySQL (`DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`).
- `_archive_khong_lien_quan/` — Lưu riêng các phần cũ không thuộc đề tài Desktop MySQL (Android `app/`, `scripts/`, bản sao Supabase cũ). Khi đóng gói nộp bài, không cần nén thư mục này.

## Tài khoản đăng nhập demo (mật khẩu chung: `123456`)

| Vai trò | Email đăng nhập | Mật khẩu |
|---|---|---|
| **Quản trị viên (`admin`)** | `admin@mayanhvietnam.com` *(hoặc `dinhlamtq2000@gmail.com`)* | `123456` |
| **Nhân viên (`staff`)** | `nhanvien@mayanhvietnam.com` | `123456` |
| **Khách hàng (`customer`)** | `nguoidung@mayanhvietnam.com` | `123456` |
| **Khách vãng lai (`guest`)** | Bấm nút **"Xem cửa hàng không cần đăng nhập"** | — |

## Cách chạy nhanh trên Windows

1. **Cách dễ nhất (1 chạm):** Nháy đúp [start-app.bat](start-app.bat) ở thư mục gốc `d:\MayAnh`.
2. **Hoặc chạy bằng lệnh PowerShell:**
   ```powershell
   .\start-mysql.bat
   .\gradlew.bat run --no-daemon
   ```
3. **Chạy trên máy khác (dùng MySQL / XAMPP cổng chuẩn `3306`):**
   - Nạp lần lượt `database/01_schema.sql` và `database/02_seed_data.sql` bằng phpMyAdmin / MySQL Workbench / dòng lệnh.
   - Sửa `DB_PORT=3306` và `DB_PASSWORD` trong `local.properties`.

## Mở bằng Eclipse IDE

1. Chọn **File → Import → Gradle → Existing Gradle Project** (hoặc **General → Existing Projects into Workspace**).
2. Chọn thư mục `desktop-app`, chọn **JDK 17** → **Finish**.
3. Chạy `start-mysql.bat` (hoặc bật MySQL trên máy), sau đó mở `DesktopApplication.java` → chuột phải → **Run As → Java Application**.

## Chức năng chính theo 4 chế độ truy cập

- **Khách vãng lai**: Trang chủ (Banner nổi bật, Flash Sale đếm ngược, kệ sản phẩm), Cửa hàng lọc nâng cao, So sánh tối đa 3 sản phẩm, Giỏ hàng, Đặt hàng & thanh toán tiền cọc qua mã QR mô phỏng offline.
- **Người dùng (`customer`)**: Toàn bộ chức năng mua sắm + Yêu thích (`wishlists`), Giỏ hàng lưu DB (`cart_items`), Đơn hàng của tôi (thanh toán cọc QR lại & tự hủy đơn chờ xác nhận), Quên/Đặt lại mật khẩu bằng OTP 6 số, Cập nhật hồ sơ & Đổi mật khẩu.
- **Nhân viên (`staff`)**: Bán hàng tại quầy (POS) & in hóa đơn, Xử lý đơn hàng (có Trigger chặn giao khi chưa nhận cọc & tự hoàn tồn kho khi hủy đơn), Xác nhận tiền cọc thủ công (`sp_confirm_order_deposit`), Tra cứu kho sản phẩm / kho máy cũ / khách hàng / chi nhánh (chỉ xem), Quên/Đổi mật khẩu cá nhân.
- **Quản trị viên (`admin`)**: Tổng quan & biểu đồ doanh thu 6/12 tháng (`sp_get_admin_dashboard_stats`), Top 5 bán chạy, Bán tại quầy (POS), Quản lý đơn hàng, CRUD Sản phẩm (chọn ảnh từ máy tính lưu cục bộ, giá kép, thông số kỹ thuật, biến thể), Kho máy cũ (Trigger tự đồng bộ số máy cũ & giá thấp nhất), Danh mục, Thương hiệu, Chi nhánh, Khách & Nhân sự (tạo tài khoản mới, phân quyền 3 vai trò và đặt lại mật khẩu trực tiếp).

Chi tiết đầy đủ xem thêm trong [desktop-app/README.md](desktop-app/README.md) và [desktop-app/DESKTOP_SPEC.md](desktop-app/DESKTOP_SPEC.md).
