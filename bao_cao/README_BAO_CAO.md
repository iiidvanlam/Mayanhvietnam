# Bộ Hồ Sơ Báo Cáo Đồ Án Chuẩn DNC (QĐ 309/QĐ-ĐHNCT) & Hệ Thống Sơ Đồ UML/ERD

## 1. Các tệp báo cáo đã xuất sẵn (tại `d:\MayAnh\bao_cao\`)
- **`Bao_Cao_Do_An_May_Anh_Viet_Nam_DNC.docx`** — Bản Microsoft Word hiện đại (chuẩn Quyết định 309/QĐ-ĐHNCT, tích hợp từ `C:\Users\ASUS\admin_tool_dnc-main\admin_tool_dnc-main\tool_formatter.py` và logo DNC chính thức).
- **`Bao_Cao_Do_An_May_Anh_Viet_Nam_DNC.doc`** — Bản Word 97–2003 (xuất trực tiếp qua Microsoft Word COM).
- **`Bao_Cao_Do_An_May_Anh_Viet_Nam_DNC.pdf`** — Bản PDF chuẩn in ấn đã cập nhật chính xác số trang Mục lục, Danh sách Bảng và Danh sách Hình.
- **`noi_dung_tho_admin_tool_dnc.txt`** — Nội dung văn bản thô dự phòng tương thích với giao diện `app_gui.py`.

### Nhóm sinh viên thực hiện (đã điền đầy đủ — sẵn sàng in nộp)
1. **Đinh Văn Lắm** — MSSV: `235292` — Lớp: `DH23TIN06` (Nhóm trưởng: Lập trình Java Swing & Kiến trúc hệ thống — 55%)
2. **Huỳnh Phú Quí** — MSSV: `235323` — Lớp: `DH23TIN06` (Thành viên: Cơ sở dữ liệu MySQL, Sơ đồ UML/ERD & Báo cáo DNC — 45%)

> Báo cáo đã bỏ dòng Giảng viên hướng dẫn trên trang bìa và bỏ trang Giảng viên đánh giá theo yêu cầu: đi từ **Trang bìa chính** → **Mục lục** → **Danh sách Bảng** → **Danh sách Hình** → **Danh mục từ viết tắt** (số La Mã `i–v`) → **Chương 1 đến Chương 5, Tài liệu tham khảo, Phụ lục** (trong đó toàn bộ **15 hình bề ngang rộng** gồm 7 sơ đồ `Hình 3.1, 3.2, 3.3, 3.5, 3.8, 3.9, 3.10` và 8 màn hình giao diện `Hình 4.1–4.4, 4.7–4.10` được xoay sang trang khổ ngang A4 riêng biệt, giữ nguyên 20/20 ảnh PNG gốc không nén trong file PDF để in sắc nét).

## 2. Bộ 10 sơ đồ thiết kế UML 2.5 & ERD (tại `d:\MayAnh\bao_cao\so_do\`)
Tất cả sơ đồ được vẽ theo phong cách kỹ thuật học thuật **StarUML 2.5 / MySQL Workbench EER** (nền trắng, nét mảnh chuẩn UML/Crow's Foot, xuất ở hệ số phóng `3.0x` đạt `446–845 DPI` khi in, kèm bản gốc vector `.svg` trong `so_do/svg/` và mã nguồn PlantUML `.puml` trong `so_do/nguon_puml/`):
1. `01_kien_truc_he_thong.png` — Sơ đồ Kiến trúc phân tầng & Triển khai (Java 17 Swing + JDBC + MySQL + Local Storage)
2. `02_usecase_tong_quat.png` — Sơ đồ Use Case tổng quát (4 vai trò có kế thừa Actor)
3. `03_usecase_mua_hang_va_ban_hang.png` — Sơ đồ Use Case chi tiết (`«include»` & `«extend»`)
4. `04_activity_dat_hang_qr.png` — Sơ đồ Hoạt động phân luồng (Swimlanes): Đặt hàng & Thanh toán cọc QR
5. `05_activity_ban_hang_pos_va_huy_don.png` — Sơ đồ Hoạt động phân luồng: Xác nhận cọc, Trigger chặn giao & Hủy đơn hoàn kho
6. `06_sequence_dang_nhap_phan_quyen.png` — Sơ đồ Tuần tự: Đăng nhập PBKDF2-SHA256 & Phân luồng 4 chế độ
7. `07_sequence_dat_hang_thanh_toan_coc.png` — Sơ đồ Tuần tự: Đặt hàng ACID Transaction & Stored Procedure xác nhận cọc
8. `08_sequence_pos_va_trigger_may_cu.png` — Sơ đồ Tuần tự: Bán tại quầy POS & Trigger đồng bộ kho máy cũ
9. `09_class_diagram.png` — Sơ đồ Lớp chi tiết (`com.mayanhvietnam.desktop`)
10. `10_erd_csdl_mysql.png` — Sơ đồ Thực thể kết hợp (ERD) & Lược đồ quan hệ 13 bảng MySQL (`mayanh_vietnam`)

## 3. Bộ 10 ảnh chụp giao diện thực tế (tại `d:\MayAnh\bao_cao\screenshots\`)
Chụp trực tiếp từ ứng dụng Java 17 Swing + FlatLaf 3.5.4 kết nối CSDL MySQL `mayanh_vietnam` (`127.0.0.1:3307`):
- `01_man_hinh_dang_nhap.png`, `02_trang_chu_khach_hang.png`, `03_cua_hang_san_pham.png`, `04_chi_tiet_san_pham.png`, `05_dashboard_quan_tri.png`, `06_ban_hang_pos.png`, `07_quan_ly_don_hang.png`, `08_quan_ly_may_cu.png`, `09_dat_hang_qr_coc.png`, `10_quen_mat_khau_otp.png`.
