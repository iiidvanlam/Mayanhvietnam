package com.mayanhvietnam.app.data.model;

import com.google.gson.annotations.SerializedName;
import com.mayanhvietnam.app.util.PaymentRoutePolicy;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class Order implements Serializable {
    @SerializedName("id")
    private long id;

    @SerializedName("order_code")
    private String orderCode;

    @SerializedName("user_id")
    private String userId;

    @SerializedName("salutation")
    private String salutation;

    @SerializedName("customer_name")
    private String customerName;

    @SerializedName("customer_phone")
    private String customerPhone;

    @SerializedName("customer_email")
    private String customerEmail;

    @SerializedName("shipping_address")
    private String shippingAddress;

    @SerializedName("note")
    private String note;

    @SerializedName("payment_method")
    private String paymentMethod;

    @SerializedName("subtotal")
    private long subtotal;

    @SerializedName("discount_total")
    private long discountTotal;

    @SerializedName("total_amount")
    private long totalAmount;

    @SerializedName("deposit_amount")
    private long depositAmount;

    @SerializedName("remaining_amount")
    private long remainingAmount;

    @SerializedName("payment_status")
    private String paymentStatus;

    @SerializedName("payment_review_required")
    private boolean paymentReviewRequired;

    @SerializedName("payment_access_token")
    private String paymentAccessToken;

    @SerializedName("vnpay_txn_ref")
    private String vnpayTxnRef;

    @SerializedName("vnpay_transaction_no")
    private String vnpayTransactionNo;

    @SerializedName("paid_at")
    private String paidAt;

    @SerializedName("status")
    private String status;

    @SerializedName("created_at")
    private String createdAt;

    @SerializedName("order_items")
    private List<OrderItem> orderItems;

    public Order() {}

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public String getOrderCode() { return orderCode != null ? orderCode : ""; }
    public void setOrderCode(String orderCode) { this.orderCode = orderCode; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getSalutation() { return salutation != null ? salutation : "Anh"; }
    public void setSalutation(String salutation) { this.salutation = salutation; }

    public String getCustomerName() { return customerName != null ? customerName : ""; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }

    public String getCustomerPhone() { return customerPhone != null ? customerPhone : ""; }
    public void setCustomerPhone(String customerPhone) { this.customerPhone = customerPhone; }

    public String getCustomerEmail() { return customerEmail != null ? customerEmail : ""; }
    public void setCustomerEmail(String customerEmail) { this.customerEmail = customerEmail; }

    public String getShippingAddress() { return shippingAddress != null ? shippingAddress : ""; }
    public void setShippingAddress(String shippingAddress) { this.shippingAddress = shippingAddress; }

    public String getNote() { return note != null ? note : ""; }
    public void setNote(String note) { this.note = note; }

    public String getPaymentMethod() { return paymentMethod != null ? paymentMethod : "COD"; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }

    public String getPaymentMethodDisplay() {
        String pm = getPaymentMethod().trim().toUpperCase(Locale.ROOT);
        switch (pm) {
            case "VNPAY": return "Cổng thanh toán VNPay";
            case "BANK_TRANSFER": return "Chuyển khoản qua VNPay (tiền cọc)";
            case "INSTALLMENT": return "Trả góp (Thẻ tín dụng / HD Saison)";
            case "MOMO_PAYLATER": return "Ví MoMo / Home PayLater";
            default: return "Thanh toán khi nhận hàng (COD)";
        }
    }

    public long getSubtotal() { return subtotal; }
    public void setSubtotal(long subtotal) { this.subtotal = subtotal; }

    public long getDiscountTotal() { return discountTotal; }
    public void setDiscountTotal(long discountTotal) { this.discountTotal = discountTotal; }

    public long getTotalAmount() { return totalAmount; }
    public void setTotalAmount(long totalAmount) { this.totalAmount = totalAmount; }

    public long getDepositAmount() { return Math.max(0L, depositAmount); }
    public void setDepositAmount(long depositAmount) { this.depositAmount = Math.max(0L, depositAmount); }

    public long getRemainingAmount() { return Math.max(0L, remainingAmount); }
    public void setRemainingAmount(long remainingAmount) { this.remainingAmount = Math.max(0L, remainingAmount); }

    public String getPaymentStatus() {
        return (paymentStatus != null && !paymentStatus.trim().isEmpty())
                ? paymentStatus.trim()
                : "unpaid";
    }
    public void setPaymentStatus(String paymentStatus) { this.paymentStatus = paymentStatus; }
    public boolean isPaymentReviewRequired() { return paymentReviewRequired; }
    public void setPaymentReviewRequired(boolean paymentReviewRequired) {
        this.paymentReviewRequired = paymentReviewRequired;
    }

    public String getPaymentStatusDisplay() {
        switch (getPaymentStatus().toLowerCase(Locale.ROOT)) {
            case "paid": return "Đã thanh toán 100%";
            case "deposit_paid": return "Đã thanh toán cọc";
            case "pending_vnpay": return "Chờ thanh toán VNPay";
            case "failed": return "Thanh toán thất bại";
            case "refunded": return "Đã hoàn tiền";
            case "review_required": return "Cần đối soát giao dịch VNPay";
            default: return "Chưa thanh toán";
        }
    }

    public String getPaymentAccessToken() { return paymentAccessToken != null ? paymentAccessToken : ""; }
    public void setPaymentAccessToken(String paymentAccessToken) { this.paymentAccessToken = paymentAccessToken; }

    public String getVnpayTxnRef() { return vnpayTxnRef != null ? vnpayTxnRef : ""; }
    public void setVnpayTxnRef(String vnpayTxnRef) { this.vnpayTxnRef = vnpayTxnRef; }

    public String getVnpayTransactionNo() { return vnpayTransactionNo != null ? vnpayTransactionNo : ""; }
    public void setVnpayTransactionNo(String vnpayTransactionNo) { this.vnpayTransactionNo = vnpayTransactionNo; }

    public String getPaidAt() { return paidAt != null ? paidAt : ""; }
    public void setPaidAt(String paidAt) { this.paidAt = paidAt; }

    public boolean isVnPay() {
        return PaymentRoutePolicy.usesVnPayForDeposit(getPaymentMethod())
                || "VNPAY".equalsIgnoreCase(getPaymentMethod().trim());
    }

    public boolean hasDeposit() {
        return getDepositAmount() > 0L;
    }

    public String getStatus() { return status != null ? status : "pending"; }
    public void setStatus(String status) { this.status = status; }

    public String getStatusDisplay() {
        switch (getStatus()) {
            case "confirmed": return "Đã xác nhận";
            case "shipping": return "Đang giao hàng";
            case "completed": return "Hoàn tất";
            case "cancelled": return "Đã hủy";
            default: return "Chờ xác nhận";
        }
    }

    public String getCreatedAt() { return createdAt != null ? createdAt : ""; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }

    public List<OrderItem> getOrderItems() {
        return orderItems != null ? orderItems : new ArrayList<>();
    }
    public void setOrderItems(List<OrderItem> orderItems) { this.orderItems = orderItems; }
}
