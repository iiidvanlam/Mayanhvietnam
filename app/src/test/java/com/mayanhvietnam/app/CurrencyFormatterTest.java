package com.mayanhvietnam.app;

import static org.junit.Assert.assertEquals;

import com.mayanhvietnam.app.util.CurrencyFormatter;
import org.junit.Test;

public class CurrencyFormatterTest {

    @Test
    public void formatVnd_positiveAmount_formatsWithDotsAndSuffix() {
        assertEquals("47.010.000đ", CurrencyFormatter.formatVnd(47_010_000L));
        assertEquals("690.000đ", CurrencyFormatter.formatVnd(690_000L));
        assertEquals("168.000.000đ", CurrencyFormatter.formatVnd(168_000_000L));
    }

    @Test
    public void formatVnd_zeroOrNegative_returnsCallPrompt() {
        assertEquals("Vui lòng gọi", CurrencyFormatter.formatVnd(0L));
        assertEquals("Vui lòng gọi", CurrencyFormatter.formatVnd(-500_000L));
    }

    @Test
    public void formatVndAllowZero_zeroAmount_returnsZeroDong() {
        assertEquals("0đ", CurrencyFormatter.formatVndAllowZero(0L));
        assertEquals("0đ", CurrencyFormatter.formatVndAllowZero(-100L));
        assertEquals("1.000.000đ", CurrencyFormatter.formatVndAllowZero(1_000_000L));
    }

    @Test
    public void calculateDiscountPercent_validAndEdgeCases() {
        assertEquals(10, CurrencyFormatter.calculateDiscountPercent(50_000_000L, 45_000_000L));
        assertEquals(0, CurrencyFormatter.calculateDiscountPercent(0L, 45_000_000L));
        assertEquals(0, CurrencyFormatter.calculateDiscountPercent(45_000_000L, 45_000_000L));
        assertEquals(0, CurrencyFormatter.calculateDiscountPercent(45_000_000L, 50_000_000L));
    }

    @Test
    public void formatMillionsRange_handlesFullAndBoundedRanges() {
        assertEquals("Mọi mức giá (Không giới hạn)", CurrencyFormatter.formatMillionsRange(0f, 100f));
        assertEquals("Từ 20 triệu trở lên", CurrencyFormatter.formatMillionsRange(20f, 100f));
        assertEquals("15 triệu - 50 triệu", CurrencyFormatter.formatMillionsRange(15f, 50f));
    }
}
