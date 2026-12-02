-- ============================================================================
-- MÁY ẢNH VIỆT NAM - FULL CATALOG SCHEMA EXPANSION & BRANCHES (04_expand_full_catalog.sql)
-- ============================================================================

-- 1. Mở rộng cột cho categories và products
alter table public.categories add column if not exists image_url text not null default '';
alter table public.products add column if not exists source_url text not null default '';
alter table public.products add column if not exists video_review_url text not null default '';

-- 2. Mở rộng CHECK constraint của products.product_type cho toàn bộ 7 ngành hàng
alter table public.products drop constraint if exists products_product_type_check;
alter table public.products add constraint products_product_type_check
    check (product_type in (
        'camera',
        'lens',
        'video_camera',
        'action_camera',
        'flycam',
        'studio',
        'accessory'
    ));

-- 3. Chuẩn hóa 5 chi nhánh (số điện thoại minh họa)
insert into public.branches (id, name, city, address, phone, zalo_phone, opening_hours, maps_url, sort_order, is_active)
values
    (1, 'CN TP. Hồ Chí Minh', 'TP. Hồ Chí Minh', 'Số 9, Nam Quốc Cang, P. Bến Thành, TP.HCM', '0900000001', '0900000001', '09h00 - 19h00 (Mỗi ngày)', 'https://maps.google.com/?q=9+Nam+Quoc+Cang+Ben+Thanh+Ho+Chi+Minh', 1, true),
    (2, 'CN TP. Cần Thơ', 'Cần Thơ', 'Số 58 Nguyễn Hiền, KDC 91B, P. Tân An, TP. Cần Thơ', '0900000002', '0900000002', '09h00 - 19h00 (Mỗi ngày)', 'https://maps.google.com/?q=58+Nguyen+Hien+KDC+91B+Can+Tho', 2, true),
    (3, 'CN An Giang', 'An Giang', 'Số 1, đường số 1, khu Tây sông Hậu, P. Long Xuyên, An Giang', '0900000003', '0900000003', '08h00 - 12h00, 13h30 - 17h30', 'https://maps.google.com/?q=Long+Xuyen+An+Giang', 3, true),
    (4, 'CN Đồng Tháp - Tiền Giang', 'Đồng Tháp', 'Số 126, Hoàng Sa, KP 4, P. Thới Sơn, Đồng Tháp (TP. Mỹ Tho)', '0900000004', '0900000004', '09h00 - 12h00, 13h00 - 18h00', 'https://maps.google.com/?q=126+Hoang+Sa+My+Tho+Tien+Giang', 4, true),
    (5, 'CN Đà Lạt', 'Lâm Đồng', '14 Bis, Lữ Gia, P. Lâm Viên - Đà Lạt, Lâm Đồng', '0900000005', '0900000005', '09h00 - 12h00, 13h00 - 18h00', 'https://maps.google.com/?q=14+Bis+Lu+Gia+Da+Lat+Lam+Dong', 5, true)
on conflict (id) do update set
    name = excluded.name,
    city = excluded.city,
    address = excluded.address,
    phone = excluded.phone,
    zalo_phone = excluded.zalo_phone,
    opening_hours = excluded.opening_hours,
    maps_url = excluded.maps_url,
    sort_order = excluded.sort_order,
    is_active = excluded.is_active;
