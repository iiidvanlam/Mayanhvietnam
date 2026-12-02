# Hướng dẫn Cấu hình Cơ sở dữ liệu Supabase (Máy Ảnh Việt Nam)

Dự án đã được tự động khởi tạo và nạp đầy đủ Schema, RLS, RPC và Dữ liệu mẫu trên Supabase project **`MayAnhVietNam`** (`fbgppeqpsipqxuneoiie`).

Nếu bạn muốn khởi tạo lại trên một project Supabase khác, chỉ cần thực hiện 3 bước sau:

## Bước 1: Chạy 3 file SQL trong Supabase SQL Editor
Mở **SQL Editor** trên Dashboard Supabase và chạy lần lượt:
1. [`01_schema.sql`](./01_schema.sql) — Tạo schema sản phẩm, giỏ hàng, đơn hàng và sổ giao dịch VNPay, cùng các chỉ mục Foreign Key và Triggers.
2. [`02_rls_and_rpc.sql`](./02_rls_and_rpc.sql) — Bật Row Level Security (RLS), hàm `private.is_admin()`, RPC đặt hàng nguyên tử `place_order`, RPC thống kê `get_admin_dashboard_stats` và bucket Storage `product-images`.
3. [`03_seed_data.sql`](./03_seed_data.sql) — Nạp 5 chi nhánh, 15 danh mục, 14 hãng, 24 sản phẩm máy ảnh/ống kính/phụ kiện và 10 máy cũ theo chi nhánh.

## Bước 2: Cấp quyền Admin cho tài khoản của bạn
Sau khi mở ứng dụng Android và đăng ký một tài khoản bằng email của bạn (ví dụ `admin@mayanhvietnam.com`), chạy câu lệnh SQL sau trong **SQL Editor** để nâng tài khoản đó lên quyền `admin`:

```sql
update public.profiles
set role = 'admin'
where email = 'admin@mayanhvietnam.com';
```

Sau khi nâng quyền, vào tab **Tài khoản** trên app sẽ xuất hiện nút **"Bảng điều khiển Quản trị (Admin)"** để thêm/sửa/xóa sản phẩm, upload ảnh, quản lý máy cũ và duyệt đơn hàng.

## Bước 3: Cấu hình `local.properties`
Trong thư mục gốc `d:\MayAnh\local.properties`, đảm bảo có 2 dòng:

```properties
SUPABASE_URL=https://<project-ref>.supabase.co
SUPABASE_ANON_KEY=<publishable-or-anon-key>
```

## Cấu hình cọc bắt buộc và VNPay

Để cập nhật project hiện có, chạy [`07_mandatory_deposit_and_vnpay_server.sql`](./07_mandatory_deposit_and_vnpay_server.sql) trong SQL Editor. Mọi đơn phải được xác nhận đã nhận tiền cọc trước khi giao. Chỉ lựa chọn **Chuyển khoản** thanh toán cọc qua VNPay; với COD, trả góp và MoMo / Home PayLater, cửa hàng xác nhận cọc thủ công sau khi đối chiếu tiền thực nhận. Đơn vẫn bị từ chối chuyển sang `shipping` khi chưa xác nhận cọc.

Triển khai các Edge Functions trong `supabase/functions` bằng Supabase CLI. Các secret chỉ được lưu ở Supabase, không đặt trong `local.properties`, `BuildConfig` hay APK:

- `VNPAY_TMN_CODE`: mã merchant do VNPay cấp.
- `VNPAY_HASH_SECRET`: khóa ký bí mật do VNPay cấp.
- `VNPAY_PAY_URL`: URL thanh toán được VNPay cấp; sandbox dùng `https://sandbox.vnpayment.vn/paymentv2/vpcpay.html`.
- `SUPABASE_URL` và `SUPABASE_SERVICE_ROLE_KEY`: cấu hình server của Supabase.

Triển khai `vnpay-create`, `vnpay-status`, `vnpay-return` và `vnpay-ipn`. `vnpay-create` chỉ nhận đơn có phương thức `BANK_TRANSFER`; RPC `admin_confirm_manual_deposit` chỉ cho admin đã đăng nhập xác nhận cọc của các phương thức còn lại. Sau đó cấu hình IPN URL của merchant thành `https://<project-ref>.supabase.co/functions/v1/vnpay-ipn` trong cổng merchant VNPay. URL Return được tạo tự động từ `SUPABASE_URL`; sau khi xác nhận chữ ký, server chuyển khách về app qua `mayanhvietnam://payment/vnpay`.

Mỗi lần tạo link thanh toán được ghi vào `vnpay_payment_attempts`. Callback đến trễ vẫn ghép đúng đơn sau lần thử lại; giao dịch trùng hoặc đơn đã hủy được ghi để cửa hàng đối soát. Bảng này chỉ cấp quyền cho `service_role`. Tài khoản app chỉ được cập nhật cột trạng thái vận hành của đơn.

Chỉ đưa cấu hình production vào Supabase sau khi VNPay cấp merchant production. Cấu hình demo/sandbox trong source không được app sử dụng.
