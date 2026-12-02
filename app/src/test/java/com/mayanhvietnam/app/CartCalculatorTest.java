package com.mayanhvietnam.app;

import static org.junit.Assert.assertEquals;

import com.mayanhvietnam.app.data.model.CartItem;
import com.mayanhvietnam.app.util.CartCalculator;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

public class CartCalculatorTest {

    @Test
    public void calculate_emptyCart_returnsZeros() {
        CartCalculator.CartSummary summary = CartCalculator.calculate(Collections.emptyList());
        assertEquals(0, summary.totalItemsCount);
        assertEquals(0L, summary.grossSubtotal);
        assertEquals(0L, summary.totalDiscount);
        assertEquals(0L, summary.finalPayable);
    }

    @Test
    public void calculate_mixedNewAndUsedItems_computesAccurateTotalsAndLocksUsedQty() {
        CartItem newCamera = new CartItem();
        newCamera.setProductId(1L);
        newCamera.setItemType("new");
        newCamera.setPricingTier("official");
        newCamera.setUnitPrice(47_500_000L);
        newCamera.setDiscountAmount(490_000L);
        newCamera.setQuantity(2);

        CartItem usedLens = new CartItem();
        usedLens.setProductId(13L);
        usedLens.setItemType("used");
        usedLens.setUsedUnitId(8L);
        usedLens.setUnitPrice(38_500_000L);
        usedLens.setDiscountAmount(0L);
        usedLens.setQuantity(5); // Used item must lock quantity to 1

        assertEquals(1, usedLens.getQuantity());

        CartCalculator.CartSummary summary = CartCalculator.calculate(Arrays.asList(newCamera, usedLens));

        assertEquals(3, summary.totalItemsCount); // 2 new + 1 used
        assertEquals(133_500_000L, summary.grossSubtotal); // 95,000,000 + 38,500,000
        assertEquals(980_000L, summary.totalDiscount); // 490,000 * 2
        assertEquals(132_520_000L, summary.finalPayable); // 94,020,000 + 38,500,000
    }

    @Test
    public void calculate_nullListAndNullItemAndExcessDiscount_clampsSafely() {
        CartCalculator.CartSummary nullSummary = CartCalculator.calculate(null);
        assertEquals(0, nullSummary.totalItemsCount);
        assertEquals(0L, nullSummary.finalPayable);

        CartItem discounted = new CartItem();
        discounted.setProductId(2L);
        discounted.setUnitPrice(100_000L);
        discounted.setDiscountAmount(150_000L);
        discounted.setQuantity(2);

        CartCalculator.CartSummary summary = CartCalculator.calculate(Arrays.asList(null, discounted));
        assertEquals(2, summary.totalItemsCount);
        assertEquals(200_000L, summary.grossSubtotal);
        assertEquals(200_000L, summary.totalDiscount);
        assertEquals(0L, summary.finalPayable);
    }
}
