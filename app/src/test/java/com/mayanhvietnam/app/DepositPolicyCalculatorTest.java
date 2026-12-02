package com.mayanhvietnam.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.mayanhvietnam.app.data.model.CartItem;
import com.mayanhvietnam.app.util.CartCalculator;
import com.mayanhvietnam.app.util.DepositPolicyCalculator;
import com.mayanhvietnam.app.util.DepositPolicyCalculator.DepositBreakdown;
import com.mayanhvietnam.app.util.DepositPolicyCalculator.DepositConfig;
import java.util.Collections;
import org.junit.Test;

public class DepositPolicyCalculatorTest {

    @Test
    public void calculate_zeroOrNegativeTotal_returnsAllZeros() {
        DepositBreakdown zero = DepositPolicyCalculator.calculate(0L);
        assertEquals(0L, zero.getTotalAmount());
        assertEquals(0L, zero.getDepositAmount());
        assertEquals(0L, zero.getRemainingAmount());
        assertEquals(0, zero.getRatePercent());
        assertFalse(zero.isFullPrepayment());

        DepositBreakdown negative = DepositPolicyCalculator.calculate(-250_000L);
        assertEquals(0L, negative.getTotalAmount());
        assertEquals(0L, negative.getDepositAmount());
        assertEquals(0L, negative.getRemainingAmount());
        assertEquals(0, negative.getRatePercent());
        assertFalse(negative.isFullPrepayment());
    }

    @Test
    public void calculate_below100k_requires100PercentPrepayment() {
        DepositBreakdown minPositive = DepositPolicyCalculator.calculate(1L);
        assertEquals(1L, minPositive.getDepositAmount());
        assertEquals(0L, minPositive.getRemainingAmount());
        assertEquals(100, minPositive.getRatePercent());
        assertTrue(minPositive.isFullPrepayment());

        DepositBreakdown justBelow = DepositPolicyCalculator.calculate(99_999L);
        assertEquals(99_999L, justBelow.getDepositAmount());
        assertEquals(0L, justBelow.getRemainingAmount());
        assertEquals(100, justBelow.getRatePercent());
        assertTrue(justBelow.isFullPrepayment());
    }

    @Test
    public void calculate_tier1_100kToBelow5M_applies10PercentRoundedAndClamped() {
        // 100,000 -> 10% = 10,000 -> clamped to min 100,000 (= totalAmount)
        DepositBreakdown at100k = DepositPolicyCalculator.calculate(100_000L);
        assertEquals(100_000L, at100k.getDepositAmount());
        assertEquals(0L, at100k.getRemainingAmount());
        assertEquals(10, at100k.getRatePercent());
        assertTrue(at100k.isFullPrepayment());

        // 500,000 -> 10% = 50,000 -> clamped to min 100,000
        DepositBreakdown at500k = DepositPolicyCalculator.calculate(500_000L);
        assertEquals(100_000L, at500k.getDepositAmount());
        assertEquals(400_000L, at500k.getRemainingAmount());
        assertEquals(10, at500k.getRatePercent());
        assertFalse(at500k.isFullPrepayment());

        // 1,234,000 * 10% = 123,400 -> rounds down to 123,000
        DepositBreakdown roundDown = DepositPolicyCalculator.calculate(1_234_000L);
        assertEquals(123_000L, roundDown.getDepositAmount());
        assertEquals(1_111_000L, roundDown.getRemainingAmount());
        assertEquals(10, roundDown.getRatePercent());

        // 1,235,000 * 10% = 123,500 -> half-up rounds to 124,000
        DepositBreakdown roundHalfUp = DepositPolicyCalculator.calculate(1_235_000L);
        assertEquals(124_000L, roundHalfUp.getDepositAmount());
        assertEquals(1_111_000L, roundHalfUp.getRemainingAmount());

        // 4,999,000 * 10% = 499,900 -> rounds to 500,000
        DepositBreakdown justBelow5M = DepositPolicyCalculator.calculate(4_999_000L);
        assertEquals(500_000L, justBelow5M.getDepositAmount());
        assertEquals(4_499_000L, justBelow5M.getRemainingAmount());
        assertEquals(10, justBelow5M.getRatePercent());
    }

