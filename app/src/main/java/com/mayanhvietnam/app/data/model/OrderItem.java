package com.mayanhvietnam.app.data.model;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;

public class OrderItem implements Serializable {
    @SerializedName("id")
    private long id;

    @SerializedName("order_id")
    private long orderId;

    @SerializedName("product_id")
    private Long productId;

    @SerializedName("variant_id")
    private Long variantId;

    @SerializedName("used_unit_id")
    private Long usedUnitId;

    @SerializedName("product_name_snapshot")
    private String productNameSnapshot;

    @SerializedName("thumbnail_snapshot")
    private String thumbnailSnapshot;

    @SerializedName("item_type")
    private String itemType;

    @SerializedName("condition_label")
    private String conditionLabel;

    @SerializedName("gift_summary")
    private String giftSummary;

    @SerializedName("unit_price")
    private long unitPrice;

    @SerializedName("discount_amount")
    private long discountAmount;

    @SerializedName("quantity")
    private int quantity;

    @SerializedName("line_total")
    private long lineTotal;

    public OrderItem() {}

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public long getOrderId() { return orderId; }
    public void setOrderId(long orderId) { this.orderId = orderId; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public Long getVariantId() { return variantId; }
    public void setVariantId(Long variantId) { this.variantId = variantId; }
    public Long getUsedUnitId() { return usedUnitId; }
    public void setUsedUnitId(Long usedUnitId) { this.usedUnitId = usedUnitId; }
    public String getProductNameSnapshot() { return productNameSnapshot != null ? productNameSnapshot : ""; }
    public void setProductNameSnapshot(String productNameSnapshot) { this.productNameSnapshot = productNameSnapshot; }
    public String getThumbnailSnapshot() { return thumbnailSnapshot != null ? thumbnailSnapshot : ""; }
    public void setThumbnailSnapshot(String thumbnailSnapshot) { this.thumbnailSnapshot = thumbnailSnapshot; }
    public String getItemType() { return itemType != null ? itemType : "new"; }
    public void setItemType(String itemType) { this.itemType = itemType; }
    public String getConditionLabel() { return conditionLabel != null ? conditionLabel : ""; }
    public void setConditionLabel(String conditionLabel) { this.conditionLabel = conditionLabel; }
    public String getGiftSummary() { return giftSummary != null ? giftSummary : ""; }
    public void setGiftSummary(String giftSummary) { this.giftSummary = giftSummary; }
    public long getUnitPrice() { return unitPrice; }
    public void setUnitPrice(long unitPrice) { this.unitPrice = unitPrice; }
    public long getDiscountAmount() { return discountAmount; }
    public void setDiscountAmount(long discountAmount) { this.discountAmount = discountAmount; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
    public long getLineTotal() { return lineTotal; }
    public void setLineTotal(long lineTotal) { this.lineTotal = lineTotal; }

    public static OrderItem fromCartItem(CartItem cartItem) {
        OrderItem oi = new OrderItem();
        if (cartItem == null) return oi;
        oi.setProductId(cartItem.getProductId());
        oi.setVariantId(cartItem.getVariantId());
        oi.setUsedUnitId(cartItem.getUsedUnitId());
        oi.setProductNameSnapshot(cartItem.getProductName());
        oi.setThumbnailSnapshot(cartItem.getThumbnailUrl());
        oi.setItemType(cartItem.getItemType());
        oi.setConditionLabel(cartItem.getConditionLabel());
        oi.setGiftSummary(cartItem.getGiftSummary());
        oi.setUnitPrice(cartItem.getUnitPrice());
        oi.setDiscountAmount(cartItem.getDiscountAmount());
        oi.setQuantity(cartItem.getQuantity());
        oi.setLineTotal(cartItem.getLineTotal());
        return oi;
    }
}
