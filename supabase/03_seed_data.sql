-- ============================================================================
-- MÁY ẢNH VIỆT NAM - DỮ LIỆU MẪU THỰC TẾ (03_seed_data.sql)
-- 5 Chi nhánh, Danh mục, 14 Hãng, 24 Sản phẩm thật & 10 Máy cũ theo chi nhánh
-- ============================================================================

-- 1. SEED 5 CHI NHÁNH MÁY ẢNH VIỆT NAM
insert into public.branches (id, name, city, address, phone, zalo_phone, opening_hours, maps_url, sort_order)
values
(1, 'CN TP. Hồ Chí Minh (Trụ sở Quận 1)', 'TP. Hồ Chí Minh', 'Số 9 Nam Quốc Cang, Phường Phạm Ngũ Lão, Quận 1, TP. Hồ Chí Minh', '0900000001', '0900000001', '08:00 - 20:00 (T2 - CN)', 'https://maps.google.com/?q=9+Nam+Quoc+Cang+Quan+1+TPHCM', 1),
(2, 'CN Cần Thơ', 'TP. Cần Thơ', 'Số 58 Nguyễn Hiền, KDC 91B, Phường An Khánh, Quận Ninh Kiều, TP. Cần Thơ', '0900000002', '0900000002', '08:00 - 20:00 (T2 - CN)', 'https://maps.google.com/?q=58+Nguyen+Hien+KDC+91B+Can+Tho', 2),
(3, 'CN An Giang (Long Xuyên)', 'An Giang', 'Số 12 Nguyễn Trãi, Phường Mỹ Long, TP. Long Xuyên, An Giang', '0900000003', '0900000003', '08:00 - 19:30 (T2 - CN)', 'https://maps.google.com/?q=12+Nguyen+Trai+Long+Xuyen+An+Giang', 3),
(4, 'CN Tiền Giang (Mỹ Tho)', 'Tiền Giang', 'Số 45 Ấp Bắc, Phường 5, TP. Mỹ Tho, Tiền Giang', '0900000004', '0900000004', '08:00 - 19:30 (T2 - CN)', 'https://maps.google.com/?q=45+Ap+Bac+My+Tho+Tien+Giang', 4),
(5, 'CN Đà Lạt (Lâm Đồng)', 'Lâm Đồng', 'Số 28 Phan Đình Phùng, Phường 1, TP. Đà Lạt, Lâm Đồng', '0900000005', '0900000005', '08:00 - 19:30 (T2 - CN)', 'https://maps.google.com/?q=28+Phan+Dinh+Phung+Da+Lat', 5)
on conflict (id) do update set
    name = excluded.name,
    address = excluded.address,
    phone = excluded.phone,
    zalo_phone = excluded.zalo_phone;

select setval(pg_get_serial_sequence('public.branches', 'id'), (select max(id) from public.branches));

-- 2. SEED DANH MỤC (3 Danh mục gốc + 12 Danh mục con)
insert into public.categories (id, parent_id, name, slug, icon_name, description, sort_order)
values
(1, null, 'Máy ảnh', 'may-anh', 'camera', 'Máy ảnh Mirrorless, DSLR, Compact, Medium Format chính hãng & nhập khẩu', 1),
(2, null, 'Ống kính', 'ong-kinh', 'lens', 'Ống kính Mirrorless, DSLR, Prime, Zoom từ Sony, Canon, Nikon, Sigma, Tamron', 2),
(3, null, 'Phụ kiện', 'phu-kien', 'accessory', 'Thẻ nhớ, Pin & Sạc, Chân máy Tripod, Balo túi máy ảnh, Kính lọc Filter', 3),
(11, 1, 'Máy ảnh Mirrorless', 'may-anh-mirrorless', 'camera', 'Máy ảnh không gương lật Full-Frame & APS-C', 11),
(12, 1, 'Máy ảnh DSLR', 'may-anh-dslr', 'camera', 'Máy ảnh ống kính rời gương lật truyền thống', 12),
(13, 1, 'Máy ảnh Compact', 'may-anh-compact', 'camera', 'Máy ảnh du lịch nhỏ gọn cao cấp', 13),
(14, 1, 'Máy ảnh Film & Instax', 'may-anh-film-instax', 'camera', 'Máy ảnh chụp lấy liền & hoài cổ', 14),
(21, 2, 'Ống kính Mirrorless', 'ong-kinh-mirrorless', 'lens', 'Ống kính ngàm Sony E, Canon RF, Nikon Z, Fujifilm X', 21),
(22, 2, 'Ống kính DSLR', 'ong-kinh-dslr', 'lens', 'Ống kính ngàm Canon EF, Nikon F', 22),
(23, 2, 'Ngàm chuyển (Mount)', 'ngam-chuyen-mount', 'lens', 'Ngàm chuyển đổi ống kính tự động lấy nét', 23),
(31, 3, 'Thẻ nhớ & Đầu đọc', 'the-nho-dau-doc', 'sdcard', 'Thẻ nhớ SD, CFexpress Type A/B tốc độ cao', 31),
(32, 3, 'Pin & Sạc máy ảnh', 'pin-sac-may-anh', 'battery', 'Pin zin chính hãng & pin sạc đôi', 32),
(33, 3, 'Chân máy (Tripod)', 'chan-may-tripod', 'tripod', 'Tripod carbon & hợp kim nhôm chuyên nghiệp', 33),
(34, 3, 'Balo & Túi máy ảnh', 'balo-tui-may-anh', 'bag', 'Balo, túi đeo chéo chống sốc chống nước', 34),
(35, 3, 'Kính lọc (Filter)', 'kinh-loc-filter', 'filter', 'Filter UV, CPL, ND bảo vệ ống kính', 35)
on conflict (id) do update set
    name = excluded.name,
    slug = excluded.slug;

select setval(pg_get_serial_sequence('public.categories', 'id'), (select max(id) from public.categories));

-- 3. SEED 14 HÃNG SẢN XUẤT (BRANDS)
insert into public.brands (id, name, slug, country, sort_order)
values
(1, 'Sony', 'sony', 'Nhật Bản', 1),
(2, 'Canon', 'canon', 'Nhật Bản', 2),
(3, 'Nikon', 'nikon', 'Nhật Bản', 3),
(4, 'Fujifilm', 'fujifilm', 'Nhật Bản', 4),
(5, 'Sigma', 'sigma', 'Nhật Bản', 5),
(6, 'Tamron', 'tamron', 'Nhật Bản', 6),
(7, 'Leica', 'leica', 'Đức', 7),
(8, 'Panasonic Lumix', 'panasonic', 'Nhật Bản', 8),
(9, 'Viltrox', 'viltrox', 'Trung Quốc', 9),
(10, 'Ricoh', 'ricoh', 'Nhật Bản', 10),
(11, 'SanDisk', 'sandisk', 'Mỹ', 11),
(12, 'Benro', 'benro', 'Trung Quốc', 12),
(13, 'Peak Design', 'peak-design', 'Mỹ', 13),
(14, 'Hoya', 'hoya', 'Nhật Bản', 14)
on conflict (id) do update set
    name = excluded.name,
    slug = excluded.slug;

select setval(pg_get_serial_sequence('public.brands', 'id'), (select max(id) from public.brands));

