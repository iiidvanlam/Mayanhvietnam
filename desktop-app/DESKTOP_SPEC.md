# Đặc tả bản desktop Máy Ảnh Việt Nam (Java 17 + MySQL JDBC)

## Mục tiêu

Xây dựng phần mềm cửa hàng máy ảnh dạng ứng dụng desktop Java (Swing + FlatLaf) chạy **100% offline** trên Windows, mở được bằng Eclipse/VS Code, sử dụng cơ sở dữ liệu **MySQL / MariaDB** qua chuẩn **JDBC** (`mysql-connector-j`) với **4 chế độ truy cập** (**Khách vãng lai**, **Người dùng (`customer`)**, **Nhân viên (`staff`)**, **Quản trị viên (`admin`)**).

## Kiến trúc CSDL MySQL (`database/01_schema.sql`, `database/02_seed_data.sql`)

- **13 bảng chuẩn hóa InnoDB (`utf8mb4_unicode_ci`)**: `users`, `categories` (cha-con), `brands`, `branches`, `products`, `product_variants`, `used_units`, `wishlists`, `cart_items`, `orders`, `order_items`, `payment_transactions`, `password_resets`.
- **Bảo mật mật khẩu & Khôi phục OTP**: Băm mật khẩu chuẩn `PBKDF2WithHmacSHA256` (65.536 vòng lặp + salt ngẫu nhiên 16 byte); hỗ trợ **Quên mật khẩu & Đặt lại mật khẩu bằng mã OTP 6 chữ số** (lưu băm trong `password_resets`, hạn 5 phút, tối đa 5 lần thử), **Đổi mật khẩu** trong hồ sơ cá nhân và **Admin đặt lại mật khẩu / tạo tài khoản trực tiếp**.
- **4 Trigger MySQL**:
  - `trg_used_units_after_insert`, `trg_used_units_after_update`, `trg_used_units_after_delete`: tự động cập nhật `products.used_count` và `products.min_used_price`.
  - `trg_orders_enforce_deposit_before_shipping`: chặn chuyển đơn sang `shipping` / `completed` nếu đơn có yêu cầu cọc mà chưa thanh toán cọc (`SIGNAL SQLSTATE '45000'`).
- **3 Stored Procedure**:
  - `sp_sync_product_used_stats(p_product_id)`
  - `sp_get_admin_dashboard_stats()`
  - `sp_confirm_order_deposit(p_order_code, p_method, p_confirmed_by, p_note)`
- **Transaction JDBC (`conn.setAutoCommit(false)`)**: Áp dụng cho đặt hàng (`placeOrder`), bán tại quầy (`createPosOrder`) và hủy đơn hoàn tồn kho (`updateOrderStatus`) kết hợp khóa dòng `SELECT ... FOR UPDATE`.

## Phạm vi chức năng

- Giao diện desktop Java Swing thuần hiện đại (**FlatLaf 3.5.4**, bộ icon vector Java2D `NavIcons`, thanh điều hướng tối Obsidian, thẻ bo góc, badge pill), hoàn toàn không phải website.
- **Khách vãng lai & Người dùng (`guest` / `customer`)**:
  - **Trang chủ (`HomePanel`)**: Hero Banner, Flash Sale đếm ngược, kệ sản phẩm theo danh mục & mới xem gần đây.
  - **Cửa hàng (`ShopPanel` + `ProductCardFactory`)**: lưới thẻ sản phẩm với 205 ảnh thật lưu cục bộ (`desktop-app/assets/images/`), bộ lọc nâng cao (danh mục, hãng, khoảng giá, sắp xếp, yêu thích).
  - **Chi tiết sản phẩm (`ProductDetailDialog`)**: thư viện nhiều góc chụp & phóng to ảnh, chọn phiên bản (`product_variants`), chọn giá Chính hãng / Nhập khẩu, thông số kỹ thuật (`specs_json`), bộ sản phẩm trong hộp (`in_the_box`), quà tặng khuyến mãi (`promo_gifts`), mở video đánh giá, chọn máy cũ (`used_units`), thêm vào so sánh.
  - **So sánh sản phẩm (`CompareDialog`)**: so sánh song song tối đa 3 sản phẩm theo giá, thương hiệu và thông số kỹ thuật.
  - **Giỏ hàng & Thanh toán cọc QR (`CartPanel` + `OrderSuccessDialog`)**: giỏ hàng cục bộ cho khách vãng lai (`StoreState`) và lưu MySQL (`cart_items`) cho khách đăng nhập; hộp thoại vẽ mã QR chuyển khoản bằng Java2D và nút xác nhận thanh toán cọc nội bộ gọi Stored Procedure `sp_confirm_order_deposit` ghi nhận vào `payment_transactions`.
  - **Đơn hàng của tôi (`MyOrdersPanel`)**, **Chi nhánh (`StoreBranchesPanel`)**, **Hồ sơ cá nhân (`ProfilePanel`)**.
