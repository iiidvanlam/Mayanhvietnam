package com.mayanhvietnam.desktop;

/** Đơn đặt hàng (bảng MySQL orders). */
public final class Order {
    public long id;
    public String orderCode = "";
    public String userId;
    public String salutation = "";
    public String customerName = "";
    public String customerPhone = "";
    public String customerEmail = "";
    public String shippingAddress = "";
    public String note = "";
    public String paymentMethod = "";
    public long subtotal;
    public long discountTotal;
    public long totalAmount;
    public long depositAmount;
    public long remainingAmount;
    public String paymentStatus = "";
    public boolean paymentReviewRequired;
    public String status = "";
    public String paymentAccessToken = "";
    public String createdAt;
    public String paidAt;

    /** Đơn được tính vào doanh thu: đã nhận cọc/thanh toán, không bị hủy và không cần đối soát. */
    public boolean countsAsRevenue() {
        return !"cancelled".equals(status)
                && ("deposit_paid".equals(paymentStatus) || "paid".equals(paymentStatus))
                && !paymentReviewRequired;
    }
}