-- 4. SEED 24 SẢN PHẨM THỰC TẾ (12 Máy ảnh, 7 Ống kính, 5 Phụ kiện)
insert into public.products (
    id, sku, name, slug, category_id, brand_id, product_type, sub_type,
    official_price, original_price, import_price, cash_discount, stock_quantity, warranty_months,
    is_featured, is_flash_sale, promo_badge, promo_end_at,
    promo_gifts, highlight_specs, specs_json, in_the_box,
    description, thumbnail_url, gallery_urls
) values
(
    1, 'SN-A7M4-BODY', 'Máy ảnh Sony Alpha A7 Mark IV (Body Only) | Chính hãng', 'sony-alpha-a7-mark-iv-body',
    11, 1, 'camera', 'Mirrorless',
    47010000, 47500000, 43900000, 490000, 8, 24,
    true, true, 'QUÀ', now() + interval '7 days',
    '["Tặng thẻ nhớ Sony SDXC 64GB Tough UHS-II", "Tặng túi máy ảnh Sony Alpha cao cấp", "Tặng dán màn hình cường lực chống trầy", "Kích hoạt bảo hành chính hãng Sony Việt Nam 24 tháng + 6 tháng MySony"]'::jsonb,
    '["Cảm biến Full-Frame Exmor R CMOS 33.0MP chiếu sáng sau", "Bộ xử lý hình ảnh BIONZ XR mạnh gấp 8 lần thế hệ trước", "Lấy nét tự động Hybrid AF 759 điểm, Real-time Eye AF cho người/chim/động vật", "Quay video 4K 60p 10-bit 4:2:2, S-Cinetone & S-Log3", "Chống rung 5 trục trong thân máy lên đến 5.5 stops"]'::jsonb,
    '{"Ngàm ống kính": "Sony E-mount (Full-Frame)", "Độ phân giải": "33.0 Megapixels (7008 x 4672)", "Bộ xử lý": "BIONZ XR", "Dải ISO": "100 - 51.200 (Mở rộng 50 - 204.800)", "Tốc độ màn trập": "1/8000 đến 30 giây", "Chụp liên tiếp": "10 fps (Hi+)", "Quay phim": "4K 60p 10-bit 4:2:2, Full HD 120p", "Kính ngắm EVF": "OLED Quad-VGA 3.68 triệu điểm, 120fps", "Màn hình": "LCD cảm ứng xoay lật 3.0 inch (1.03 triệu điểm)", "Khe thẻ nhớ": "Khe 1: CFexpress Type A / SD, Khe 2: SD UHS-II", "Pin": "NP-FZ100 (~580 tấm)", "Trọng lượng": "658g (kèm pin & thẻ nhớ)"}'::jsonb,
    '["Thân máy Sony Alpha A7 Mark IV", "Pin sạc dự phòng NP-FZ100", "Bộ đổi nguồn AC & cáp USB-A to USB-C", "Dây đeo vai Sony Alpha", "Nắp đậy thân máy ALC-B1EM", "Sách hướng dẫn & Phiếu bảo hành chính hãng"]'::jsonb,
    'Sony Alpha A7 Mark IV là chuẩn mực máy ảnh Hybrid Full-Frame toàn diện nhất cho cả nhiếp ảnh gia chuyên nghiệp lẫn nhà sáng tạo nội dung video 4K.',
    'https://images.unsplash.com/photo-1516035069371-29a1b244cc32?auto=format&fit=crop&w=900&q=85',
    '["https://images.unsplash.com/photo-1516035069371-29a1b244cc32?auto=format&fit=crop&w=900&q=85", "https://images.unsplash.com/photo-1510127034890-ba27508e9f1c?auto=format&fit=crop&w=900&q=85", "https://images.unsplash.com/photo-1502920917128-1aa500764cbd?auto=format&fit=crop&w=900&q=85"]'::jsonb
),
(
    2, 'SN-A7C2-BODY', 'Máy ảnh Sony Alpha A7C Mark II (Body Only) | Chính hãng', 'sony-alpha-a7c-mark-ii-body',
    11, 1, 'camera', 'Mirrorless',
    44990000, 46990000, 41900000, 1000000, 6, 24,
    true, true, 'HOT', now() + interval '5 days',
    '["Giảm tiền mặt trực tiếp 1.000.000đ", "Tặng thẻ nhớ SanDisk Extreme Pro 64GB 200MB/s", "Tặng túi đeo chéo chống sốc", "Hỗ trợ trả góp 0% qua thẻ tín dụng"]'::jsonb,
    '["Cảm biến Full-Frame 33MP trong thân máy siêu nhỏ gọn 514g", "Chip AI chuyên biệt nhận diện chủ thể thông minh", "Chống rung 5 trục 7.0 stops mạnh mẽ", "Quay 4K 60p 10-bit 4:2:2 & hỗ trợ nạp LUT trực tiếp"]'::jsonb,
    '{"Ngàm ống kính": "Sony E-mount (Full-Frame)", "Độ phân giải": "33.0 Megapixels", "Chip xử lý": "BIONZ XR + AI Processing Unit", "Chống rung IBIS": "5 trục lên tới 7.0 stops", "Lấy nét": "759 điểm lấy nét pha phủ 94% khung hình", "Quay phim": "4K 60p 10-bit 4:2:2, S-Cinetone", "Pin": "NP-FZ100", "Trọng lượng": "514g"}'::jsonb,
    '["Thân máy Sony Alpha A7C II", "Pin NP-FZ100", "Dây đeo vai", "Nắp body", "Hộp & sách HDSD"]'::jsonb,
    'Sony A7C Mark II kết hợp sức mạnh của cảm biến Full-Frame 33MP và chip AI thế hệ mới trong thiết kế rangefinder gọn nhẹ lý tưởng cho du lịch và đường phố.',
    'https://images.unsplash.com/photo-1510127034890-ba27508e9f1c?auto=format&fit=crop&w=900&q=85',
    '["https://images.unsplash.com/photo-1510127034890-ba27508e9f1c?auto=format&fit=crop&w=900&q=85", "https://images.unsplash.com/photo-1516035069371-29a1b244cc32?auto=format&fit=crop&w=900&q=85"]'::jsonb
),
(
    3, 'SN-ZVE10M2-KIT', 'Máy ảnh Sony ZV-E10 Mark II Kit 16-50mm OSS II | Chính hãng', 'sony-zv-e10-mark-ii-kit',
    11, 1, 'camera', 'Mirrorless',
    26990000, 28490000, 25200000, 500000, 12, 24,
    true, true, 'QUÀ', now() + interval '10 days',
    '["Tặng thẻ nhớ SD 64GB tốc độ cao", "Tặng bông lọc gió Deadcat chính hãng", "Tặng túi đựng máy ảnh thời trang"]'::jsonb,
    '["Cảm biến APS-C Exmor R 26MP thế hệ mới cùng BIONZ XR", "Nâng cấp pin lớn NP-FZ100 quay liên tục vượt trội", "Quay 4K 60p 10-bit 4:2:2, Cinematic Vlog Setting", "Màn hình xoay lật cảm ứng giao diện dọc thông minh cho TikTok/Reels"]'::jsonb,
    '{"Ngàm ống kính": "Sony E (APS-C)", "Độ phân giải": "26.0 Megapixels", "Quay video": "4K 60p 10-bit 4:2:2 (Oversampled từ 5.6K)", "Micro tích hợp": "3-Capsule định hướng thông minh", "Pin": "NP-FZ100 (~610 tấm)", "Trọng lượng": "377g"}'::jsonb,
    '["Thân máy Sony ZV-E10 II", "Ống kính E PZ 16-50mm f/3.5-5.6 OSS II", "Pin NP-FZ100", "Bông lọc gió", "Dây đeo vai"]'::jsonb,
    'Dòng máy ảnh vlog và sáng tạo nội dung bán chạy hàng đầu của Sony với cảm biến 26MP cùng viên pin lớn NP-FZ100.',
    'https://images.unsplash.com/photo-1502920917128-1aa500764cbd?auto=format&fit=crop&w=900&q=85',
    '["https://images.unsplash.com/photo-1502920917128-1aa500764cbd?auto=format&fit=crop&w=900&q=85"]'::jsonb
),
(
    4, 'CN-R6M2-BODY', 'Máy ảnh Canon EOS R6 Mark II (Body Only) | Chính hãng LBM', 'canon-eos-r6-mark-ii-body',
    11, 2, 'camera', 'Mirrorless',
    46900000, 49500000, 42800000, 1000000, 7, 24,
    true, true, 'HOT', now() + interval '6 days',
    '["Giảm thêm tiền mặt 1.000.000đ", "Tặng thẻ nhớ SanDisk Extreme Pro 128GB", "Tặng túi máy ảnh Canon EOS", "Bảo hành chính hãng Lê Bảo Minh 24 tháng"]'::jsonb,
    '["Cảm biến Full-Frame CMOS 24.2MP hoàn toàn mới", "Chụp liên tiếp siêu tốc 40 fps (màn trập điện tử) & RAW Burst预chụp", "Dual Pixel CMOS AF II học sâu nhận diện người, động vật, xe cộ, máy bay", "Quay 4K 60p toàn khung hình (Oversampled từ 6K) không giới hạn 30 phút", "Chống rung IBIS kết hợp quang học lên đến 8.0 stops"]'::jsonb,
    '{"Ngàm ống kính": "Canon RF", "Độ phân giải": "24.2 Megapixels Full-Frame", "Chụp liên tiếp": "40 fps (Điện tử) / 12 fps (Cơ)", "Lấy nét": "Dual Pixel CMOS AF II (1.053 vùng)", "Quay phim": "4K 60p 10-bit Canon Log 3, 6K ProRes RAW qua HDMI", "Chống rung": "IBIS 5 trục tới 8 stops", "Khe thẻ": "2 khe SD UHS-II", "Pin": "LP-E6NH", "Trọng lượng": "670g"}'::jsonb,
    '["Thân máy Canon EOS R6 Mark II", "Pin LP-E6NH", "Sạc LC-E6E", "Dây đeo ER-EOS R6 Mark II", "Nắp body R-F-5", "Thẻ bảo hành Lê Bảo Minh"]'::jsonb,
    'Canon EOS R6 Mark II là chiến binh Full-Frame tốc độ cao 40fps với khả năng lấy nét Dual Pixel II chuẩn xác cho chụp sự kiện, cưới, thể thao và quay phim chuyên nghiệp.',
    'https://images.unsplash.com/photo-1519638831568-d9897f54ed69?auto=format&fit=crop&w=900&q=85',
    '["https://images.unsplash.com/photo-1519638831568-d9897f54ed69?auto=format&fit=crop&w=900&q=85", "https://images.unsplash.com/photo-1516035069371-29a1b244cc32?auto=format&fit=crop&w=900&q=85"]'::jsonb
),
(
    5, 'CN-R8-BODY', 'Máy ảnh Canon EOS R8 (Body Only) | Chính hãng LBM', 'canon-eos-r8-body',
    11, 2, 'camera', 'Mirrorless',
    31500000, 33900000, 28900000, 500000, 9, 24,
    true, false, 'QUÀ', null,
    '["Tặng thẻ nhớ SD 64GB UHS-I", "Tặng túi máy ảnh Canon", "Dán cường lực màn hình miễn phí"]'::jsonb,
    '["Thừa hưởng cảm biến Full-Frame 24.2MP và bộ xử lý DIGIC X từ EOS R6 Mark II", "Trọng lượng siêu nhẹ chỉ 461g - Full-Frame nhẹ nhất của Canon", "Chụp liên tiếp 40 fps & quay 4K 60p uncropped"]'::jsonb,
    '{"Ngàm ống kính": "Canon RF", "Độ phân giải": "24.2MP Full-Frame", "Chụp liên tiếp": "40 fps", "Quay phim": "4K 60p C-Log3", "Pin": "LP-E17", "Trọng lượng": "461g"}'::jsonb,
    '["Thân máy Canon EOS R8", "Pin LP-E17", "Sạc LC-E17", "Dây đeo", "Nắp body"]'::jsonb,
    'Canon EOS R8 mang trọn sức mạnh hình ảnh và lấy nét của đàn anh R6 Mark II vào thân máy Full-Frame siêu nhẹ chỉ 461g.',
    'https://images.unsplash.com/photo-1500634245200-e5245c7574ef?auto=format&fit=crop&w=900&q=85',
    '["https://images.unsplash.com/photo-1500634245200-e5245c7574ef?auto=format&fit=crop&w=900&q=85"]'::jsonb
),
(
    6, 'CN-R50-KIT', 'Máy ảnh Canon EOS R50 Kit RF-S 18-45mm IS STM | Chính hãng', 'canon-eos-r50-kit-18-45mm',
    11, 2, 'camera', 'Mirrorless',
    18200000, 19500000, 16800000, 300000, 15, 24,
    false, true, 'QUÀ', now() + interval '4 days',
    '["Tặng thẻ nhớ 64GB", "Tặng túi Canon", "Tặng bộ vệ sinh máy ảnh 5 món"]'::jsonb,
    '["Cảm biến APS-C 24.2MP & DIGIC X", "Lấy nét Dual Pixel CMOS AF II thông minh", "Quay 4K 30p (Oversampled từ 6K) kèm chế độ Close-up Demo cho Reviewer"]'::jsonb,
    '{"Ngàm ống kính": "Canon RF-S / RF", "Độ phân giải": "24.2MP APS-C", "Chụp liên tiếp": "15 fps", "Quay phim": "4K 30p không crop", "Trọng lượng": "375g"}'::jsonb,
    '["Body Canon EOS R50", "Lens RF-S 18-45mm IS STM", "Pin LP-E17", "Sạc LC-E17", "Dây đeo"]'::jsonb,
    'Chiếc máy ảnh khởi đầu hoàn hảo cho người mới chơi nhiếp ảnh và vlogger với kích thước nhỏ gọn và màu sắc Canon nịnh mắt.',
    'https://images.unsplash.com/photo-1519638831568-d9897f54ed69?auto=format&fit=crop&w=900&q=85',
    '["https://images.unsplash.com/photo-1519638831568-d9897f54ed69?auto=format&fit=crop&w=900&q=85"]'::jsonb
),
(
    7, 'NK-ZF-BODY', 'Máy ảnh Nikon Zf (Body Only) | Chính hãng VIC', 'nikon-zf-body',
    11, 3, 'camera', 'Mirrorless',
    48900000, 50900000, 45500000, 900000, 5, 12,
    true, true, 'HOT', now() + interval '8 days',
    '["Giảm tiền mặt 900.000đ", "Tặng SmallRig Grip L-Shape chuyên dụng cho Nikon Zf", "Tặng thẻ nhớ SD 64GB UHS-II"]'::jsonb,
    '["Thiết kế Retro biểu tượng lấy cảm hứng từ Nikon FM2 với vòng xoay đồng thau", "Cảm biến Full-Frame 24.5MP BSI CMOS kết hợp vi xử lý EXPEED 7 từ Nikon Z9", "Chống rung IBIS 8.0 stops tốt nhất phân khúc & Focus-Point VR", "Công tắc chuyển nhanh chế độ Đen Trắng (B&W) chuyên biệt"]'::jsonb,
    '{"Ngàm ống kính": "Nikon Z", "Độ phân giải": "24.5MP Full-Frame", "Bộ xử lý": "EXPEED 7", "Chống rung": "5 trục 8.0 stops", "Quay phim": "4K 60p 10-bit N-Log", "Khe thẻ": "1 SD UHS-II + 1 MicroSD", "Pin": "EN-EL15c", "Trọng lượng": "710g"}'::jsonb,
    '["Thân máy Nikon Zf", "Pin EN-EL15c", "Cáp USB-C", "Dây đeo AN-DC27", "Nắp body BF-N1"]'::jsonb,
    'Nikon Zf là sự giao thoa quyến rũ giữa vẻ đẹp cơ khí cổ điển của dòng máy film FM2 và công nghệ lấy nét EXPEED 7 đỉnh cao từ flagship Z9.',
    'https://images.unsplash.com/photo-1495707902641-75cac588d2e9?auto=format&fit=crop&w=900&q=85',
    '["https://images.unsplash.com/photo-1495707902641-75cac588d2e9?auto=format&fit=crop&w=900&q=85"]'::jsonb
),
(
    8, 'NK-Z6M3-BODY', 'Máy ảnh Nikon Z6 Mark III (Body Only) | Chính hãng', 'nikon-z6-mark-iii-body',
    11, 3, 'camera', 'Mirrorless',
    59900000, 62500000, 56900000, 1000000, 4, 12,
    true, false, 'QUÀ', null,
    '["Tặng thẻ nhớ CFexpress Type B 128GB", "Tặng túi máy ảnh Nikon chuyên nghiệp"]'::jsonb,
    '["Cảm biến Partially Stacked CMOS 24.5MP đầu tiên trên thế giới", "Quay 6K 60p N-RAW & 4K 120p nội bộ", "Kính ngắm EVF 5.76 triệu điểm sáng nhất lịch sử Nikon (4000 nits)"]'::jsonb,
    '{"Ngàm ống kính": "Nikon Z", "Độ phân giải": "24.5MP Partially Stacked Full-Frame", "Chụp liên tiếp": "20 fps RAW / 120 fps JPEG", "Quay phim": "6K 60p N-RAW 12-bit", "Kính ngắm": "5.76M-dot 4000 nits", "Pin": "EN-EL15c"}'::jsonb,
    '["Thân máy Nikon Z6 III", "Pin EN-EL15c", "Dây đeo", "Cáp USB-C", "Nắp body"]'::jsonb,
    'Nikon Z6 III định nghĩa lại phân khúc Full-Frame tầm trung với cảm biến Partially Stacked tốc độ đọc siêu nhanh và quay 6K RAW nội bộ.',
    'https://images.unsplash.com/photo-1495707902641-75cac588d2e9?auto=format&fit=crop&w=900&q=85',
    '["https://images.unsplash.com/photo-1495707902641-75cac588d2e9?auto=format&fit=crop&w=900&q=85"]'::jsonb
),
(
    9, 'FJ-XT5-BODY', 'Máy ảnh Fujifilm X-T5 (Body Only) | Chính hãng Fujifilm VN', 'fujifilm-x-t5-body',
    11, 4, 'camera', 'Mirrorless',
    42990000, 44990000, 40500000, 500000, 6, 24,
    true, true, 'HOT', now() + interval '5 days',
    '["Giảm tiền mặt 500.000đ", "Tặng thẻ nhớ SD 64GB UHS-II", "Tặng Halfcase da cao cấp cho Fujifilm X-T5"]'::jsonb,
    '["Cảm biến APS-C X-Trans CMOS 5 HR 40.2MP độ phân giải siêu cao", "20 giả lập màu Film Simulation trứ danh (có Nostalgic Neg & Classic Neg)", "Chống rung 5 trục IBIS lên đến 7.0 stops, chụp Pixel Shift 160MP", "Màn hình nghiêng 3 chiều thuần chất nhiếp ảnh"]'::jsonb,
    '{"Ngàm ống kính": "Fujifilm X", "Độ phân giải": "40.2 Megapixels X-Trans CMOS 5 HR", "Bộ xử lý": "X-Processor 5", "Chống rung": "IBIS 7.0 stops", "Quay phim": "6.2K 30p 10-bit 4:2:2, 4K HQ", "Giả lập màu": "20 Film Simulations", "Pin": "NP-W235 (~680 tấm)", "Trọng lượng": "557g"}'::jsonb,
    '["Thân máy Fujifilm X-T5 (Đen / Bạc)", "Pin NP-W235", "Adapter AC-5VJ & cáp USB", "Dây đeo vai", "Adapter tai nghe USB-C"]'::jsonb,
    'Fujifilm X-T5 quay trở lại tinh thần nhiếp ảnh thuần túy với cảm biến 40.2MP sắc nét, hệ thống vòng xoay cơ học và 20 màu film huyền thoại.',
    'https://images.unsplash.com/photo-1516724562728-afc824a36e84?auto=format&fit=crop&w=900&q=85',
    '["https://images.unsplash.com/photo-1516724562728-afc824a36e84?auto=format&fit=crop&w=900&q=85"]'::jsonb
),
(
    10, 'FJ-XS20-BODY', 'Máy ảnh Fujifilm X-S20 (Body Only) | Chính hãng', 'fujifilm-x-s20-body',
    11, 4, 'camera', 'Mirrorless',
    31990000, 33490000, 29900000, 500000, 10, 24,
    false, false, 'QUÀ', null,
    '["Tặng thẻ nhớ 64GB", "Tặng túi máy ảnh Fujifilm", "Tặng dán cường lực"]'::jsonb,
    '["Cảm biến 26.1MP X-Trans CMOS 4 + X-Processor 5 tiết kiệm điện", "Nâng cấp pin lớn NP-W235 chụp 800 tấm/lần sạc", "Quay 6.2K 30p Open Gate 3:2 & chế độ Vlog chuyên dụng"]'::jsonb,
    '{"Ngàm ống kính": "Fujifilm X", "Độ phân giải": "26.1MP", "Chống rung": "IBIS 7.0 stops", "Quay video": "6.2K 30p 10-bit", "Pin": "NP-W235 (~800 tấm)", "Trọng lượng": "491g"}'::jsonb,
    '["Thân máy Fujifilm X-S20", "Pin NP-W235", "Dây đeo", "Cáp USB-C"]'::jsonb,
    'Fujifilm X-S20 sở hữu báng cầm sâu êm ái, thời lượng pin 800 tấm vượt trội và khả năng quay 6.2K Open Gate đa dụng.',
    'https://images.unsplash.com/photo-1516724562728-afc824a36e84?auto=format&fit=crop&w=900&q=85',
    '["https://images.unsplash.com/photo-1516724562728-afc824a36e84?auto=format&fit=crop&w=900&q=85"]'::jsonb
),
(
    11, 'FJ-X100VI-SLV', 'Máy ảnh Fujifilm X100VI | Chính hãng Fujifilm VN', 'fujifilm-x100vi',
    13, 4, 'camera', 'Compact',
    45990000, 46990000, 44500000, 0, 3, 24,
    true, false, 'HOT', null,
    '["Tặng Filter bảo vệ kèm Adapter Ring AR-X100", "Tặng thẻ nhớ SanDisk Extreme Pro 64GB", "Tặng dây đeo cổ tay Peak Design Cuff"]'::jsonb,
    '["Cảm biến 40.2MP X-Trans CMOS 5 HR + ống kính cố định 23mm f/2 II", "Lần đầu tiên trang bị chống rung IBIS 6.0 stops trên dòng X100", "Kính ngắm lai Hybrid OVF/EVF độc quyền & giả lập màu REALA ACE mới", "Tích hợp sẵn ND Filter 4 stops bên trong ống kính"]'::jsonb,
    '{"Ống kính": "Fujinon 23mm f/2 II (tương đương 35mm Full-Frame)", "Độ phân giải": "40.2 Megapixels", "Chống rung": "IBIS 5 trục 6.0 stops", "Kính ngắm": "Hybrid OVF / OLED EVF 3.69M-dot", "ND Filter tích hợp": "4 stops", "Trọng lượng": "521g"}'::jsonb,
    '["Máy ảnh Fujifilm X100VI", "Pin NP-W126S", "Nắp ống kính kim loại", "Dây đeo vai", "Cáp USB-C"]'::jsonb,
    'Siêu phẩm Compact cao cấp được săn đón nhất thế giới với cảm biến 40.2MP, chống rung IBIS 6 stops và màu film REALA ACE.',
    'https://images.unsplash.com/photo-1526170375885-4d8ecf77b99f?auto=format&fit=crop&w=900&q=85',
    '["https://images.unsplash.com/photo-1526170375885-4d8ecf77b99f?auto=format&fit=crop&w=900&q=85"]'::jsonb
),
(
    12, 'LC-Q3-BLK', 'Máy ảnh Leica Q3 Full-Frame Compact | Chính hãng', 'leica-q3-compact',
    13, 7, 'camera', 'Compact',
    168000000, 172000000, 159000000, 2000000, 2, 24,
    true, false, 'QUÀ', null,
    '["Giảm tiền mặt 2.000.000đ", "Tặng thẻ nhớ SanDisk Extreme Pro 128GB UHS-II", "Tặng bao da Leica Halfcase chính hãng"]'::jsonb,
    '["Cảm biến Full-Frame BSI CMOS 60MP với công nghệ Triple Resolution (60MP/36MP/18MP)", "Ống kính tuyệt tác Leica Summilux 28mm f/1.7 ASPH có chế độ Macro", "Kính ngắm OLED 5.76 triệu điểm & màn hình lật đầu tiên trên dòng Leica Q", "Chuẩn kháng thời tiết IP52, sản xuất thủ công tại Đức (Made in Germany)"]'::jsonb,
    '{"Ống kính": "Leica Summilux 28mm f/1.7 ASPH (Macro 17cm)", "Cảm biến": "Full-Frame 60.3MP Triple Resolution", "Quay phim": "8K 30p, C4K 60p, ProRes 422 HQ", "Chuẩn kháng nước/bụi": "IP52", "Trọng lượng": "743g"}'::jsonb,
    '["Máy ảnh Leica Q3", "Pin BP-SCL6", "Sạc BC-SCL4", "Loa che nắng kim loại", "Nắp ống kính kim loại", "Dây đeo da Leica"]'::jsonb,
    'Đỉnh cao máy ảnh Full-Frame Compact từ nước Đức kết hợp cảm biến 60MP và ống kính Summilux 28mm f/1.7 huyền thoại.',
    'https://images.unsplash.com/photo-1526170375885-4d8ecf77b99f?auto=format&fit=crop&w=900&q=85',
    '["https://images.unsplash.com/photo-1526170375885-4d8ecf77b99f?auto=format&fit=crop&w=900&q=85"]'::jsonb
),
(
    13, 'SN-2470GM2', 'Ống kính Sony FE 24-70mm f/2.8 GM II | Chính hãng', 'sony-fe-24-70mm-f28-gm-ii',
    21, 1, 'lens', 'Zoom',
    45490000, 47990000, 42500000, 1000000, 6, 12,
    true, true, 'HOT', now() + interval '6 days',
    '["Giảm tiền mặt 1.000.000đ", "Tặng kính lọc Hoya HMC UV 82mm chính hãng", "Tặng bộ vệ sinh ống kính chuyên dụng"]'::jsonb,
    '["Ống kính zoom tiêu chuẩn f/2.8 nhẹ nhất thế giới chỉ 695g (nhẹ hơn 20% đời I)", "4 mô-tơ tuyến tính XD lấy nét nhanh nhạy và êm tuyệt đối khi quay 4K 120p", "Thấu kính XA, ED & lớp phủ Nano AR Coating II triệt tiêu flare/ghosting", "Vòng khẩu độ vật lý có công tắc De-click & Iris Lock"]'::jsonb,
    '{"Ngàm": "Sony FE (Full-Frame)", "Tiêu cự": "24 - 70mm", "Khẩu độ": "f/2.8 - f/22 (11 lá khẩu tròn)", "Cấu trúc quang học": "20 thấu kính / 15 nhóm (2 XA, 2 ED, 2 Super ED)", "Khoảng cách lấy nét gần nhất": "0.21m (tại 24mm)", "Đường kính Filter": "82mm", "Trọng lượng": "695g"}'::jsonb,
    '["Ống kính Sony FE 24-70mm f/2.8 GM II", "Hood ALC-SH168", "Cáp trước ALC-F82S", "Cáp sau ALC-R1EM", "Túi đựng ống kính có dây đeo"]'::jsonb,
    'Ống kính G Master thế hệ 2 tiêu chuẩn vàng cho mọi nhiếp ảnh gia Sony với độ nét kinh ngạc từ tâm ra rìa và trọng lượng chỉ 695g.',
    'https://images.unsplash.com/photo-1617005082133-548c4dd27f35?auto=format&fit=crop&w=900&q=85',
    '["https://images.unsplash.com/photo-1617005082133-548c4dd27f35?auto=format&fit=crop&w=900&q=85"]'::jsonb
),
(
    14, 'SN-35GM14', 'Ống kính Sony FE 35mm f/1.4 GM | Chính hãng', 'sony-fe-35mm-f14-gm',
    21, 1, 'lens', 'Prime',
    31490000, 33990000, 28900000, 500000, 7, 12,
    true, false, 'QUÀ', null,
    '["Tặng kính lọc UV 67mm", "Giảm thêm 500.000đ khi mua kèm thân máy Sony Alpha"]'::jsonb,
    '["Tiêu cự 35mm f/1.4 đa dụng cho chân dung môi trường, đường phố và cưới", "2 thấu kính XA tạo hiệu ứng Bokeh G Master tròn mịn màng", "2 mô-tơ XD Linear lấy nét cực nhanh trong thân vỏ chỉ 524g"]'::jsonb,
    '{"Ngàm": "Sony FE (Full-Frame)", "Tiêu cự": "35mm", "Khẩu độ tối đa": "f/1.4 (11 lá khẩu)", "Khoảng cách lấy nét": "0.25m", "Filter": "67mm", "Trọng lượng": "524g"}'::jsonb,
    '["Ống kính Sony FE 35mm f/1.4 GM", "Hood ALC-SH164", "Cáp trước & sau", "Túi vải chống sốc"]'::jsonb,
    'Chiếc ống kính fix 35mm f/1.4 G Master được yêu thích nhất hệ sinh thái Sony nhờ bokeh tuyệt đẹp và kích thước gọn nhẹ.',
    'https://images.unsplash.com/photo-1617005082133-548c4dd27f35?auto=format&fit=crop&w=900&q=85',
    '["https://images.unsplash.com/photo-1617005082133-548c4dd27f35?auto=format&fit=crop&w=900&q=85"]'::jsonb
),
(
    15, 'CN-RF2470F28', 'Ống kính Canon RF 24-70mm f/2.8L IS USM | Chính hãng LBM', 'canon-rf-24-70mm-f28l-is-usm',
    21, 2, 'lens', 'Zoom',
    52900000, 55500000, 48900000, 1000000, 5, 24,
    true, false, 'QUÀ', null,
    '["Tặng Filter Hoya UV 82mm", "Bảo hành chính hãng Lê Bảo Minh 24 tháng"]'::jsonb,
    '["Ống kính L-Series cao cấp tích hợp chống rung quang học IS 5 stops", "Mô-tơ Nano USM lấy nét siêu tốc & êm ái", "3 thấu kính GMo Aspherical và 3 thấu kính UD"]'::jsonb,
    '{"Ngàm": "Canon RF", "Tiêu cự": "24 - 70mm", "Khẩu độ": "f/2.8", "Chống rung": "Optical IS 5 stops", "Filter": "82mm", "Trọng lượng": "900g"}'::jsonb,
    '["Ống kính Canon RF 24-70mm f/2.8L IS USM", "Hood EW-88E", "Túi đựng LP1222", "Nắp trước & sau"]'::jsonb,
    'Ống kính đa dụng dòng L chỉ đỏ không thể thiếu cho hệ máy Canon EOS R với chống rung quang học 5 stops.',
    'https://images.unsplash.com/photo-1617005082133-548c4dd27f35?auto=format&fit=crop&w=900&q=85',
    '["https://images.unsplash.com/photo-1617005082133-548c4dd27f35?auto=format&fit=crop&w=900&q=85"]'::jsonb
),
(
    16, 'SG-2470M2-FE', 'Ống kính Sigma 24-70mm f/2.8 DG DN II Art (for Sony E) | Chính hãng Shriro', 'sigma-24-70mm-f28-dg-dn-ii-art-sony-e',
    21, 5, 'lens', 'Zoom',
    27900000, 29500000, 26500000, 500000, 11, 24,
    true, true, 'HOT', now() + interval '9 days',
    '["Giảm tiền mặt 500.000đ", "Tặng Filter Marumi Fit+Slim 82mm", "Bảo hành chính hãng 24 tháng"]'::jsonb,
    '["Thế hệ Art Mark II mới nhẹ hơn 10% (745g) và bổ sung vòng chỉnh khẩu độ", "Mô-tơ tuyến tính HLA (High-response Linear Actuator) nhanh gấp 3 lần đời đầu", "Độ nét tương đương dòng GM với mức giá tiết kiệm gần một nửa"]'::jsonb,
    '{"Ngàm": "Sony E (Full-Frame)", "Tiêu cự": "24 - 70mm", "Khẩu độ": "f/2.8 (11 lá khẩu)", "Mô-tơ AF": "HLA Linear Motor", "Filter": "82mm", "Trọng lượng": "745g"}'::jsonb,
    '["Ống kính Sigma 24-70mm f/2.8 DG DN II Art", "Hood LH878-05", "Túi đựng chống sốc", "Cáp trước & sau"]'::jsonb,
    'Vua ống kính đa dụng for Sony Full-Frame thế hệ II với mô-tơ HLA siêu tốc và vòng khẩu độ chuyên nghiệp.',
    'https://images.unsplash.com/photo-1617005082133-548c4dd27f35?auto=format&fit=crop&w=900&q=85',
    '["https://images.unsplash.com/photo-1617005082133-548c4dd27f35?auto=format&fit=crop&w=900&q=85"]'::jsonb
),
(
    17, 'TM-2875G2-FE', 'Ống kính Tamron 28-75mm f/2.8 Di III VXD G2 (for Sony E / Nikon Z) | Chính hãng', 'tamron-28-75mm-f28-g2',
    21, 6, 'lens', 'Zoom',
    18900000, 20500000, 17400000, 400000, 14, 24,
    true, false, 'QUÀ', null,
    '["Tặng Filter UV 67mm", "Bảo hành chính hãng Hoằng Quân 24 tháng"]'::jsonb,
    '["Siêu gọn nhẹ chỉ 540g cho một ống zoom khẩu lớn f/2.8 toàn dải", "Mô-tơ VXD (Voice-coil eXtreme-torque Drive) lấy nét nhanh gấp đôi đời G1", "Cổng USB-C tích hợp tùy chỉnh qua Tamron Lens Utility"]'::jsonb,
    '{"Ngàm": "Sony E / Nikon Z", "Tiêu cự": "28 - 75mm", "Khẩu độ": "f/2.8", "Khoảng cách lấy nét": "0.18m (tại 28mm)", "Filter": "67mm", "Trọng lượng": "540g"}'::jsonb,
    '["Ống kính Tamron 28-75mm f/2.8 G2", "Hood HA063", "Nắp trước & sau"]'::jsonb,
    'Ống kính zoom f/2.8 quốc dân gọn nhẹ, sắc nét và giá hợp lý nhất cho người dùng Sony Alpha và Nikon Z.',
    'https://images.unsplash.com/photo-1617005082133-548c4dd27f35?auto=format&fit=crop&w=900&q=85',
    '["https://images.unsplash.com/photo-1617005082133-548c4dd27f35?auto=format&fit=crop&w=900&q=85"]'::jsonb
),
(
    18, 'FJ-XF35F14', 'Ống kính Fujifilm XF 35mm f/1.4 R | Chính hãng Fujifilm VN', 'fujifilm-xf-35mm-f14-r',
    21, 4, 'lens', 'Prime',
    12900000, 13990000, 11800000, 300000, 8, 18,
    false, false, '', null,
    '["Tặng Filter UV 52mm"]'::jsonb,
    '["Ống kính huyền thoại (Magic Lens) của hệ Fujifilm X với chất ảnh giàu cảm xúc", "Khẩu độ lớn f/1.4 xóa phông mượt và chụp thiếu sáng xuất sắc", "Hood kim loại vuông cổ điển đi kèm"]'::jsonb,
    '{"Ngàm": "Fujifilm X", "Tiêu cự": "35mm (quy đổi 53mm)", "Khẩu độ": "f/1.4 - f/16", "Filter": "52mm", "Trọng lượng": "187g"}'::jsonb,
    '["Ống kính Fujinon XF 35mm f/1.4 R", "Hood kim loại vuông", "Nắp cao su hood", "Nắp trước & sau"]'::jsonb,
    'Ống kính "Huyền thoại" XF 35mm f/1.4 R mang chất chuyển vùng bokeh đặc trưng làm say lòng cộng đồng Fujifilm.',
    'https://images.unsplash.com/photo-1617005082133-548c4dd27f35?auto=format&fit=crop&w=900&q=85',
    '["https://images.unsplash.com/photo-1617005082133-548c4dd27f35?auto=format&fit=crop&w=900&q=85"]'::jsonb
),
(
    19, 'VT-85F18-FE', 'Ống kính Viltrox AF 85mm f/1.8 Mark II (Sony E / Fujifilm X / Nikon Z) | Chính hãng', 'viltrox-af-85mm-f18-mark-ii',
    21, 9, 'lens', 'Prime',
    7690000, 8500000, 7200000, 200000, 16, 12,
    false, true, 'HOT', now() + interval '5 days',
    '["Giảm tiền mặt 200.000đ", "Tặng khăn lau lens Microfiber"]'::jsonb,
    '["Ống kính chân dung xóa phông 85mm f/1.8 có hiệu năng/giá tốt nhất phân khúc", "Mô-tơ STM lấy nét tự động êm và hỗ trợ nhận diện mắt Eye-AF", "Thân vỏ kim loại chắc chắn, trọng lượng tối ưu 484g"]'::jsonb,
    '{"Ngàm": "Sony E / Fujifilm X / Nikon Z", "Tiêu cự": "85mm", "Khẩu độ": "f/1.8 - f/16", "Filter": "72mm", "Trọng lượng": "484g"}'::jsonb,
    '["Ống kính Viltrox 85mm f/1.8 II", "Hood che nắng", "Túi nhung", "Cáp trước & sau"]'::jsonb,
    'Lựa chọn số 1 cho người mê chụp chân dung ngoại cảnh xóa phông với mức ngân sách dưới 8 triệu đồng.',
    'https://images.unsplash.com/photo-1617005082133-548c4dd27f35?auto=format&fit=crop&w=900&q=85',
    '["https://images.unsplash.com/photo-1617005082133-548c4dd27f35?auto=format&fit=crop&w=900&q=85"]'::jsonb
),
(
    20, 'SD-128G-200MB', 'Thẻ nhớ SanDisk Extreme PRO SDXC 128GB 200MB/s V30 UHS-I | Chính hãng', 'sandisk-extreme-pro-sdxc-128gb-200mbs',
    31, 11, 'accessory', 'SDCard',
    690000, 850000, 0, 50000, 45, 60,
    true, false, 'HOT', null,
    '["Bảo hành 5 năm 1 đổi 1 chính hãng"]'::jsonb,
    '["Dung lượng 128GB chuẩn SDXC UHS-I U3 V30", "Tốc độ đọc lên tới 200MB/s, tốc độ ghi 90MB/s", "Chuyên dụng cho chụp RAW liên tiếp và quay video 4K UHD không rớt khung hình"]'::jsonb,
    '{"Dung lượng": "128GB", "Chuẩn tốc độ": "UHS-I / V30 / U3 / Class 10", "Tốc độ đọc": "200 MB/s", "Tốc độ ghi": "90 MB/s", "Bảo hành": "60 tháng"}'::jsonb,
    '["Thẻ nhớ SanDisk Extreme PRO 128GB nguyên vỉ"]'::jsonb,
    'Thẻ nhớ tiêu chuẩn vàng cho mọi dòng máy ảnh Mirrorless và DSLR quay 4K và chụp ảnh RAW.',
    'https://images.unsplash.com/photo-1544716278-ca5e3f4abd8c?auto=format&fit=crop&w=900&q=85',
    '["https://images.unsplash.com/photo-1544716278-ca5e3f4abd8c?auto=format&fit=crop&w=900&q=85"]'::jsonb
),
(
    21, 'SN-NPFZ100', 'Pin máy ảnh Sony NP-FZ100 Dung lượng cao 2280mAh | Chính hãng Sony VN', 'pin-sony-np-fz100-chinh-hang',
    32, 1, 'accessory', 'Battery',
    1690000, 1990000, 0, 100000, 30, 12,
    true, false, '', null,
    '["Giảm thêm 100.000đ khi mua kèm thân máy Sony"]'::jsonb,
    '["Dung lượng 2280mAh (16.4Wh) công nghệ InfoLITHIUM hiển thị chính xác % pin", "Tương thích Sony A7 III, A7 IV, A7C, A7C II, A7R V, A6700, FX3, FX30, ZV-E10 II"]'::jsonb,
    '{"Dung lượng": "2280 mAh / 7.2V", "Loại pin": "Lithium-ion InfoLITHIUM", "Tương thích": "A7M3, A7M4, A7C II, A6700, FX3, ZV-E10 II"}'::jsonb,
    '["Pin Sony NP-FZ100 chính hãng nguyên hộp"]'::jsonb,
    'Pin zin chính hãng Sony Việt Nam đảm bảo an toàn nguồn điện và thời lượng chụp lên đến 600-700 tấm.',
    'https://images.unsplash.com/photo-1585338107529-13afc5f02586?auto=format&fit=crop&w=900&q=85',
    '["https://images.unsplash.com/photo-1585338107529-13afc5f02586?auto=format&fit=crop&w=900&q=85"]'::jsonb
),
(
    22, 'BR-IFOTO-IF19', 'Chân máy ảnh Tripod Benro iFoto IF19+ Đầu bi IB0 | Chính hãng', 'chan-may-tripod-benro-ifoto-if19',
    33, 12, 'accessory', 'Tripod',
    2150000, 2450000, 0, 100000, 20, 12,
    true, false, 'QUÀ', null,
    '["Tặng túi đựng Tripod chống sốc có quai đeo", "Tặng kẹp điện thoại kim loại"]'::jsonb,
    '["Chất liệu hợp kim nhôm Magnesium siêu bền, chịu tải lên tới 8kg", "Chiều cao tối đa 147cm, gấp gọn chỉ 36cm dễ dàng bỏ balo du lịch", "Có thể tháo rời 1 chân làm Monopod linh hoạt"]'::jsonb,
    '{"Chất liệu": "Hợp kim nhôm", "Chịu tải tối đa": "8 kg", "Chiều cao tối đa": "147 cm", "Chiều dài gấp gọn": "36 cm", "Trọng lượng": "1.64 kg"}'::jsonb,
    '["Tripod Benro IF19+", "Đầu bi Ballhead IB0", "Plate tháo nhanh Arca-Swiss", "Túi đựng Benro"]'::jsonb,
    'Chân máy ảnh du lịch đa năng Benro IF19+ kết hợp đầu bi IB0 mượt mà, vừa làm Tripod vừa tháo làm Monopod.',
    'https://images.unsplash.com/photo-1527011046414-4781f1f94f8c?auto=format&fit=crop&w=900&q=85',
    '["https://images.unsplash.com/photo-1527011046414-4781f1f94f8c?auto=format&fit=crop&w=900&q=85"]'::jsonb
),
(
    23, 'PD-SLING-6L', 'Túi máy ảnh Peak Design Everyday Sling 6L v2 | Chính hãng', 'tui-peak-design-everyday-sling-6l-v2',
    34, 13, 'accessory', 'Bag',
    3190000, 3450000, 0, 0, 14, 12,
    true, false, 'HOT', null,
    '["Bảo hành chính hãng Peak Design"]'::jsonb,
    '["Đựng vừa 1 Body Mirrorless Full-Frame kèm 2 ống kính hoặc Drone DJI Mavic", "Vải Kodra 400D tái chế 100% chống thấm nước cùng khóa kéo UltraZip siêu bền", "2 vách ngăn FlexFold thông minh và ngăn đựng iPad 11 inch"]'::jsonb,
    '{"Dung tích": "6 Lít", "Chất liệu": "400D Nylon Canvas chống thấm DWR", "Kích thước ngoài": "35 x 23.5 x 12 cm", "Trọng lượng": "0.58 kg"}'::jsonb,
    '["Túi Peak Design Everyday Sling 6L v2", "2 vách ngăn FlexFold", "2 dây đai buộc Tripod bên dưới"]'::jsonb,
    'Chiếc túi đeo chéo máy ảnh được giới nhiếp ảnh đường phố yêu thích nhất từ Peak Design (Mỹ).',
    'https://images.unsplash.com/photo-1553062407-98eeb64c6a62?auto=format&fit=crop&w=900&q=85',
    '["https://images.unsplash.com/photo-1553062407-98eeb64c6a62?auto=format&fit=crop&w=900&q=85"]'::jsonb
),
(
    24, 'HY-HD-NANO-82', 'Kính lọc Filter Hoya HD Nano Mk II UV 82mm | Chính hãng', 'filter-hoya-hd-nano-mk-ii-uv-82mm',
    35, 14, 'accessory', 'Filter',
    1850000, 2100000, 0, 50000, 25, 12,
    false, false, '', null,
    '["Hỗ trợ lắp và vệ sinh thấu kính miễn phí tại cửa hàng"]'::jsonb,
    '["32 lớp phủ Ultra-Hard Nano Coating cứng hơn 200% chống trầy, chống bám nước & dầu", "Thấu kính cường lực HD chịu va đập gấp 4 lần kính lọc thông thường", "Vành khung mỏng Slim Frame không gây tối góc trên ống kính góc siêu rộng"]'::jsonb,
    '{"Đường kính": "82mm", "Lớp phủ": "32-Layer Ultra-Hard Nano", "Truyền sáng": "99.7%", "Xuất xứ": "Made in Japan"}'::jsonb,
    '["Filter Hoya HD Nano Mk II UV 82mm", "Hộp nhựa chống sốc"]'::jsonb,
    'Kính lọc bảo vệ cao cấp nhất của Hoya (Nhật Bản) dành cho các ống kính G Master, Canon L và Sigma Art 82mm.',
    'https://images.unsplash.com/photo-1617005082133-548c4dd27f35?auto=format&fit=crop&w=900&q=85',
    '["https://images.unsplash.com/photo-1617005082133-548c4dd27f35?auto=format&fit=crop&w=900&q=85"]'::jsonb
)
on conflict (id) do update set
    name = excluded.name,
    official_price = excluded.official_price,
    original_price = excluded.original_price,
    import_price = excluded.import_price,
    cash_discount = excluded.cash_discount,
    stock_quantity = excluded.stock_quantity,
    is_featured = excluded.is_featured,
    is_flash_sale = excluded.is_flash_sale,
    promo_badge = excluded.promo_badge,
    promo_gifts = excluded.promo_gifts,
    highlight_specs = excluded.highlight_specs,
    specs_json = excluded.specs_json,
    thumbnail_url = excluded.thumbnail_url;

