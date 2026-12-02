package com.mayanhvietnam.app.util;

import com.mayanhvietnam.app.data.model.Order;
import java.util.Locale;

/** Client-side preflight for the database rule that prevents unpaid or flagged orders from shipping. */
public final class OrderShippingPolicy {

    private OrderShippingPolicy() {}

    public static boolean canShip(String paymentStatus) {
        if (paymentStatus == null) return false;
        String normalized = paymentStatus.trim().toLowerCase(Locale.ROOT);
        return "deposit_paid".equals(normalized) || "paid".equals(normalized);
    }

    public static boolean canShip(String paymentStatus, boolean paymentReviewRequired) {
        return !paymentReviewRequired && canShip(paymentStatus);
    }

    public static boolean canShipOrder(Order order) {
        if (order == null) return false;
        if ("cancelled".equalsIgnoreCase(order.getStatus())) return false;
        if (order.getDepositAmount() <= 0L) return false;
        return canShip(order.getPaymentStatus(), order.isPaymentReviewRequired());
    }
}
