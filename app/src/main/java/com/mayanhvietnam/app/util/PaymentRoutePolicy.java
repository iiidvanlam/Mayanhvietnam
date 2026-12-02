package com.mayanhvietnam.app.util;

import java.util.Locale;

public final class PaymentRoutePolicy {

    private PaymentRoutePolicy() {}

    public static boolean usesVnPayForDeposit(String paymentMethod) {
        return paymentMethod != null
                && "BANK_TRANSFER".equals(paymentMethod.trim().toUpperCase(Locale.ROOT));
    }
}