select setval(pg_get_serial_sequence('public.products', 'id'), (select max(id) from public.products));

-- 5. SEED BIẾN THỂ MÀU SẮC / KIT CHO MỘT SỐ MÁY ẢNH
insert into public.product_variants (id, product_id, label, color_hex, price_override, stock_quantity, sort_order)
values
(1, 1, 'Body Only (Đen tiêu chuẩn)', '#151414', 47010000, 6, 1),
(2, 1, 'Combo Kit FE 28-70mm f/3.5-5.6 OSS', '#151414', 51500000, 3, 2),
(3, 2, 'Body Màu Bạc (Silver)', '#C0C0C0', 44990000, 3, 1),
(4, 2, 'Body Màu Đen (Black)', '#151414', 44990000, 3, 2),
(5, 9, 'Body Màu Bạc Cổ Điển (Silver)', '#C0C0C0', 42990000, 4, 1),
(6, 9, 'Body Màu Đen (Black)', '#151414', 42990000, 2, 2),
(7, 11, 'Phiên bản Bạc (Silver)', '#C0C0C0', 45990000, 2, 1),
(8, 11, 'Phiên bản Đen (Black)', '#151414', 45990000, 1, 2)
on conflict (id) do update set
    label = excluded.label,
    price_override = excluded.price_override;

