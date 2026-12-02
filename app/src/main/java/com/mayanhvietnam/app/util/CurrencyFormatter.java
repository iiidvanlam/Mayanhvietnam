package com.mayanhvietnam.app.util;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

public final class CurrencyFormatter {
    private CurrencyFormatter() {}

    public static String formatVnd(long amount) {
        if (amount <= 0) {
            return "Vui lòng gọi";
        }
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.US);
        symbols.setGroupingSeparator('.');
        DecimalFormat df = new DecimalFormat("#,###", symbols);
        return df.format(amount) + "đ";
    }

    public static String formatVndAllowZero(long amount) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.US);
        symbols.setGroupingSeparator('.');
        DecimalFormat df = new DecimalFormat("#,###", symbols);
        return df.format(Math.max(0L, amount)) + "đ";
    }

    public static int calculateDiscountPercent(long originalPrice, long finalPrice) {
        if (originalPrice <= 0 || finalPrice <= 0 || finalPrice >= originalPrice) {
            return 0;
        }
        long diff = originalPrice - finalPrice;
        return (int) Math.round((diff * 100.0) / originalPrice);
    }

    public static String formatMillionsRange(float minMillion, float maxMillion) {
        int min = Math.round(minMillion);
        int max = Math.round(maxMillion);
        if (min <= 0 && max >= 100) {
            return "Mọi mức giá (Không giới hạn)";
        }
        if (max >= 100) {
            return "Từ " + min + " triệu trở lên";
        }
        return min + " triệu - " + max + " triệu";
    }
}
