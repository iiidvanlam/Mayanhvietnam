package com.mayanhvietnam.app.data.model;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;

public class CartItem implements Serializable {
    @SerializedName("id")
    private long id;

    @SerializedName("product_id")
    private long productId;

    @SerializedName("product_name")
    private String productName;

    @SerializedName("thumbnail_url")
    private String thumbnailUrl;

    @SerializedName("item_type")
    private String itemType = "new"; // "new" or "used"

    @SerializedName("pricing_tier")
    private String pricingTier = "official"; // "official" or "import"

    @SerializedName("used_unit_id")
    private Long usedUnitId;

    @SerializedName("variant_id")
    private Long variantId;

    @SerializedName("condition_label")
    private String conditionLabel;

    @SerializedName("gift_summary")
    private String giftSummary;

    @SerializedName("unit_price")
    private long unitPrice;

    @SerializedName("discount_amount")
    private long discountAmount;

    @SerializedName("quantity")
    private int quantity = 1;

    @SerializedName("max_stock")
    private int maxStock = 0;

    public CartItem() {}

    public String getUniqueCartKey() {
        if ("used".equalsIgnoreCase(itemType) && usedUnitId != null) {
            return "used_" + productId + "_" + usedUnitId;
        }
        return "new_" + productId + "_" + (variantId != null ? variantId : 0) + "_" + getPricingTier();
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public long getProductId() { return productId; }
    public void setProductId(long productId) { this.productId = productId; }

    public String getProductName() { return productName != null ? productName : ""; }
    public void setProductName(String productName) { this.productName = productName; }

    public String getThumbnailUrl() { return thumbnailUrl != null ? thumbnailUrl : ""; }
    public void setThumbnailUrl(String thumbnailUrl) { this.thumbnailUrl = thumbnailUrl; }

    public String getItemType() { return itemType != null ? itemType : "new"; }
    public void setItemType(String itemType) { this.itemType = itemType; }

    public boolean isUsedItem() {
        return "used".equalsIgnoreCase(itemType);
    }

    public String getPricingTier() { return pricingTier != null ? pricingTier : "official"; }
    public void setPricingTier(String pricingTier) { this.pricingTier = pricingTier; }

    public Long getUsedUnitId() { return usedUnitId; }
    public void setUsedUnitId(Long usedUnitId) { this.usedUnitId = usedUnitId; }

    public Long getVariantId() { return variantId; }
    public void setVariantId(Long variantId) { this.variantId = variantId; }

    public String getConditionLabel() {
        return conditionLabel != null ? conditionLabel : "Hàng mới 100% - Chính hãng";
    }
    public void setConditionLabel(String conditionLabel) { this.conditionLabel = conditionLabel; }

    public String getGiftSummary() { return giftSummary != null ? giftSummary : ""; }
    public void setGiftSummary(String giftSummary) { this.giftSummary = giftSummary; }

    public long getUnitPrice() { return unitPrice; }
    public void setUnitPrice(long unitPrice) { this.unitPrice = unitPrice; }

    public long getDiscountAmount() { return discountAmount; }
    public void setDiscountAmount(long discountAmount) { this.discountAmount = discountAmount; }

    public int getQuantity() {
        return isUsedItem() ? 1 : Math.max(1, quantity);
    }
    public void setQuantity(int quantity) {
        if (isUsedItem()) {
            this.quantity = 1;
            return;
        }
        int clamped = Math.max(1, quantity);
        if (maxStock > 0) {
            clamped = Math.min(clamped, maxStock);
        }
        this.quantity = clamped;
    }

    public int getMaxStock() { return Math.max(0, maxStock); }
    public void setMaxStock(int maxStock) {
        this.maxStock = Math.max(0, maxStock);
        if (!isUsedItem() && this.maxStock > 0 && this.quantity > this.maxStock) {
            this.quantity = this.maxStock;
        }
    }

    public int getEffectiveMaxQuantity() {
        if (isUsedItem()) return 1;
        return maxStock > 0 ? maxStock : 99;
    }

    public long getNetUnitPrice() {
        return Math.max(0L, unitPrice - discountAmount);
    }

    public long getLineTotal() {
        return getNetUnitPrice() * getQuantity();
    }
}
