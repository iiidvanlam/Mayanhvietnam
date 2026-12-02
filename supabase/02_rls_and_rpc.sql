-- ============================================================================
-- MÁY ẢNH VIỆT NAM - RLS POLICIES, STORAGE & RPC (02_rls_and_rpc.sql)
-- Tuân thủ Supabase Security & RLS Performance Best Practices
-- ============================================================================

-- 1. HÀM KIỂM TRA QUYỀN ADMIN TRONG SCHEMA PRIVATE (Tránh đệ quy RLS & không lộ ra Data API)
create or replace function private.is_admin()
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
    select exists (
        select 1
        from public.profiles
        where id = (select auth.uid())
          and role = 'admin'
    );
$$;

grant usage on schema private to authenticated, service_role;
revoke execute on function private.is_admin() from public, anon;
grant execute on function private.is_admin() to authenticated, service_role;

-- 2. BẬT ROW LEVEL SECURITY TRÊN TOÀN BỘ 11 BẢNG PUBLIC
alter table public.profiles enable row level security;
alter table public.branches enable row level security;
alter table public.categories enable row level security;
alter table public.brands enable row level security;
alter table public.products enable row level security;
alter table public.product_variants enable row level security;
alter table public.used_units enable row level security;
alter table public.wishlists enable row level security;
alter table public.cart_items enable row level security;
alter table public.orders enable row level security;
alter table public.vnpay_payment_attempts enable row level security;
alter table public.order_items enable row level security;

alter table public.orders drop constraint if exists orders_payment_status_check;
alter table public.orders add constraint orders_payment_status_check
    check (payment_status in ('unpaid', 'pending_vnpay', 'deposit_paid', 'paid', 'failed', 'refunded', 'review_required'));

revoke all on public.vnpay_payment_attempts from public, anon, authenticated;
grant all on public.vnpay_payment_attempts to service_role;

insert into public.vnpay_payment_attempts(
    order_id, txn_ref, amount, status, transaction_no, created_at, updated_at
)
select id,
       vnpay_txn_ref,
       deposit_amount,
       case when payment_status in ('deposit_paid', 'paid', 'refunded') then 'paid'
            when payment_status = 'failed' then 'failed'
            else 'pending' end,
       vnpay_transaction_no,
       coalesce(vnpay_attempted_at, created_at),
       coalesce(vnpay_attempted_at, created_at)
from public.orders
where nullif(trim(vnpay_txn_ref), '') is not null
  and deposit_amount > 0
  and payment_status in ('unpaid', 'pending_vnpay', 'failed', 'deposit_paid', 'paid', 'refunded')
on conflict (txn_ref) do nothing;

-- Orders are created by place_order; authenticated admins can update only the
-- operational status column. Payment state is written by trusted server RPCs.
revoke insert, update on public.orders from anon, authenticated;
revoke update (
    id, order_code, user_id, salutation, customer_name, customer_phone,
    customer_email, shipping_address, note, payment_method, subtotal,
    discount_total, total_amount, deposit_amount, remaining_amount,
    payment_status, payment_access_token, vnpay_txn_ref,
    payment_review_required, vnpay_transaction_no, vnpay_attempted_at,
    paid_at, created_at, updated_at
) on public.orders from anon, authenticated;
grant update (status) on public.orders to authenticated;

-- 3. RLS CHO CÁC BẢNG DANH MỤC CÔNG KHAI (branches, categories, brands, products, product_variants, used_units)
-- Ai cũng đọc được (anon + authenticated); chỉ admin được INSERT / UPDATE / DELETE

drop policy if exists "branches_select_all" on public.branches;
create policy "branches_select_all" on public.branches
    for select to anon, authenticated using (true);

drop policy if exists "branches_insert_admin" on public.branches;
create policy "branches_insert_admin" on public.branches
    for insert to authenticated with check ((select private.is_admin()));

drop policy if exists "branches_update_admin" on public.branches;
create policy "branches_update_admin" on public.branches
    for update to authenticated
    using ((select private.is_admin()))
    with check ((select private.is_admin()));

drop policy if exists "branches_delete_admin" on public.branches;
create policy "branches_delete_admin" on public.branches
    for delete to authenticated using ((select private.is_admin()));

-- Categories
drop policy if exists "categories_select_all" on public.categories;
create policy "categories_select_all" on public.categories
    for select to anon, authenticated using (true);

drop policy if exists "categories_insert_admin" on public.categories;
create policy "categories_insert_admin" on public.categories
    for insert to authenticated with check ((select private.is_admin()));

drop policy if exists "categories_update_admin" on public.categories;
create policy "categories_update_admin" on public.categories
    for update to authenticated
    using ((select private.is_admin()))
    with check ((select private.is_admin()));

