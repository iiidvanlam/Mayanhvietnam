# Máy Ảnh Việt Nam — Phần mềm Desktop (Java 17 Swing + MySQL JDBC)

Ứng dụng desktop bán hàng và quản lý cửa hàng máy ảnh viết bằng **Java 17 (Swing + FlatLaf + Java2D)**, kết nối cơ sở dữ liệu **MySQL / MariaDB** trực tiếp bằng chuẩn **JDBC (`mysql-connector-j`)**, lưu toàn bộ ảnh sản phẩm cục bộ và hoạt động **100% offline**.

## 4 chế độ truy cập & phân quyền

1. **Khách vãng lai (`guest`)**: Vào xem cửa hàng và đặt hàng ngay không cần đăng nhập (giỏ hàng, yêu thích, so sánh, đặt hàng + thanh toán cọc mã QR nội bộ).
2. **Người dùng / Khách hàng (`customer`)**:
   - **Trang chủ**: Hero Banner tự chạy sản phẩm nổi bật, Flash Sale có đồng hồ đếm ngược, kệ *Máy ảnh* / *Ống kính* (chuyển Mới/Cũ), *Flycam & Action Cam*, *Studio & Phụ kiện*, *Đã xem gần đây*.
   - **Cửa hàng**: Lưới thẻ sản phẩm kèm ảnh thật cục bộ (`.webp`/`.jpg`/`.png`), lọc chuyên sâu theo loại sản phẩm, danh mục, thương hiệu, dòng chi tiết (`sub_type`), khoảng giá, tình trạng (Còn mới / Có máy cũ / Flash Sale) và Yêu thích.
   - **Chi tiết sản phẩm**: Thư viện nhiều góc ảnh + phóng to ảnh + mở Video Review, chọn **Biến thể (`product_variants`)**, chuyển **Giá kép (Chính hãng / Nhập khẩu)**, xem Quà tặng, Bảng thông số kỹ thuật (`specs_json`), Trong hộp gồm có (`in_the_box`), và chọn mua **Máy cũ (`used_units`)**.
   - **So sánh sản phẩm**: So sánh song song tối đa 3 sản phẩm (tô màu dòng khác biệt).
   - **Giỏ hàng & Thanh toán cọc mã QR**: Đặt hàng trong Transaction MySQL tự kiểm tra & trừ tồn kho, hiện mã QR chuyển khoản nội bộ (Java2D) và xác nhận tiền cọc qua Stored Procedure `sp_confirm_order_deposit`.
   - **Đơn hàng của tôi, Chi nhánh & Tài khoản của tôi**.
3. **Nhân viên (`staff`)**:
   - **Bán hàng tại quầy (POS)**: Chọn hàng mới hoặc máy cũ, chọn khách có sẵn hoặc khách lẻ, tạo đơn trong Transaction MySQL và in hóa đơn.
   - **Xử lý đơn hàng**: Xem đơn, xác nhận tiền cọc thủ công (`sp_confirm_order_deposit`), chuyển trạng thái giao hàng / hoàn tất (bảo vệ bằng Trigger `trg_orders_enforce_deposit_before_shipping`) / hủy đơn (tự hoàn tồn kho & máy cũ), xuất CSV.
   - **Tra cứu (chỉ xem)**: Kho sản phẩm, Kho máy cũ, Khách hàng & lịch sử mua hàng, Chi nhánh.
4. **Quản trị viên (`admin`)**:
   - **Tổng quan & báo cáo**: 6 thẻ thống kê gọi Stored Procedure `sp_get_admin_dashboard_stats`, biểu đồ cột doanh thu 6/12 tháng, Top 5 sản phẩm bán chạy, đơn mới nhất.
   - **Toàn quyền quản lý**: Bán tại quầy (POS), Đơn hàng, **Sản phẩm** (chọn ảnh từ máy tính lưu vào `assets/images/uploads/`, chỉnh đủ giá nhập khẩu, giảm giá, Flash Sale, thông số kỹ thuật, trong hộp, quà tặng và biến thể), **Kho máy cũ (`used_units`)**, Danh mục (cha – con), Thương hiệu, Chi nhánh, **Khách & Nhân sự** (phân quyền `Khách hàng / Nhân viên / Quản trị viên`).

## Chạy trên Windows

1. Chạy `..\start-mysql.bat` (hoặc bật MySQL và chỉnh `..\local.properties`).
2. Chạy ứng dụng:
```powershell
..\gradlew.bat -p . run --no-daemon
```
Hoặc chạy 1 chạm từ thư mục gốc `d:\MayAnh`:
```powershell
.\start-app.bat
```

## Mở bằng Eclipse

1. Chọn **File → Import → Gradle → Existing Gradle Project** (hoặc **General → Existing Projects into Workspace**).
2. Chọn thư mục `desktop-app`, chọn JDK 17 rồi bấm **Finish**.
3. Mở `DesktopApplication.java` → **Run As → Java Application**.
