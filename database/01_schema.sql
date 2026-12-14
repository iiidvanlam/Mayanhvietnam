-- ============================================================================
-- MÁY ẢNH VIỆT NAM - CƠ SỞ DỮ LIỆU MYSQL (DESKTOP JAVA 17 + JDBC)
-- Tương thích: MariaDB 10.4+ (XAMPP), MySQL 5.7+ (AppServ), MySQL 8.0+
-- ============================================================================

CREATE DATABASE IF NOT EXISTS mayanh_vietnam
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE mayanh_vietnam;

SET FOREIGN_KEY_CHECKS = 0;
DROP TABLE IF EXISTS password_resets;
DROP TABLE IF EXISTS payment_transactions;
DROP TABLE IF EXISTS order_items;
DROP TABLE IF EXISTS orders;
DROP TABLE IF EXISTS cart_items;
DROP TABLE IF EXISTS wishlists;
DROP TABLE IF EXISTS used_units;
DROP TABLE IF EXISTS product_variants;
DROP TABLE IF EXISTS products;
DROP TABLE IF EXISTS branches;
DROP TABLE IF EXISTS brands;
DROP TABLE IF EXISTS categories;
DROP TABLE IF EXISTS users;
SET FOREIGN_KEY_CHECKS = 1;

-- 1. Tài khoản người dùng, nhân viên và quản trị viên
CREATE TABLE users (
    id              CHAR(36)     NOT NULL,
    email           VARCHAR(191) NOT NULL,
    password_hash   VARCHAR(255) NOT NULL,
    full_name       VARCHAR(150) NOT NULL DEFAULT '',
    phone           VARCHAR(30)  NOT NULL DEFAULT '',
    salutation      VARCHAR(20)  NOT NULL DEFAULT 'Anh',
    default_address TEXT         NULL,
    role            ENUM('customer', 'staff', 'admin') NOT NULL DEFAULT 'customer',
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_users_email (email),
    KEY idx_users_role (role)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2. Danh mục sản phẩm (hỗ trợ danh mục cha - con)
CREATE TABLE categories (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    parent_id   BIGINT       NULL,
    name        VARCHAR(150) NOT NULL,
    slug        VARCHAR(191) NOT NULL,
    description TEXT         NULL,
    sort_order  INT          NOT NULL DEFAULT 0,
    is_active   TINYINT(1)   NOT NULL DEFAULT 1,
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_categories_slug (slug),
    KEY idx_categories_parent (parent_id),
    CONSTRAINT fk_categories_parent
        FOREIGN KEY (parent_id) REFERENCES categories(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 3. Thương hiệu / Hãng sản xuất
CREATE TABLE brands (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    name        VARCHAR(120) NOT NULL,
    slug        VARCHAR(191) NOT NULL,
    country     VARCHAR(80)  NOT NULL DEFAULT '',
    sort_order  INT          NOT NULL DEFAULT 0,
    is_active   TINYINT(1)   NOT NULL DEFAULT 1,
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_brands_slug (slug)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 4. Hệ thống chi nhánh cửa hàng
CREATE TABLE branches (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    name          VARCHAR(160) NOT NULL,
    city          VARCHAR(80)  NOT NULL DEFAULT '',
    address       VARCHAR(255) NOT NULL DEFAULT '',
    phone         VARCHAR(40)  NOT NULL DEFAULT '',
    zalo_phone    VARCHAR(40)  NOT NULL DEFAULT '',
    opening_hours VARCHAR(120) NOT NULL DEFAULT '08:00 - 20:00 (Thứ 2 - Chủ Nhật)',
    maps_url      VARCHAR(500) NOT NULL DEFAULT '',
    sort_order    INT          NOT NULL DEFAULT 0,
    is_active     TINYINT(1)   NOT NULL DEFAULT 1,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 5. Sản phẩm (máy ảnh, ống kính, flycam, đèn, phụ kiện)
CREATE TABLE products (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    sku              VARCHAR(100) NOT NULL,
    name             VARCHAR(255) NOT NULL,
    slug             VARCHAR(191) NOT NULL,
    category_id      BIGINT       NOT NULL,
    brand_id         BIGINT       NOT NULL,
    product_type     VARCHAR(40)  NOT NULL DEFAULT 'camera',
    sub_type         VARCHAR(60)  NOT NULL DEFAULT '',
    official_price   BIGINT       NOT NULL DEFAULT 0,
    original_price   BIGINT       NOT NULL DEFAULT 0,
    import_price     BIGINT       NOT NULL DEFAULT 0,
    cash_discount    BIGINT       NOT NULL DEFAULT 0,
    stock_quantity   INT          NOT NULL DEFAULT 0,
    warranty_months  INT          NOT NULL DEFAULT 12,
    is_featured      TINYINT(1)   NOT NULL DEFAULT 0,
    is_flash_sale    TINYINT(1)   NOT NULL DEFAULT 0,
    promo_badge      VARCHAR(80)  NOT NULL DEFAULT '',
    promo_end_at     DATETIME     NULL,
    promo_gifts      MEDIUMTEXT   NULL,
    highlight_specs  MEDIUMTEXT   NULL,
    specs_json       MEDIUMTEXT   NULL,
    in_the_box       MEDIUMTEXT   NULL,
    used_count       INT          NOT NULL DEFAULT 0,
    min_used_price   BIGINT       NOT NULL DEFAULT 0,
    description      MEDIUMTEXT   NULL,
    thumbnail_url    VARCHAR(500) NOT NULL DEFAULT '',
    gallery_urls     MEDIUMTEXT   NULL,
    video_review_url VARCHAR(500) NOT NULL DEFAULT '',
    is_active        TINYINT(1)   NOT NULL DEFAULT 1,
    created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_products_sku (sku),
    UNIQUE KEY uq_products_slug (slug),
    KEY idx_products_category (category_id),
    KEY idx_products_brand (brand_id),
    KEY idx_products_type (product_type),
    KEY idx_products_active (is_active),
    CONSTRAINT fk_products_category
        FOREIGN KEY (category_id) REFERENCES categories(id) ON DELETE RESTRICT,
    CONSTRAINT fk_products_brand
        FOREIGN KEY (brand_id) REFERENCES brands(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 6. Biến thể sản phẩm (màu sắc, combo kit)
CREATE TABLE product_variants (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    product_id     BIGINT       NOT NULL,
    label          VARCHAR(120) NOT NULL,
    color_hex      VARCHAR(20)  NOT NULL DEFAULT '#151414',
    price_override BIGINT       NOT NULL DEFAULT 0,
    stock_quantity INT          NOT NULL DEFAULT 5,
    thumbnail_url  VARCHAR(500) NOT NULL DEFAULT '',
    sort_order     INT          NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_variants_product (product_id),
    CONSTRAINT fk_variants_product
        FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 7. Kho máy cũ / ống kính đã qua sử dụng
CREATE TABLE used_units (
    id                   BIGINT       NOT NULL AUTO_INCREMENT,
    product_id           BIGINT       NOT NULL,
    branch_id            BIGINT       NOT NULL,
    condition_grade      VARCHAR(80)  NOT NULL DEFAULT 'Like new',
    serial_number        VARCHAR(100) NOT NULL DEFAULT '',
    shutter_count        VARCHAR(60)  NOT NULL DEFAULT '',
    price                BIGINT       NOT NULL DEFAULT 0,
    warranty_months      INT          NOT NULL DEFAULT 6,
    test_days            INT          NOT NULL DEFAULT 7,
    included_accessories TEXT         NULL,
    notes                TEXT         NULL,
    is_available         TINYINT(1)   NOT NULL DEFAULT 1,
    created_at           DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_used_units_product (product_id),
    KEY idx_used_units_branch (branch_id),
    KEY idx_used_units_available (is_available),
    CONSTRAINT fk_used_units_product
        FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE RESTRICT,
    CONSTRAINT fk_used_units_branch
        FOREIGN KEY (branch_id) REFERENCES branches(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 8. Danh sách sản phẩm yêu thích
CREATE TABLE wishlists (
    user_id    CHAR(36) NOT NULL,
    product_id BIGINT   NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id, product_id),
    KEY idx_wishlists_product (product_id),
    CONSTRAINT fk_wishlists_user
        FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_wishlists_product
        FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 9. Giỏ hàng người dùng đã đăng nhập
CREATE TABLE cart_items (
    id           BIGINT NOT NULL AUTO_INCREMENT,
    user_id      CHAR(36) NOT NULL,
    product_id   BIGINT NOT NULL,
    variant_id   BIGINT NULL,
    used_unit_id BIGINT NULL,
    item_type    ENUM('new', 'used') NOT NULL DEFAULT 'new',
    pricing_tier ENUM('official', 'import') NOT NULL DEFAULT 'official',
    quantity     INT NOT NULL DEFAULT 1,
    created_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_cart_user (user_id),
    KEY idx_cart_product (product_id),
    KEY idx_cart_used_unit (used_unit_id),
    CONSTRAINT fk_cart_user
        FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_cart_product
        FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE,
    CONSTRAINT fk_cart_variant
        FOREIGN KEY (variant_id) REFERENCES product_variants(id) ON DELETE SET NULL,
    CONSTRAINT fk_cart_used_unit
        FOREIGN KEY (used_unit_id) REFERENCES used_units(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 10. Đơn đặt hàng (trực tuyến & bán tại quầy POS)
CREATE TABLE orders (
    id                      BIGINT       NOT NULL AUTO_INCREMENT,
    order_code              VARCHAR(60)  NOT NULL,
    user_id                 CHAR(36)     NULL,
    salutation              VARCHAR(20)  NOT NULL DEFAULT 'Anh',
    customer_name           VARCHAR(150) NOT NULL,
    customer_phone          VARCHAR(30)  NOT NULL,
    customer_email          VARCHAR(191) NOT NULL DEFAULT '',
    shipping_address        TEXT         NOT NULL,
    note                    TEXT         NULL,
    payment_method          VARCHAR(40)  NOT NULL DEFAULT 'COD',
    subtotal                BIGINT       NOT NULL DEFAULT 0,
    discount_total          BIGINT       NOT NULL DEFAULT 0,
    total_amount            BIGINT       NOT NULL DEFAULT 0,
    deposit_amount          BIGINT       NOT NULL DEFAULT 0,
    remaining_amount        BIGINT       NOT NULL DEFAULT 0,
    payment_status          VARCHAR(40)  NOT NULL DEFAULT 'unpaid',
    payment_review_required TINYINT(1)   NOT NULL DEFAULT 0,
    status                  ENUM('pending', 'confirmed', 'shipping', 'completed', 'cancelled') NOT NULL DEFAULT 'pending',
    payment_access_token    VARCHAR(120) NOT NULL DEFAULT '',
    created_at              DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    paid_at                 DATETIME     NULL,
    updated_at              DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_orders_code (order_code),
    KEY idx_orders_user (user_id),
    KEY idx_orders_status (status),
    KEY idx_orders_created (created_at),
    CONSTRAINT fk_orders_user
        FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 11. Chi tiết sản phẩm trong đơn hàng
CREATE TABLE order_items (
    id                    BIGINT       NOT NULL AUTO_INCREMENT,
    order_id              BIGINT       NOT NULL,
    product_id            BIGINT       NULL,
    variant_id            BIGINT       NULL,
    used_unit_id          BIGINT       NULL,
    product_name_snapshot VARCHAR(255) NOT NULL,
    item_type             ENUM('new', 'used') NOT NULL DEFAULT 'new',
    condition_label       VARCHAR(255) NOT NULL DEFAULT '',
    unit_price            BIGINT       NOT NULL DEFAULT 0,
    discount_amount       BIGINT       NOT NULL DEFAULT 0,
    quantity              INT          NOT NULL DEFAULT 1,
    line_total            BIGINT       NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_order_items_order (order_id),
    KEY idx_order_items_product (product_id),
    CONSTRAINT fk_order_items_order
        FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE,
    CONSTRAINT fk_order_items_product
        FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE SET NULL,
    CONSTRAINT fk_order_items_variant
        FOREIGN KEY (variant_id) REFERENCES product_variants(id) ON DELETE SET NULL,
    CONSTRAINT fk_order_items_used_unit
        FOREIGN KEY (used_unit_id) REFERENCES used_units(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 12. Lịch sử giao dịch thanh toán tiền cọc / thanh toán tại quầy
CREATE TABLE payment_transactions (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    order_id         BIGINT       NOT NULL,
    transaction_code VARCHAR(80)  NOT NULL,
    method           VARCHAR(40)  NOT NULL,
    amount           BIGINT       NOT NULL DEFAULT 0,
    status           VARCHAR(30)  NOT NULL DEFAULT 'success',
    confirmed_by     CHAR(36)     NULL,
    note             VARCHAR(255) NOT NULL DEFAULT '',
    created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_payment_tx_code (transaction_code),
    KEY idx_payment_tx_order (order_id),
    CONSTRAINT fk_payments_order
        FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE,
    CONSTRAINT fk_payments_user
        FOREIGN KEY (confirmed_by) REFERENCES users(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 13. Mã xác thực OTP quên mật khẩu & đặt lại mật khẩu (hạn 5 phút, tối đa 5 lần thử)
CREATE TABLE password_resets (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    user_id    CHAR(36)     NOT NULL,
    otp_hash   VARCHAR(255) NOT NULL,
    attempts   INT          NOT NULL DEFAULT 0,
    expires_at DATETIME     NOT NULL,
    used_at    DATETIME     NULL,
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_password_resets_user (user_id),
    KEY idx_password_resets_expires (expires_at),
    CONSTRAINT fk_password_resets_user
        FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================================
-- STORED PROCEDURES & TRIGGERS
-- ============================================================================

DROP TRIGGER IF EXISTS trg_used_units_after_insert;
DROP TRIGGER IF EXISTS trg_used_units_after_update;
DROP TRIGGER IF EXISTS trg_used_units_after_delete;
DROP TRIGGER IF EXISTS trg_orders_enforce_deposit_before_shipping;
DROP PROCEDURE IF EXISTS sp_sync_product_used_stats;
DROP PROCEDURE IF EXISTS sp_get_admin_dashboard_stats;
DROP PROCEDURE IF EXISTS sp_confirm_order_deposit;

DELIMITER $$

-- Đồng bộ lại số lượng máy cũ và giá máy cũ thấp nhất của một sản phẩm
CREATE PROCEDURE sp_sync_product_used_stats(IN p_product_id BIGINT)
BEGIN
    UPDATE products
    SET used_count = (
            SELECT COUNT(*) FROM used_units
            WHERE product_id = p_product_id AND is_available = 1
        ),
        min_used_price = COALESCE((
            SELECT MIN(price) FROM used_units
            WHERE product_id = p_product_id AND is_available = 1
        ), 0)
    WHERE id = p_product_id;
END$$

CREATE TRIGGER trg_used_units_after_insert
AFTER INSERT ON used_units
FOR EACH ROW
BEGIN
    CALL sp_sync_product_used_stats(NEW.product_id);
END$$

CREATE TRIGGER trg_used_units_after_update
AFTER UPDATE ON used_units
FOR EACH ROW
BEGIN
    IF OLD.product_id <> NEW.product_id THEN
        CALL sp_sync_product_used_stats(OLD.product_id);
    END IF;
    CALL sp_sync_product_used_stats(NEW.product_id);
END$$

CREATE TRIGGER trg_used_units_after_delete
AFTER DELETE ON used_units
FOR EACH ROW
BEGIN
    CALL sp_sync_product_used_stats(OLD.product_id);
END$$

-- Trigger nghiệp vụ: Chặn chuyển đơn hàng sang Đang giao / Hoàn tất nếu chưa nhận tiền cọc
CREATE TRIGGER trg_orders_enforce_deposit_before_shipping
BEFORE UPDATE ON orders
FOR EACH ROW
BEGIN
    IF NEW.status IN ('shipping', 'completed')
       AND OLD.status <> NEW.status
       AND NEW.deposit_amount > 0
       AND NEW.payment_status NOT IN ('deposit_paid', 'paid') THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Đơn hàng chưa nhận tiền cọc nên chưa thể chuyển sang Đang giao hoặc Hoàn tất.';
    END IF;
END$$

-- Stored Procedure: Lấy số liệu tổng quan cho màn hình Dashboard Quản trị viên
CREATE PROCEDURE sp_get_admin_dashboard_stats()
BEGIN
    SELECT
        (SELECT COUNT(*) FROM products WHERE is_active = 1) AS total_products,
        (SELECT COUNT(*) FROM used_units WHERE is_available = 1) AS available_used_units,
        (SELECT COUNT(*) FROM orders WHERE status = 'pending') AS pending_orders,
        (SELECT COUNT(*) FROM orders) AS total_orders,
        COALESCE((
            SELECT SUM(total_amount)
            FROM orders
            WHERE status <> 'cancelled'
              AND payment_status IN ('deposit_paid', 'paid')
              AND payment_review_required = 0
        ), 0) AS total_revenue;
END$$

-- Stored Procedure: Xác nhận thanh toán tiền cọc (qua QR mô phỏng hoặc nhân viên xác nhận thủ công)
CREATE PROCEDURE sp_confirm_order_deposit(
    IN p_order_code   VARCHAR(60),
    IN p_method       VARCHAR(40),
    IN p_confirmed_by CHAR(36),
    IN p_note         VARCHAR(255)
)
BEGIN
    DECLARE v_order_id      BIGINT;
    DECLARE v_status        VARCHAR(30);
    DECLARE v_pay_status    VARCHAR(40);
    DECLARE v_deposit       BIGINT;
    DECLARE v_remaining     BIGINT;
    DECLARE v_new_pay_state VARCHAR(40);
    DECLARE v_tx_code       VARCHAR(80);

    SELECT id, status, payment_status, deposit_amount, remaining_amount
    INTO v_order_id, v_status, v_pay_status, v_deposit, v_remaining
    FROM orders
    WHERE order_code = p_order_code
    LIMIT 1;

    IF v_order_id IS NULL THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Không tìm thấy đơn hàng cần xác nhận cọc.';
    END IF;

    IF v_status = 'cancelled' THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Đơn hàng đã bị hủy, không thể xác nhận tiền cọc.';
    END IF;

    IF v_pay_status IN ('deposit_paid', 'paid') THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Đơn hàng này đã được xác nhận thanh toán cọc trước đó.';
    END IF;

    SET v_new_pay_state = IF(v_remaining <= 0, 'paid', 'deposit_paid');
    SET v_tx_code = CONCAT('TX-', DATE_FORMAT(NOW(), '%Y%m%d%H%i%s'), '-', LPAD(v_order_id, 5, '0'));

    UPDATE orders
    SET payment_status = v_new_pay_state,
        payment_review_required = 0,
        status = IF(status = 'pending', 'confirmed', status),
        paid_at = NOW()
    WHERE id = v_order_id;

    INSERT INTO payment_transactions (order_id, transaction_code, method, amount, status, confirmed_by, note)
    VALUES (v_order_id, v_tx_code, COALESCE(NULLIF(p_method, ''), 'BANK_TRANSFER'), v_deposit, 'success', p_confirmed_by, COALESCE(p_note, ''));
END$$

DELIMITER ;