- **Nhân viên (`staff`)**:
  - Bán hàng tại quầy (`PosPanel`) cho cả khách có tài khoản và khách lẻ, hàng mới & máy cũ, in hóa đơn.
  - Xử lý đơn hàng (`OrderPanel`), xác nhận nhận cọc thủ công, xuất CSV.
  - Tra cứu kho sản phẩm, kho máy cũ (`UsedUnitsPanel`), khách hàng và chi nhánh (chỉ xem).
- **Quản trị viên (`admin`)**:
  - **Tổng quan & báo cáo (`DashboardPanel`)**: 6 thẻ chỉ số từ `sp_get_admin_dashboard_stats`, biểu đồ cột doanh thu 6/12 tháng (`BarChart`), Top 5 sản phẩm bán chạy, đơn mới nhất.
  - Toàn quyền quản lý CRUD: Sản phẩm (`ProductPanel`, `ProductDialog` 3 tab kèm chọn ảnh từ máy tính lưu vào `assets/images/uploads/` & CRUD biến thể), Kho máy cũ (`UsedUnitsPanel`), Danh mục cha-con (`CategoryPanel`), Thương hiệu (`BrandPanel`), Chi nhánh (`BranchPanel`), và Khách hàng / Phân quyền 3 vai trò (`CustomerPanel`).

## Công nghệ

- Java 17, Swing, **FlatLaf 3.5.4**, Java2D (`NavIcons`, `BarChart`, `RoundedPanel`, `QrCodeBox`), Gradle.
- **MySQL / MariaDB** + **JDBC (`com.mysql:mysql-connector-j:8.4.0`)**.
- Gson 2.11.0 (đọc/ghi JSON specs & gallery) và TwelveMonkeys `imageio-webp` 3.12.0 (giải mã ảnh WebP/JPG/PNG cục bộ kèm LRU cache giới hạn bộ nhớ).

## Cấu trúc mã nguồn (`desktop-app/src/main/java/com/mayanhvietnam/desktop/`)

- **Khung ứng dụng & Giao diện**: `DesktopApplication.java`, `MainFrame.java`, `ForgotPasswordDialog.java`, `AppContext.java`, `StoreState.java`, `Ui.java`, `NavIcons.java`, `FeaturePanel.java`, `CrudPanel.java`, `FormDialog.java`, `Labels.java`, `BarChart.java`, `ImageStore.java`.
- **Khách hàng & Mua sắm**: `HomePanel.java`, `ShopPanel.java`, `ProductCardFactory.java`, `ProductDetailDialog.java`, `CompareDialog.java`, `CartPanel.java`, `OrderSuccessDialog.java`, `MyOrdersPanel.java`, `StoreBranchesPanel.java`, `ProfilePanel.java`.
- **Nhân viên & Quản trị**: `DashboardPanel.java`, `PosPanel.java`, `OrderPanel.java`, `ProductPanel.java`, `ProductDialog.java`, `UsedUnitsPanel.java`, `CategoryPanel.java`, `BrandPanel.java`, `CustomerPanel.java`, `BranchPanel.java`.
- **Truy cập dữ liệu (JDBC) & Mô hình**: `DatabaseConfig.java`, `DatabaseClient.java`, `UserSession.java`, `Product.java`, `ProductType.java`, `ProductVariant.java`, `UsedUnit.java`, `CartItem.java`, `Category.java`, `Brand.java`, `Order.java`, `OrderItem.java`, `Customer.java`, `Branch.java`.