drop policy if exists "categories_delete_admin" on public.categories;
create policy "categories_delete_admin" on public.categories
    for delete to authenticated using ((select private.is_admin()));

-- Brands
drop policy if exists "brands_select_all" on public.brands;
create policy "brands_select_all" on public.brands
    for select to anon, authenticated using (true);

drop policy if exists "brands_insert_admin" on public.brands;
create policy "brands_insert_admin" on public.brands
    for insert to authenticated with check ((select private.is_admin()));

drop policy if exists "brands_update_admin" on public.brands;
create policy "brands_update_admin" on public.brands
    for update to authenticated
    using ((select private.is_admin()))
    with check ((select private.is_admin()));

drop policy if exists "brands_delete_admin" on public.brands;
create policy "brands_delete_admin" on public.brands
    for delete to authenticated using ((select private.is_admin()));

-- Products
drop policy if exists "products_select_all" on public.products;
create policy "products_select_all" on public.products
    for select to anon, authenticated using (true);

drop policy if exists "products_insert_admin" on public.products;
create policy "products_insert_admin" on public.products
    for insert to authenticated with check ((select private.is_admin()));

drop policy if exists "products_update_admin" on public.products;
create policy "products_update_admin" on public.products
    for update to authenticated
    using ((select private.is_admin()))
    with check ((select private.is_admin()));

drop policy if exists "products_delete_admin" on public.products;
create policy "products_delete_admin" on public.products
    for delete to authenticated using ((select private.is_admin()));

-- Product Variants
drop policy if exists "variants_select_all" on public.product_variants;
create policy "variants_select_all" on public.product_variants
    for select to anon, authenticated using (true);

drop policy if exists "variants_insert_admin" on public.product_variants;
create policy "variants_insert_admin" on public.product_variants
    for insert to authenticated with check ((select private.is_admin()));

drop policy if exists "variants_update_admin" on public.product_variants;
create policy "variants_update_admin" on public.product_variants
    for update to authenticated
    using ((select private.is_admin()))
    with check ((select private.is_admin()));

drop policy if exists "variants_delete_admin" on public.product_variants;
create policy "variants_delete_admin" on public.product_variants
    for delete to authenticated using ((select private.is_admin()));

-- Used Units
drop policy if exists "used_units_select_all" on public.used_units;
create policy "used_units_select_all" on public.used_units
    for select to anon, authenticated using (true);

drop policy if exists "used_units_insert_admin" on public.used_units;
create policy "used_units_insert_admin" on public.used_units
    for insert to authenticated with check ((select private.is_admin()));

drop policy if exists "used_units_update_admin" on public.used_units;
create policy "used_units_update_admin" on public.used_units
    for update to authenticated
    using ((select private.is_admin()))
    with check ((select private.is_admin()));

drop policy if exists "used_units_delete_admin" on public.used_units;
create policy "used_units_delete_admin" on public.used_units
    for delete to authenticated using ((select private.is_admin()));

-- 4. RLS CHO PROFILES (Chống tự nâng quyền role = 'admin')
drop policy if exists "profiles_select_own_or_admin" on public.profiles;
create policy "profiles_select_own_or_admin" on public.profiles
    for select to authenticated
    using (id = (select auth.uid()) or (select private.is_admin()));

drop policy if exists "profiles_insert_own" on public.profiles;
create policy "profiles_insert_own" on public.profiles
    for insert to authenticated
    with check (id = (select auth.uid()) and role = 'customer');

drop policy if exists "profiles_update_own_or_admin" on public.profiles;
create policy "profiles_update_own_or_admin" on public.profiles
    for update to authenticated
    using (id = (select auth.uid()) or (select private.is_admin()))
    with check (
        (select private.is_admin())
        or (
            id = (select auth.uid())
            and role = 'customer'
        )
    );

-- 5. RLS CHO WISHLISTS & CART ITEMS (User chỉ thao tác dữ liệu của chính mình)
drop policy if exists "wishlists_select_own" on public.wishlists;
create policy "wishlists_select_own" on public.wishlists
    for select to authenticated using (user_id = (select auth.uid()));

drop policy if exists "wishlists_insert_own" on public.wishlists;
create policy "wishlists_insert_own" on public.wishlists
    for insert to authenticated with check (user_id = (select auth.uid()));

drop policy if exists "wishlists_delete_own" on public.wishlists;
create policy "wishlists_delete_own" on public.wishlists
    for delete to authenticated using (user_id = (select auth.uid()));

drop policy if exists "cart_items_select_own" on public.cart_items;
create policy "cart_items_select_own" on public.cart_items
    for select to authenticated using (user_id = (select auth.uid()));

drop policy if exists "cart_items_insert_own" on public.cart_items;
create policy "cart_items_insert_own" on public.cart_items
    for insert to authenticated with check (user_id = (select auth.uid()));

