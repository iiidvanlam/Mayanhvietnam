package com.mayanhvietnam.app;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.mayanhvietnam.app.data.model.Order;
import com.mayanhvietnam.app.util.OrderShippingPolicy;
import org.junit.Test;

public class OrderShippingPolicyTest {

    @Test
    public void canShip_onlyAfterDepositOrFullPaymentIsConfirmed() {
        assertTrue(OrderShippingPolicy.canShip("deposit_paid"));
        assertTrue(OrderShippingPolicy.canShip("paid"));

        assertFalse(OrderShippingPolicy.canShip("pending_vnpay"));
        assertFalse(OrderShippingPolicy.canShip("unpaid"));
        assertFalse(OrderShippingPolicy.canShip("failed"));
        assertFalse(OrderShippingPolicy.canShip("refunded"));
        assertFalse(OrderShippingPolicy.canShip("review_required"));
        assertFalse(OrderShippingPolicy.canShip(null));
    }

    @Test
    public void canShip_isCaseInsensitiveAndIgnoresWhitespace() {
        assertTrue(OrderShippingPolicy.canShip(" DEPOSIT_PAID "));
        assertTrue(OrderShippingPolicy.canShip("Paid"));
    }

    @Test
    public void canShip_blocksOrdersRequiringReconciliationReview() {
        assertTrue(OrderShippingPolicy.canShip("deposit_paid", false));
        assertFalse(OrderShippingPolicy.canShip("deposit_paid", true));
        assertFalse(OrderShippingPolicy.canShip("paid", true));

        Order okOrder = new Order();
        okOrder.setPaymentStatus("deposit_paid");
        okOrder.setDepositAmount(1_000_000L);
        okOrder.setPaymentReviewRequired(false);
        assertTrue(OrderShippingPolicy.canShipOrder(okOrder));

        Order zeroDepositOrder = new Order();
        zeroDepositOrder.setPaymentStatus("deposit_paid");
        zeroDepositOrder.setDepositAmount(0L);
        assertFalse(OrderShippingPolicy.canShipOrder(zeroDepositOrder));

        Order duplicateReviewOrder = new Order();
        duplicateReviewOrder.setPaymentStatus("deposit_paid");
        duplicateReviewOrder.setDepositAmount(1_000_000L);
        duplicateReviewOrder.setPaymentReviewRequired(true);
        assertFalse(OrderShippingPolicy.canShipOrder(duplicateReviewOrder));

        assertFalse(OrderShippingPolicy.canShipOrder(null));
    }
}