    @Test
    public void calculate_tier2_5MToBelow30M_applies15PercentWithMin500kAndMax3M() {
        // 5,000,000 * 15% = 750,000
        DepositBreakdown at5M = DepositPolicyCalculator.calculate(5_000_000L);
        assertEquals(750_000L, at5M.getDepositAmount());
        assertEquals(4_250_000L, at5M.getRemainingAmount());
        assertEquals(15, at5M.getRatePercent());

        // 20,000,000 * 15% = 3,000,000 (hits 3M cap)
        DepositBreakdown at20M = DepositPolicyCalculator.calculate(20_000_000L);
        assertEquals(3_000_000L, at20M.getDepositAmount());
        assertEquals(17_000_000L, at20M.getRemainingAmount());
        assertEquals(15, at20M.getRatePercent());

        // 29,999,000 * 15% = 4,499,850 -> capped at 3,000,000
        DepositBreakdown justBelow30M = DepositPolicyCalculator.calculate(29_999_000L);
        assertEquals(3_000_000L, justBelow30M.getDepositAmount());
        assertEquals(26_999_000L, justBelow30M.getRemainingAmount());
        assertEquals(15, justBelow30M.getRatePercent());
    }

    @Test
    public void calculate_tier3_30MAndAbove_applies20PercentCappedAt5M() {
        // 30,000,000 * 20% = 6,000,000 -> capped at 5,000,000
        DepositBreakdown at30M = DepositPolicyCalculator.calculate(30_000_000L);
        assertEquals(5_000_000L, at30M.getDepositAmount());
        assertEquals(25_000_000L, at30M.getRemainingAmount());
        assertEquals(20, at30M.getRatePercent());

        // 168,000,000 * 20% = 33,600,000 -> capped at 5,000,000
        DepositBreakdown flagship = DepositPolicyCalculator.calculate(168_000_000L);
        assertEquals(5_000_000L, flagship.getDepositAmount());
        assertEquals(163_000_000L, flagship.getRemainingAmount());
        assertEquals(20, flagship.getRatePercent());
        assertNotNull(flagship.getPolicySummary());
        assertFalse(flagship.getPolicySummary().trim().isEmpty());
    }

    @Test
    public void calculate_customConfig_respectsCustomRatesCapsAndMinThreshold() {
        DepositConfig custom = new DepositConfig.Builder()
                .roundingUnit(1_000L)
                .fullDepositThreshold(100_000L)
                .tier2Threshold(10_000_000L)
                .tier3Threshold(50_000_000L)
                .tier1RatePercent(10).tier1MinDeposit(100_000L).tier1MaxDeposit(1_000_000L)
                .tier2RatePercent(15).tier2MinDeposit(2_000_000L).tier2MaxDeposit(4_000_000L)
                .tier3RatePercent(25).tier3MinDeposit(4_000_000L).tier3MaxDeposit(8_000_000L)
                .build();

        // 10,000,000 * 15% = 1,500,000 -> clamped up to tier2MinDeposit 2,000,000
        DepositBreakdown minClamped = DepositPolicyCalculator.calculate(10_000_000L, custom);
        assertEquals(2_000_000L, minClamped.getDepositAmount());
        assertEquals(8_000_000L, minClamped.getRemainingAmount());
        assertEquals(15, minClamped.getRatePercent());

        // 60,000,000 * 25% = 15,000,000 -> capped at 8,000,000
        DepositBreakdown maxClamped = DepositPolicyCalculator.calculate(60_000_000L, custom);
        assertEquals(8_000_000L, maxClamped.getDepositAmount());
        assertEquals(52_000_000L, maxClamped.getRemainingAmount());
        assertEquals(25, maxClamped.getRatePercent());
    }

    @Test(expected = IllegalArgumentException.class)
    public void depositConfigBuilder_invalidThresholds_throwsIllegalArgumentException() {
        new DepositConfig.Builder()
                .fullDepositThreshold(5_000_000L)
                .tier2Threshold(1_000_000L)
                .build();
    }

    @Test
    public void calculate_cartSummaryAndMaxLong_safeAndConsistent() {
        DepositBreakdown nullSummary = DepositPolicyCalculator.calculate((CartCalculator.CartSummary) null);
        assertEquals(0L, nullSummary.getDepositAmount());

        CartItem item = new CartItem();
        item.setProductId(1L);
        item.setUnitPrice(15_000_000L);
        item.setDiscountAmount(500_000L);
        item.setQuantity(1);
        CartCalculator.CartSummary summary = CartCalculator.calculate(Collections.singletonList(item));
        DepositBreakdown fromSummary = DepositPolicyCalculator.calculate(summary);
        // 14,500,000 * 15% = 2,175,000
        assertEquals(14_500_000L, fromSummary.getTotalAmount());
        assertEquals(2_175_000L, fromSummary.getDepositAmount());
        assertEquals(12_325_000L, fromSummary.getRemainingAmount());

        // BigInteger rounding must not overflow on Long.MAX_VALUE
        DepositBreakdown extreme = DepositPolicyCalculator.calculate(Long.MAX_VALUE);
        assertEquals(Long.MAX_VALUE, extreme.getDepositAmount() + extreme.getRemainingAmount());
        assertEquals(5_000_000L, extreme.getDepositAmount());
    }
}