drop policy if exists "cart_items_update_own" on public.cart_items;
create policy "cart_items_update_own" on public.cart_items
    for update to authenticated
    using (user_id = (select auth.uid()))
    with check (user_id = (select auth.uid()));

drop policy if exists "cart_items_delete_own" on public.cart_items;
create policy "cart_items_delete_own" on public.cart_items
    for delete to authenticated using (user_id = (select auth.uid()));

-- 6. RLS CHO ORDERS & ORDER ITEMS
drop policy if exists "orders_select_own_or_admin" on public.orders;
create policy "orders_select_own_or_admin" on public.orders
    for select to authenticated
    using (user_id = (select auth.uid()) or (select private.is_admin()));

-- Orders must be created through place_order so prices, stock, deposit, and
-- payment status are calculated by the database rather than supplied by clients.
drop policy if exists "orders_insert_authenticated" on public.orders;

drop policy if exists "orders_update_admin" on public.orders;
create policy "orders_update_admin" on public.orders
    for update to authenticated
    using ((select private.is_admin()))
    with check ((select private.is_admin()));

drop policy if exists "order_items_select_own_or_admin" on public.order_items;
create policy "order_items_select_own_or_admin" on public.order_items
    for select to authenticated
    using (
        (select private.is_admin())
        or exists (
            select 1 from public.orders o
            where o.id = order_items.order_id
              and o.user_id = (select auth.uid())
        )
    );

drop policy if exists "order_items_insert_own" on public.order_items;
revoke insert, update, delete on public.order_items from public, anon, authenticated;

-- ============================================================================
-- 7. RPC NGUYÊN TỬ: ĐẶT HÀNG & TRỪ KHO AN TOÀN (place_order)
-- Hỗ trợ cả khách đã đăng nhập và khách vãng lai (Guest Checkout như mayanhvietnam.com)
-- Hỗ trợ variant_id, VNPAY & tiền cọc 2 chiều (DepositPolicyCalculator)
-- ============================================================================
create or replace function public.place_order(
    p_salutation text,
    p_customer_name text,
    p_customer_phone text,
    p_customer_email text,
    p_shipping_address text,
    p_note text,
    p_payment_method text,
    p_items jsonb
)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_user_id uuid;
    v_order_id bigint;
    v_order_code text;
    v_payment_method text;
    v_payment_status text;
    v_vnpay_txn_ref text;
    v_payment_access_token text;
    v_item jsonb;
    v_product record;
    v_variant public.product_variants%rowtype;
    v_variant_price_override bigint := 0;
    v_used record;
    v_item_type text;
    v_pricing_tier text;
    v_qty integer;
    v_unit_price bigint;
    v_discount bigint;
    v_line_total bigint;
    v_subtotal bigint := 0;
    v_discount_total bigint := 0;
    v_total_amount bigint := 0;
    v_deposit_amount bigint := 0;
    v_remaining_amount bigint := 0;
    v_condition_label text;
    v_gift_summary text;
    v_used_unit_id bigint;
    v_variant_id bigint;
    v_product_id bigint;
