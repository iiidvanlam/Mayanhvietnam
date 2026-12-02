package com.mayanhvietnam.app.data.model;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;
import java.util.List;
import java.util.Map;

public class AuthModels {

    public static class AuthRequest {
        @SerializedName("email")
        public String email;

        @SerializedName("password")
        public String password;

        @SerializedName("data")
        public Map<String, String> data;

        public AuthRequest(String email, String password, Map<String, String> data) {
            this.email = email;
            this.password = password;
            this.data = data;
        }
    }

    public static class RefreshTokenRequest {
        @SerializedName("refresh_token")
        public String refreshToken;

        public RefreshTokenRequest(String refreshToken) {
            this.refreshToken = refreshToken;
        }
    }

    public static class AuthUser implements Serializable {
        @SerializedName("id")
        public String id;

        @SerializedName("email")
        public String email;
    }

    public static class AuthResponse implements Serializable {
        @SerializedName("access_token")
        public String accessToken;

        @SerializedName("refresh_token")
        public String refreshToken;

        @SerializedName("user")
        public AuthUser user;
    }

    public static class PlaceOrderItemPayload implements Serializable {
        @SerializedName("product_id")
        public long productId;

        @SerializedName("item_type")
        public String itemType;

        @SerializedName("pricing_tier")
        public String pricingTier;

        @SerializedName("used_unit_id")
        public Long usedUnitId;

        @SerializedName("variant_id")
        public Long variantId;

        @SerializedName("condition_label")
        public String conditionLabel;

        @SerializedName("gift_summary")
        public String giftSummary;

        @SerializedName("quantity")
        public int quantity;
    }

    public static class PlaceOrderRequest implements Serializable {
        @SerializedName("p_salutation")
        public String salutation;

        @SerializedName("p_customer_name")
        public String customerName;

        @SerializedName("p_customer_phone")
        public String customerPhone;

        @SerializedName("p_customer_email")
        public String customerEmail;

        @SerializedName("p_shipping_address")
        public String shippingAddress;

        @SerializedName("p_note")
        public String note;

        @SerializedName("p_payment_method")
        public String paymentMethod;

        @SerializedName("p_items")
        public List<PlaceOrderItemPayload> items;
    }

    public static class PlaceOrderResponse implements Serializable {
        @SerializedName("order_id")
        public long orderId;

        @SerializedName("order_code")
        public String orderCode;

        @SerializedName("subtotal")
        public long subtotal;

        @SerializedName("discount_total")
        public long discountTotal;

        @SerializedName("total_amount")
        public long totalAmount;

        @SerializedName("deposit_amount")
        public long depositAmount;

        @SerializedName("remaining_amount")
        public long remainingAmount;

        @SerializedName("payment_method")
        public String paymentMethod;

        @SerializedName("payment_status")
        public String paymentStatus;

        @SerializedName("vnpay_txn_ref")
        public String vnpayTxnRef;

        @SerializedName("payment_access_token")
        public String paymentAccessToken;

        @SerializedName("status")
        public String status;
    }

    public static class VnPayPaymentRequest implements Serializable {
        @SerializedName("order_code")
        public String orderCode;

        @SerializedName("payment_access_token")
        public String paymentAccessToken;

        public VnPayPaymentRequest() {}

        public VnPayPaymentRequest(String orderCode, String paymentAccessToken) {
            this.orderCode = orderCode;
            this.paymentAccessToken = paymentAccessToken;
        }
    }

    public static class CreateVnPayPaymentResponse implements Serializable {
        @SerializedName("payment_url")
        public String paymentUrl;

        @SerializedName("vnpay_txn_ref")
        public String vnpayTxnRef;
    }

    public static class VnPayPaymentStatusResponse implements Serializable {
        @SerializedName("payment_method")
        public String paymentMethod;

        @SerializedName("order_code")
        public String orderCode;

        @SerializedName("payment_status")
        public String paymentStatus;

        @SerializedName("payment_review_required")
        public boolean paymentReviewRequired;

        @SerializedName("status")
        public String status;

        @SerializedName("total_amount")
        public long totalAmount;

        @SerializedName("deposit_amount")
        public long depositAmount;

        @SerializedName("remaining_amount")
        public long remainingAmount;
    }

    public static class ManualDepositConfirmationRequest implements Serializable {
        @SerializedName("p_order_code")
        public String orderCode;
    }

    public static class ManualDepositConfirmationResponse implements Serializable {
        @SerializedName("order_code")
        public String orderCode;

        @SerializedName("payment_status")
        public String paymentStatus;

        @SerializedName("status")
        public String status;

        @SerializedName("deposit_amount")
        public long depositAmount;

        @SerializedName("remaining_amount")
        public long remainingAmount;
    }

    public static class DashboardStats implements Serializable {
        @SerializedName("total_products")
        public int totalProducts;

        @SerializedName("available_used_units")
        public int availableUsedUnits;

        @SerializedName("pending_orders")
        public int pendingOrders;

        @SerializedName("total_orders")
        public int totalOrders;

        @SerializedName("total_revenue")
        public long totalRevenue;
    }

    public static class WishlistRow implements Serializable {
        @SerializedName("user_id")
        public String userId;

        @SerializedName("product_id")
        public long productId;

        public WishlistRow() {}

        public WishlistRow(String userId, long productId) {
            this.userId = userId;
            this.productId = productId;
        }
    }
}
