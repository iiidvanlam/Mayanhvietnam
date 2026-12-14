package com.mayanhvietnam.desktop;

import com.google.gson.annotations.SerializedName;

/** Một dòng trong giỏ hàng người dùng (đồng bộ bảng MySQL cart_items hoặc cục bộ cho khách vãng lai). */
public final class CartItem {
    public long id;
    public String userId;
    public long productId;
    @SerializedName("variant_id") public Long variantId;
    @SerializedName("used_unit_id") public Long usedUnitId;
    @SerializedName("item_type") public String itemType = "new";
    @SerializedName("pricing_tier") public String pricingTier = "official";
    public int quantity = 1;
    public Product product;
    public ProductVariant variant;
    @SerializedName("used_unit") public UsedUnit usedUnit;

    public boolean isUsed() { return "used".equals(itemType) && usedUnit != null; }

    public String displayName() {
        String base = product == null ? ("Sản phẩm #" + productId) : product.name;
        if (!isUsed() && variant != null && variant.label != null && !variant.label.isBlank()) {
            return base + " (" + variant.label + ")";
        }
        return base;
    }

    public String thumbnailUrl() {
        if (!isUsed() && variant != null && variant.thumbnailUrl != null && !variant.thumbnailUrl.isBlank()) {
            return variant.thumbnailUrl;
        }
        return product == null ? "" : product.thumbnailUrl;
    }

    public String conditionSummary() {
        if (isUsed()) {
            return "Máy cũ (" + usedUnit.conditionGrade + ")"
                    + (usedUnit.branchName().isBlank() ? "" : " - " + usedUnit.branchName());
        }
        int warranty = product == null ? 12 : product.warrantyMonths;
        String tier = "import".equals(pricingTier) ? "Nhập khẩu" : "Chính hãng";
        String varText = variant != null && variant.label != null && !variant.label.isBlank() ? " · " + variant.label : "";
        return "Hàng mới 100% - " + tier + varText + " (BH " + warranty + " tháng)";
    }

    public String giftSummary() {
        if (isUsed()) return usedUnit.includedAccessories == null ? "" : usedUnit.includedAccessories;
        if (product != null && product.promoGifts != null && !product.promoGifts.isEmpty()) {
            return String.join("; ", product.promoGifts);
        }
        return "";
    }

    public long unitPrice() {
        if (isUsed()) return usedUnit.price;
        if (product == null) return 0;
        if ("import".equals(pricingTier) && product.importPrice > 0) return product.importPrice;
        if (variant != null && variant.priceOverride > 0 && variant.priceOverride != product.officialPrice) {
            return variant.priceOverride;
        }
        return product.officialPrice;
    }

    public long unitDiscount() {
        if (isUsed() || product == null) return 0;
        if (!"import".equals(pricingTier) && variant != null && variant.priceOverride > 0
                && variant.priceOverride != product.officialPrice) {
            return 0;
        }
        return product.cashDiscount;
    }

    public long lineTotal() {
        return Math.max(unitPrice() - unitDiscount(), 0) * (long) quantity;
    }

    public int maxStock() {
        if (isUsed()) return 1;
        if (variant != null && product != null) return Math.min(variant.stockQuantity, product.stockQuantity);
        return product == null ? 99 : product.stockQuantity;
    }
}