begin
    if coalesce(trim(p_customer_name), '') = '' or coalesce(trim(p_customer_phone), '') = '' then
        raise exception 'Vui lòng nhập đầy đủ Họ tên và Số điện thoại người nhận.';
    end if;

    if p_items is null or jsonb_typeof(p_items) <> 'array' or jsonb_array_length(p_items) = 0 then
        raise exception 'Giỏ hàng trống, không thể đặt hàng.';
    end if;

    v_user_id := (select auth.uid());
    v_order_code := 'MAVN-' || to_char(now() at time zone 'Asia/Ho_Chi_Minh', 'YYYYMMDD') || '-' ||
                    upper(substr(replace(gen_random_uuid()::text, '-', ''), 1, 5));

    v_payment_method := case
        when p_payment_method in ('COD', 'BANK_TRANSFER', 'INSTALLMENT', 'MOMO_PAYLATER')
        then p_payment_method else 'COD'
    end;

    -- Only bank transfers use VNPay. Other methods keep their existing workflow
    -- and require the shop to confirm the deposit before fulfillment.
    v_payment_status := case
        when v_payment_method = 'BANK_TRANSFER' then 'pending_vnpay'
        else 'unpaid'
    end;
    v_vnpay_txn_ref := case
        when v_payment_method = 'BANK_TRANSFER' then replace(gen_random_uuid()::text, '-', '')
        else ''
    end;

    -- Tạo dòng orders nháp trước
    insert into public.orders (
        order_code, user_id, salutation, customer_name, customer_phone,
        customer_email, shipping_address, note, payment_method, payment_status,
        vnpay_txn_ref, subtotal, discount_total, total_amount,
        deposit_amount, remaining_amount, status
    ) values (
        v_order_code,
        v_user_id,
        case when p_salutation in ('Anh', 'Chị') then p_salutation else 'Anh' end,
        trim(p_customer_name),
        trim(p_customer_phone),
        coalesce(trim(p_customer_email), ''),
        coalesce(nullif(trim(p_shipping_address), ''), 'Nhận tại cửa hàng Máy Ảnh Việt Nam'),
        coalesce(trim(p_note), ''),
        v_payment_method,
        v_payment_status,
        v_vnpay_txn_ref,
        0, 0, 0, 0, 0, 'pending'
    )
    returning id, payment_access_token into v_order_id, v_payment_access_token;

    -- Duyệt từng sản phẩm trong giỏ, kiểm tra giá và trừ kho
    for v_item in select * from jsonb_array_elements(p_items)
    loop
        v_variant := null;
        v_variant_price_override := 0;

        v_product_id := (v_item ->> 'product_id')::bigint;
        v_item_type := coalesce(nullif(trim(v_item ->> 'item_type'), ''), 'new');
        v_pricing_tier := coalesce(nullif(trim(v_item ->> 'pricing_tier'), ''), 'official');
        v_qty := greatest(coalesce((v_item ->> 'quantity')::integer, 1), 1);
        v_used_unit_id := nullif(nullif(trim(coalesce(v_item ->> 'used_unit_id', '')), '')::bigint, 0);
        v_variant_id := nullif(nullif(trim(coalesce(v_item ->> 'variant_id', '')), '')::bigint, 0);

        select * into v_product
        from public.products
        where id = v_product_id and is_active = true
        for update;

        if not found then
            raise exception 'Sản phẩm (ID: %) không tồn tại hoặc đã ngừng kinh doanh.', v_product_id;
        end if;

        if v_item_type = 'used' and v_used_unit_id is not null then
            select u.*, b.name as branch_name
            into v_used
            from public.used_units u
            join public.branches b on b.id = u.branch_id
            where u.id = v_used_unit_id
              and u.product_id = v_product_id
              and u.is_available = true
            for update of u;

            if not found then
                raise exception 'Máy cũ "%" (Mã #%) vừa được khách khác đặt mua.', v_product.name, v_used_unit_id;
            end if;

            v_qty := 1;
            v_variant_id := null;
            v_unit_price := v_used.price;
            v_discount := 0;
            v_line_total := v_unit_price;
            v_condition_label := 'Hàng cũ (' || v_used.condition_grade || ') - ' || v_used.branch_name ||
                                 ' - BH ' || v_used.warranty_months || ' tháng';
            v_gift_summary := v_used.included_accessories;

            -- Đánh dấu máy cũ đã bán
            update public.used_units
            set is_available = false
            where id = v_used_unit_id;
        else
            if v_product.stock_quantity < v_qty then
                raise exception 'Sản phẩm "%" chỉ còn % máy trong kho.', v_product.name, v_product.stock_quantity;
            end if;

            if v_variant_id is not null then
                select * into v_variant
                from public.product_variants
                where id = v_variant_id and product_id = v_product_id
                for update;

                if not found then
                    raise exception 'Biến thể sản phẩm (ID: %) không hợp lệ.', v_variant_id;
                end if;

                if v_variant.stock_quantity < v_qty then
                    raise exception 'Phiên bản "%" chỉ còn % máy trong kho.', v_variant.label, v_variant.stock_quantity;
                end if;

                update public.product_variants
                set stock_quantity = stock_quantity - v_qty
                where id = v_variant_id;

                v_variant_price_override := coalesce(v_variant.price_override, 0);
            end if;

            if v_pricing_tier = 'import' and v_product.import_price > 0 then
                v_unit_price := v_product.import_price;
                v_discount := v_product.cash_discount;
            elsif v_variant_id is not null
                  and v_variant_price_override > 0
                  and v_variant_price_override <> v_product.official_price then
                v_unit_price := v_variant_price_override;
                v_discount := 0;
            else
                v_unit_price := v_product.official_price;
                v_discount := v_product.cash_discount;
            end if;

            v_line_total := greatest(v_unit_price - v_discount, 0) * v_qty;
            v_condition_label := coalesce(
                nullif(trim(v_item ->> 'condition_label'), ''),
                'Hàng mới 100% - Chính hãng (BH ' || v_product.warranty_months || ' tháng)'
            );
            v_gift_summary := coalesce(v_item ->> 'gift_summary', '');

            -- Trừ tồn kho hàng mới
            update public.products
            set stock_quantity = stock_quantity - v_qty
            where id = v_product_id;
        end if;

        v_subtotal := v_subtotal + (v_unit_price * v_qty);
        v_discount_total := v_discount_total + (v_discount * v_qty);
        v_total_amount := v_total_amount + v_line_total;

        insert into public.order_items (
            order_id, product_id, variant_id, used_unit_id, product_name_snapshot,
            thumbnail_snapshot, item_type, condition_label, gift_summary,
            unit_price, discount_amount, quantity, line_total
        ) values (
            v_order_id, v_product_id, v_variant_id, v_used_unit_id, v_product.name,
            v_product.thumbnail_url, v_item_type, v_condition_label, v_gift_summary,
            v_unit_price, v_discount, v_qty, v_line_total
        );
    end loop;

    -- Công thức tiền cọc 2 chiều (khớp DepositPolicyCalculator.java)
    if v_total_amount <= 0 then
        v_deposit_amount := 0;
        v_remaining_amount := 0;
    elsif v_total_amount < 100000 then
        v_deposit_amount := v_total_amount;
        v_remaining_amount := 0;
    elsif v_total_amount < 5000000 then
        v_deposit_amount := least(greatest(((v_total_amount * 10 + 50000) / 100000) * 1000, 100000), v_total_amount);
        v_remaining_amount := v_total_amount - v_deposit_amount;
    elsif v_total_amount < 30000000 then
        v_deposit_amount := least(greatest(((v_total_amount * 15 + 50000) / 100000) * 1000, 500000), 3000000);
        v_deposit_amount := least(v_deposit_amount, v_total_amount);
        v_remaining_amount := v_total_amount - v_deposit_amount;
    else
        v_deposit_amount := least(greatest(((v_total_amount * 20 + 50000) / 100000) * 1000, 3000000), 5000000);
        v_deposit_amount := least(v_deposit_amount, v_total_amount);
        v_remaining_amount := v_total_amount - v_deposit_amount;
    end if;

    if v_deposit_amount <= 0 then
        raise exception 'Order must have a positive deposit before it can be shipped.';
    end if;

    -- Cập nhật tổng tiền & tiền cọc lên đơn hàng
    update public.orders
    set
        subtotal = v_subtotal,
        discount_total = v_discount_total,
        total_amount = v_total_amount,
        deposit_amount = v_deposit_amount,
        remaining_amount = v_remaining_amount
    where id = v_order_id;

    -- Xóa giỏ hàng server nếu đã đăng nhập
    if v_user_id is not null then
        delete from public.cart_items where user_id = v_user_id;
    end if;

    return jsonb_build_object(
        'order_id', v_order_id,
        'order_code', v_order_code,
        'subtotal', v_subtotal,
        'discount_total', v_discount_total,
        'total_amount', v_total_amount,
        'deposit_amount', v_deposit_amount,
        'remaining_amount', v_remaining_amount,
        'payment_method', v_payment_method,
        'payment_status', v_payment_status,
        'vnpay_txn_ref', v_vnpay_txn_ref,
        'payment_access_token', v_payment_access_token,
        'status', 'pending'
    );