select setval(pg_get_serial_sequence('public.product_variants', 'id'), (select max(id) from public.product_variants));

-- 6. SEED 10 MÁY CŨ / ỐNG KÍNH CŨ (USED UNITS) PHÂN BỔ TRÊN 5 CHI NHÁNH
insert into public.used_units (
    id, product_id, branch_id, condition_grade, serial_number, shutter_count,
    price, warranty_months, test_days, included_accessories, notes, is_available
) values
(1, 1, 1, 'Like new', 'SN4829104', '~2.800 shots, ngoại hình đẹp 99%', 39500000, 12, 15, 'Fullbox, pin zin NP-FZ100, sạc, dây đeo, cáp USB', 'Hàng chính hãng Sony VN còn BH hãng, sensor sạch đẹp hoàn hảo', true),
(2, 1, 2, 'Ngoại hình Khá', 'SN4102388', '~18.500 shots, trầy nhẹ đế máy', 35900000, 6, 15, 'Pin zin, sạc rời, dây đeo, nắp body', 'Hoạt động hoàn hảo mọi chức năng, cao su chắc chắn', true),
(3, 2, 1, 'Like new', 'SN7739201', '~1.200 shots, màu Bạc Silver 99.9%', 38200000, 12, 15, 'Fullbox trùng serial, pin zin, dây đeo chưa dùng', 'Đẹp như máy mới đập hộp', true),
(4, 4, 1, 'Ngoại hình Đẹp', 'CN9920145', '~6.400 shots, đẹp 98%', 38900000, 6, 15, 'Fullbox Lê Bảo Minh, pin LP-E6NH zin, sạc zin', 'Nguyên tem zin chưa từng tháo mở', true),
(5, 5, 3, 'Like new', 'CN3301842', '~1.900 shots, đẹp 99%', 25800000, 6, 15, 'Pin zin, sạc zin, dây đeo, hộp', 'Có sẵn tại CN An Giang, hỗ trợ ship toàn quốc', true),
(6, 7, 1, 'Like new', 'NK6012934', '~950 shots, đẹp keng 99.9%', 42500000, 9, 15, 'Fullbox + tặng kèm SmallRig Grip chính hãng', 'Máy khách nâng cấp lên Nikon Z8 để lại', true),
(7, 9, 2, 'Ngoại hình Đẹp', 'FJ8821043', '~4.100 shots, màu Silver đẹp 98%', 36800000, 6, 15, 'Fullbox Fujifilm VN, pin NP-W235 zin, cáp sạc', 'Màn hình đã dán cường lực từ lúc mua', true),
(8, 13, 1, 'Like new', 'GM2049182', 'Kính trong vắt không bụi mốc, đẹp 99%', 38500000, 6, 15, 'Fullbox, Hood zin, túi đựng lens, cáp trước sau', 'Nét căng ngay tại khẩu f/2.8 toàn dải', true),
(9, 16, 4, 'Ngoại hình Đẹp', 'SG5510294', 'Kính đẹp không trầy xước, ngoại hình 98%', 22900000, 6, 15, 'Hộp, Hood zin LH878-05, túi chống sốc', 'Có sẵn tại CN Mỹ Tho - Tiền Giang', true),
(10, 18, 5, 'Ngoại hình Khá', 'FJ1190284', 'Kính đẹp, vỏ có vết sờn nhẹ ở vòng khẩu', 8900000, 6, 15, 'Hood vuông kim loại, cáp trước sau zin', 'Có sẵn tại CN Đà Lạt, ảnh ra nét căng', true)
on conflict (id) do update set
    condition_grade = excluded.condition_grade,
    price = excluded.price,
    is_available = excluded.is_available;

select setval(pg_get_serial_sequence('public.used_units', 'id'), (select max(id) from public.used_units));

-- Đồng bộ lại số lượng & giá tối thiểu hàng cũ trên bảng products
update public.products p
set
    used_count = coalesce((
        select count(*) from public.used_units u
        where u.product_id = p.id and u.is_available = true
    ), 0),
    min_used_price = coalesce((
        select min(u.price) from public.used_units u
        where u.product_id = p.id and u.is_available = true
    ), 0);
