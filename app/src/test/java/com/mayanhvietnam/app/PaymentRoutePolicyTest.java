package com.mayanhvietnam.app;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.mayanhvietnam.app.util.PaymentRoutePolicy;
import org.junit.Test;

public class PaymentRoutePolicyTest {

    @Test
    public void onlyBankTransferUsesVnPay() {
        assertTrue(PaymentRoutePolicy.usesVnPayForDeposit("BANK_TRANSFER"));
        assertTrue(PaymentRoutePolicy.usesVnPayForDeposit(" bank_transfer "));
        assertFalse(PaymentRoutePolicy.usesVnPayForDeposit("COD"));
        assertFalse(PaymentRoutePolicy.usesVnPayForDeposit("INSTALLMENT"));
        assertFalse(PaymentRoutePolicy.usesVnPayForDeposit("MOMO_PAYLATER"));
        assertFalse(PaymentRoutePolicy.usesVnPayForDeposit("VNPAY"));
        assertFalse(PaymentRoutePolicy.usesVnPayForDeposit(null));
    }
}