end;
$$;

revoke all on function public.place_order(text, text, text, text, text, text, text, jsonb) from public;
grant execute on function public.place_order(text, text, text, text, text, text, text, jsonb) to anon, authenticated, service_role;

-- ============================================================================
-- 7b. SERVER-ONLY VNPay attempt creation and payment confirmation
-- ============================================================================
create or replace function public.begin_vnpay_payment(
    p_order_code text,
    p_payment_access_token text,
    p_current_txn_ref text,
    p_new_txn_ref text
)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_order public.orders%rowtype;
begin
    if coalesce(trim(p_order_code), '') = ''
       or coalesce(trim(p_payment_access_token), '') = ''
       or coalesce(trim(p_new_txn_ref), '') = '' then
        raise exception 'Missing VNPay order or payment reference.';
    end if;

    update public.orders
    set vnpay_txn_ref = trim(p_new_txn_ref),
        vnpay_attempted_at = clock_timestamp(),
        payment_status = 'pending_vnpay',
        vnpay_transaction_no = ''
    where order_code = trim(p_order_code)
      and payment_access_token = trim(p_payment_access_token)
      and coalesce(trim(vnpay_txn_ref), '') = coalesce(trim(p_current_txn_ref), '')
      and payment_method = 'BANK_TRANSFER'
      and status <> 'cancelled'
      and deposit_amount > 0
      and coalesce(payment_review_required, false) = false
      and payment_status in ('unpaid', 'pending_vnpay', 'failed')
      and (payment_status in ('unpaid', 'failed')
           or vnpay_attempted_at is null
           or vnpay_attempted_at <= clock_timestamp() - interval '15 seconds')
    returning * into v_order;

    if not found then
        raise exception 'A VNPay payment is active, expired, or already confirmed. Check the payment status before retrying.';
    end if;

    insert into public.vnpay_payment_attempts(order_id, txn_ref, amount)
    values (v_order.id, trim(p_new_txn_ref), v_order.deposit_amount);

    return jsonb_build_object(
        'order_code', v_order.order_code,
        'payment_status', v_order.payment_status,
        'deposit_amount', v_order.deposit_amount,
        'vnpay_txn_ref', v_order.vnpay_txn_ref
    );
