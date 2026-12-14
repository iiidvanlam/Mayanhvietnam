package com.mayanhvietnam.desktop;

/** Chi tiết đơn hàng (bảng MySQL order_items). */
public final class OrderItem {
    public long id;
    public long orderId;
    public Long productId;
    public String productNameSnapshot = "";
    public String itemType = "new";
    public String conditionLabel = "";
    public long unitPrice;
    public long discountAmount;
    public int quantity;
    public long lineTotal;
}
