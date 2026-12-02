package com.mayanhvietnam.app.util;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.Locale;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class DateCountdownUtil {

    private static final String DEFAULT_COUNTDOWN_FALLBACK = "Còn lại: 5 ngày 12 giờ";
    private static final String ONGOING_LABEL = "Đang diễn ra Giờ Vàng";
    private static final String TIMEZONE_VN = "Asia/Ho_Chi_Minh";

    private static final Pattern ISO_DATETIME_PATTERN = Pattern.compile(
            "^(\\d{4})-(\\d{2})-(\\d{2})[T ](\\d{2}):(\\d{2})(?::(\\d{2})(?:[.,](\\d+))?)?(Z|[+-]\\d{2}(?::?\\d{2})?)?$"
    );
    private static final Pattern PLAIN_DATE_PATTERN = Pattern.compile("^(\\d{4})-(\\d{2})-(\\d{2})$");

    private DateCountdownUtil() {}

    public static String formatRemainingCountdown(String isoTimestamptz) {
        return formatRemainingCountdown(isoTimestamptz, System.currentTimeMillis());
    }

    public static String formatRemainingCountdown(String isoTimestamptz, long nowMillis) {
        Long targetMs = parseIsoTimestampMillis(isoTimestamptz);
        if (targetMs == null) {
            return DEFAULT_COUNTDOWN_FALLBACK;
        }
        long diffMs = targetMs - nowMillis;
        if (diffMs <= 0L) {
            return ONGOING_LABEL;
        }
        long totalHours = diffMs / (1000L * 60L * 60L);
        if (totalHours == 0L) {
            long totalMinutes = Math.max(1L, diffMs / (1000L * 60L));
            return "Còn lại: " + totalMinutes + " phút";
        }
        long days = totalHours / 24L;
        long hours = totalHours % 24L;
        return "Còn lại: " + days + " ngày " + hours + " giờ";
    }

    public static boolean isFutureTimestamp(String isoTimestamptz) {
        return isFutureTimestamp(isoTimestamptz, System.currentTimeMillis());
    }

    public static boolean isFutureTimestamp(String isoTimestamptz, long nowMillis) {
        Long targetMs = parseIsoTimestampMillis(isoTimestamptz);
        return targetMs != null && targetMs > nowMillis;
    }

    public static Long parseIsoTimestampMillis(String isoTimestamptz) {
        if (isoTimestamptz == null || isoTimestamptz.trim().isEmpty()) {
            return null;
        }
        Matcher matcher = ISO_DATETIME_PATTERN.matcher(isoTimestamptz.trim());
        if (!matcher.matches()) {
            return null;
        }
        try {
            int year = Integer.parseInt(matcher.group(1));
            int month = Integer.parseInt(matcher.group(2));
            int day = Integer.parseInt(matcher.group(3));
            int hour = Integer.parseInt(matcher.group(4));
            int minute = Integer.parseInt(matcher.group(5));
            String secStr = matcher.group(6);
            int second = secStr != null ? Integer.parseInt(secStr) : 0;

            String fracStr = matcher.group(7);
            int millis = 0;
            if (fracStr != null && !fracStr.isEmpty()) {
                String padded = (fracStr + "000").substring(0, 3);
                millis = Integer.parseInt(padded);
            }

            long offsetMillis = 0L;
            String tz = matcher.group(8);
            if (tz != null && !"Z".equalsIgnoreCase(tz)) {
                int sign = tz.charAt(0) == '-' ? -1 : 1;
                String digits = tz.substring(1).replace(":", "");
                int offHours = Integer.parseInt(digits.substring(0, 2));
                int offMinutes = digits.length() >= 4 ? Integer.parseInt(digits.substring(2, 4)) : 0;
                if (offHours > 23 || offMinutes > 59) {
                    return null;
                }
                offsetMillis = sign * ((offHours * 60L + offMinutes) * 60_000L);
            }

            GregorianCalendar cal = new GregorianCalendar(TimeZone.getTimeZone("UTC"), Locale.US);
            cal.setLenient(false);
            cal.clear();
            cal.set(year, month - 1, day, hour, minute, second);
            cal.set(Calendar.MILLISECOND, millis);
            return cal.getTimeInMillis() - offsetMillis;
        } catch (RuntimeException e) {
            return null;
        }
    }

    public static String formatVietnameseDate(String isoTimestamptz) {
        if (isoTimestamptz == null || isoTimestamptz.trim().isEmpty()) {
            return "";
        }
        String trimmed = isoTimestamptz.trim();
        Long parsedMs = parseIsoTimestampMillis(trimmed);
        if (parsedMs != null) {
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.US);
            sdf.setTimeZone(TimeZone.getTimeZone(TIMEZONE_VN));
            return sdf.format(new Date(parsedMs));
        }

        Matcher plainMatcher = PLAIN_DATE_PATTERN.matcher(trimmed);
        if (plainMatcher.matches()) {
            return plainMatcher.group(3) + "/" + plainMatcher.group(2) + "/" + plainMatcher.group(1);
        }
        if (trimmed.length() >= 10) {
            String ymd = trimmed.substring(0, 10);
            String[] parts = ymd.split("-");
            if (parts.length == 3) {
                return parts[2] + "/" + parts[1] + "/" + parts[0];
            }
            return ymd;
        }
        return "";
    }
}