end;
$$;

revoke all on function public.begin_vnpay_payment(text, text, text, text) from public, anon, authenticated;
grant execute on function public.begin_vnpay_payment(text, text, text, text) to service_role;

-- ============================================================================
-- Admin confirms deposits received through non-VNPay payment methods.
-- ============================================================================
create or replace function public.admin_confirm_manual_deposit(p_order_code text)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_order public.orders%rowtype;
begin
    if coalesce((select auth.role()), '') <> 'authenticated'
       or not (select private.is_admin()) then
        raise exception 'Only an authenticated admin can confirm a manual deposit.';
    end if;
    if coalesce(trim(p_order_code), '') = '' then
        raise exception 'Missing order code.';
    end if;

    select * into v_order
    from public.orders
    where order_code = trim(p_order_code)
    for update;
    if not found then
        raise exception 'Order not found.';
    end if;
    if v_order.payment_method in ('BANK_TRANSFER', 'VNPAY') then
        raise exception 'Bank transfers must be confirmed by VNPay.';
    end if;
    if v_order.status = 'cancelled'
       or v_order.payment_status in ('refunded', 'review_required')
       or coalesce(v_order.payment_review_required, false) = true then
        raise exception 'Cancelled, refunded, or flagged orders require manual reconciliation.';
    end if;
    if v_order.deposit_amount <= 0 then
        raise exception 'Order has no valid deposit amount.';
    end if;
    if v_order.payment_status in ('deposit_paid', 'paid') then
        return jsonb_build_object(
            'order_code', v_order.order_code,
            'payment_status', v_order.payment_status,
            'status', v_order.status,
            'deposit_amount', v_order.deposit_amount,
            'remaining_amount', v_order.remaining_amount,
            'already_confirmed', true
        );
    end if;
    if exists (
        select 1
        from public.vnpay_payment_attempts
        where order_id = v_order.id
          and status = 'pending'
    ) then
        raise exception 'A VNPay payment attempt is still pending.';
    end if;

    update public.orders
    set payment_status = case when remaining_amount > 0 then 'deposit_paid' else 'paid' end,
        status = case when status = 'pending' then 'confirmed' else status end,
        paid_at = coalesce(paid_at, now())
    where id = v_order.id
    returning * into v_order;

    return jsonb_build_object(
        'order_code', v_order.order_code,
        'payment_status', v_order.payment_status,
        'status', v_order.status,
        'deposit_amount', v_order.deposit_amount,
        'remaining_amount', v_order.remaining_amount,
        'already_confirmed', false
    );
end;
$$;

revoke all on function public.admin_confirm_manual_deposit(text) from public, anon, authenticated;
grant execute on function public.admin_confirm_manual_deposit(text) to authenticated;

-- ============================================================================
-- 7c. RPC XÁC NHẬN THANH TOÁN VNPAY (confirm_vnpay_payment)
-- ============================================================================
create or replace function public.confirm_vnpay_payment(
    p_order_code text,
    p_vnpay_txn_ref text,
    p_transaction_no text,
    p_response_code text,
    p_paid_amount bigint
)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_order public.orders%rowtype;
    v_attempt public.vnpay_payment_attempts%rowtype;
    v_new_payment_status text;
    v_new_status text;
