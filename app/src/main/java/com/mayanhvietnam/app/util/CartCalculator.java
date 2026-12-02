package com.mayanhvietnam.app.util;

import com.mayanhvietnam.app.data.model.CartItem;
import java.util.List;

public final class CartCalculator {

    public static class CartSummary {
        public final int totalItemsCount;
        public final long grossSubtotal;
        public final long totalDiscount;
        public final long finalPayable;

        public CartSummary(int totalItemsCount, long grossSubtotal, long totalDiscount, long finalPayable) {
            this.totalItemsCount = totalItemsCount;
            this.grossSubtotal = grossSubtotal;
            this.totalDiscount = totalDiscount;
            this.finalPayable = finalPayable;
        }
    }

    private CartCalculator() {}

    public static CartSummary calculate(List<CartItem> items) {
        if (items == null || items.isEmpty()) {
            return new CartSummary(0, 0L, 0L, 0L);
        }
        int count = 0;
        long gross = 0L;
        long discount = 0L;
        long payable = 0L;

        for (CartItem item : items) {
            if (item == null) continue;
            int qty = item.getQuantity();
            long unitPrice = Math.max(0L, item.getUnitPrice());
            long clampedDiscount = Math.min(unitPrice, Math.max(0L, item.getDiscountAmount()));
            count += qty;
            gross += unitPrice * qty;
            discount += clampedDiscount * qty;
            payable += item.getLineTotal();
        }
        return new CartSummary(count, gross, discount, payable);
    }
}