begin
    if coalesce((select auth.role()), '') <> 'service_role' then
        raise exception 'Only the trusted payment server can confirm VNPay payments.';
    end if;
    if coalesce(trim(p_order_code), '') = '' or coalesce(trim(p_vnpay_txn_ref), '') = '' then
        raise exception 'Missing order code or VNPay transaction reference.';
    end if;

    select * into v_order
    from public.orders
    where order_code = trim(p_order_code)
    for update;
    if not found then
        raise exception 'Order not found.';
    end if;

    select * into v_attempt
    from public.vnpay_payment_attempts
    where order_id = v_order.id
      and txn_ref = trim(p_vnpay_txn_ref)
    for update;
    if not found then
        raise exception 'VNPay transaction reference does not belong to this order.';
    end if;
    if v_attempt.amount <> v_order.deposit_amount
       or coalesce(p_paid_amount, 0) <> v_attempt.amount then
        raise exception 'VNPay paid amount does not match the recorded deposit.';
    end if;

    if v_attempt.status in ('paid', 'duplicate_paid', 'paid_after_cancel') then
        return jsonb_build_object(
            'order_code', v_order.order_code,
            'payment_status', v_order.payment_status,
            'status', v_order.status,
            'deposit_amount', v_order.deposit_amount,
            'remaining_amount', v_order.remaining_amount,
            'already_processed', true,
            'duplicate_payment', v_attempt.status = 'duplicate_paid',
            'manual_review', v_attempt.status = 'paid_after_cancel'
        );
    end if;
    if v_attempt.status = 'failed' and trim(coalesce(p_response_code, '')) <> '00' then
        return jsonb_build_object(
            'order_code', v_order.order_code,
            'payment_status', v_order.payment_status,
            'status', v_order.status,
            'already_processed', true
        );
    end if;

    if trim(coalesce(p_response_code, '')) = '00' then
        if v_order.status = 'cancelled'
           or v_order.payment_status in ('refunded', 'review_required') then
            update public.vnpay_payment_attempts
            set status = 'paid_after_cancel',
                response_code = trim(p_response_code),
                transaction_no = coalesce(nullif(trim(p_transaction_no), ''), transaction_no),
                updated_at = clock_timestamp()
            where id = v_attempt.id;
            update public.orders
            set payment_status = 'review_required',
                payment_review_required = true,
                vnpay_transaction_no = coalesce(nullif(trim(p_transaction_no), ''), vnpay_transaction_no),
                paid_at = coalesce(paid_at, now())
            where id = v_order.id
            returning * into v_order;
            return jsonb_build_object(
                'order_code', v_order.order_code,
                'payment_status', v_order.payment_status,
                'status', v_order.status,
                'manual_review', true
            );
        end if;

        if v_order.payment_status in ('deposit_paid', 'paid') then
            update public.vnpay_payment_attempts
            set status = 'duplicate_paid',
                response_code = trim(p_response_code),
                transaction_no = coalesce(nullif(trim(p_transaction_no), ''), transaction_no),
                updated_at = clock_timestamp()
            where id = v_attempt.id;
            update public.orders
            set payment_review_required = true,
                vnpay_transaction_no = coalesce(nullif(trim(p_transaction_no), ''), vnpay_transaction_no)
            where id = v_order.id
            returning * into v_order;
            return jsonb_build_object(
                'order_code', v_order.order_code,
                'payment_status', v_order.payment_status,
                'status', v_order.status,
                'payment_review_required', true,
                'duplicate_payment', true
            );
        end if;

        v_new_payment_status := case when v_order.remaining_amount > 0 then 'deposit_paid' else 'paid' end;
        v_new_status := case when v_order.status = 'pending' then 'confirmed' else v_order.status end;
        update public.vnpay_payment_attempts
        set status = 'paid',
            response_code = trim(p_response_code),
            transaction_no = coalesce(nullif(trim(p_transaction_no), ''), transaction_no),
            updated_at = clock_timestamp()
        where id = v_attempt.id;
        update public.orders
        set payment_status = v_new_payment_status,
            status = v_new_status,
            vnpay_transaction_no = coalesce(nullif(trim(p_transaction_no), ''), vnpay_transaction_no),
            paid_at = coalesce(paid_at, now())
        where id = v_order.id
        returning * into v_order;
    else
        update public.vnpay_payment_attempts
        set status = 'failed',
            response_code = trim(coalesce(p_response_code, '')),
            transaction_no = coalesce(nullif(trim(p_transaction_no), ''), transaction_no),
            updated_at = clock_timestamp()
        where id = v_attempt.id;

        -- A late failure from an older attempt must not overwrite the newer attempt's state.
        if v_order.vnpay_txn_ref = trim(p_vnpay_txn_ref)
           and v_order.payment_status not in ('deposit_paid', 'paid', 'refunded', 'review_required') then
            update public.orders
            set payment_status = 'failed',
                vnpay_transaction_no = coalesce(nullif(trim(p_transaction_no), ''), vnpay_transaction_no)
            where id = v_order.id
            returning * into v_order;
        end if;
    end if;

    return jsonb_build_object(
        'order_code', v_order.order_code,
        'payment_status', v_order.payment_status,
        'status', v_order.status,
        'deposit_amount', v_order.deposit_amount,
        'remaining_amount', v_order.remaining_amount,
        'already_processed', false
    );
end;
$$;

revoke all on function public.confirm_vnpay_payment(text, text, text, text, bigint) from public;
revoke all on function public.confirm_vnpay_payment(text, text, text, text, bigint) from anon, authenticated;
grant execute on function public.confirm_vnpay_payment(text, text, text, text, bigint) to service_role;

create or replace function public.enforce_deposit_before_shipping()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
    if tg_op = 'UPDATE' then
        if (new.payment_status is distinct from old.payment_status
            or new.payment_review_required is distinct from old.payment_review_required)
           and coalesce((select auth.role()), '') <> 'service_role'
           and not (
               coalesce((select auth.role()), '') = 'authenticated'
               and (select private.is_admin())
           ) then
            raise exception 'Payment status can only be changed by the trusted payment server.';
        end if;

        if old.status = 'cancelled' and new.status <> 'cancelled' then
            raise exception 'Không thể khôi phục đơn hàng đã hủy.';
        end if;
    end if;

    if new.status in ('shipping', 'completed')
       and (coalesce(new.deposit_amount, 0) <= 0
            or new.payment_status not in ('deposit_paid', 'paid')
            or coalesce(new.payment_review_required, false) = true) then
        raise exception 'Không thể giao hoặc hoàn tất đơn khi chưa xác nhận tiền cọc hoặc đơn đang cần đối soát giao dịch.';
    end if;
    return new;
end;
$$;

create or replace trigger trg_enforce_deposit_before_shipping
    before insert or update of status, payment_status, payment_review_required on public.orders
    for each row execute function public.enforce_deposit_before_shipping();

revoke all on function public.enforce_deposit_before_shipping() from public, anon, authenticated;

create or replace function public.restore_inventory_on_order_cancel()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_item record;
begin
    for v_item in
        select product_id, variant_id, used_unit_id, item_type, quantity
        from public.order_items
        where order_id = new.id
    loop
        if v_item.item_type = 'used' and v_item.used_unit_id is not null then
            update public.used_units
            set is_available = true
            where id = v_item.used_unit_id;
        else
            if v_item.product_id is not null then
                update public.products
                set stock_quantity = stock_quantity + greatest(coalesce(v_item.quantity, 1), 1)
                where id = v_item.product_id;
            end if;
            if v_item.variant_id is not null then
                update public.product_variants
                set stock_quantity = stock_quantity + greatest(coalesce(v_item.quantity, 1), 1)
                where id = v_item.variant_id;
            end if;
        end if;
    end loop;
    return new;
end;
$$;

create or replace trigger trg_restore_inventory_on_order_cancel
    after update of status on public.orders
    for each row
    when (old.status is distinct from 'cancelled' and new.status = 'cancelled')
    execute function public.restore_inventory_on_order_cancel();

revoke all on function public.restore_inventory_on_order_cancel() from public, anon, authenticated;

-- ============================================================================
-- 8. RPC THỐNG KÊ ADMIN DASHBOARD (get_admin_dashboard_stats)
-- ============================================================================
create or replace function public.get_admin_dashboard_stats()
returns jsonb
language plpgsql
security invoker
set search_path = ''
as $$
declare
    v_total_products integer;
    v_available_used integer;
    v_pending_orders integer;
    v_total_orders integer;
    v_total_revenue bigint;
begin
    if not (select private.is_admin()) then
        raise exception 'Chỉ Quản trị viên (Admin) mới có quyền xem thống kê.';
    end if;

    select count(*) into v_total_products from public.products where is_active = true;
    select count(*) into v_available_used from public.used_units where is_available = true;
    select count(*) into v_pending_orders from public.orders where status = 'pending';
    select count(*) into v_total_orders from public.orders;
    select coalesce(sum(total_amount), 0) into v_total_revenue
    from public.orders
    where status in ('pending', 'confirmed', 'shipping', 'completed')
      and payment_status in ('deposit_paid', 'paid')
      and coalesce(payment_review_required, false) = false;

    return jsonb_build_object(
        'total_products', v_total_products,
        'available_used_units', v_available_used,
        'pending_orders', v_pending_orders,
        'total_orders', v_total_orders,
        'total_revenue', v_total_revenue
    );
end;
$$;

revoke all on function public.get_admin_dashboard_stats() from public, anon;
grant execute on function public.get_admin_dashboard_stats() to authenticated, service_role;

-- ============================================================================
-- 9. SUPABASE STORAGE BUCKET (product-images)
-- ============================================================================
insert into storage.buckets (id, name, public)
values ('product-images', 'product-images', true)
on conflict (id) do update set public = true;

drop policy if exists "product_images_public_read" on storage.objects;
create policy "product_images_public_read" on storage.objects
    for select to anon, authenticated
    using (bucket_id = 'product-images');

drop policy if exists "product_images_admin_insert" on storage.objects;
create policy "product_images_admin_insert" on storage.objects
    for insert to authenticated
    with check (bucket_id = 'product-images' and (select private.is_admin()));

drop policy if exists "product_images_admin_update" on storage.objects;
create policy "product_images_admin_update" on storage.objects
    for update to authenticated
    using (bucket_id = 'product-images' and (select private.is_admin()))
    with check (bucket_id = 'product-images' and (select private.is_admin()));

drop policy if exists "product_images_admin_delete" on storage.objects;
create policy "product_images_admin_delete" on storage.objects
    for delete to authenticated
    using (bucket_id = 'product-images' and (select private.is_admin()));
