package com.mayanhvietnam.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.mayanhvietnam.app.util.DateCountdownUtil;
import org.junit.Test;

public class DateCountdownUtilTest {

    @Test
    public void parseIsoTimestampMillis_equivalentOffsets_produceIdenticalEpochMillis() {
        Long utc = DateCountdownUtil.parseIsoTimestampMillis("2026-11-26T10:00:00Z");
        Long plus07Colon = DateCountdownUtil.parseIsoTimestampMillis("2026-11-26T17:00:00+07:00");
        Long plus07NoColon = DateCountdownUtil.parseIsoTimestampMillis("2026-11-26T17:00:00+0700");
        Long plus07Short = DateCountdownUtil.parseIsoTimestampMillis("2026-11-26T17:00:00+07");
        Long minus05 = DateCountdownUtil.parseIsoTimestampMillis("2026-11-26T05:00:00-05:00");
        Long spaceSep = DateCountdownUtil.parseIsoTimestampMillis("2026-11-26 17:00:00+07:00");

        assertNotNull(utc);
        assertEquals(utc, plus07Colon);
        assertEquals(utc, plus07NoColon);
        assertEquals(utc, plus07Short);
        assertEquals(utc, minus05);
        assertEquals(utc, spaceSep);
    }

    @Test
    public void parseIsoTimestampMillis_fractionalSecondsAndInvalidDates_handledAccurately() {
        Long halfSecond = DateCountdownUtil.parseIsoTimestampMillis("2026-11-26T10:00:00.5Z");
        Long sixDigits = DateCountdownUtil.parseIsoTimestampMillis("2026-11-26T10:00:00.123456+00:00");
        Long base = DateCountdownUtil.parseIsoTimestampMillis("2026-11-26T10:00:00Z");

        assertNotNull(base);
        assertNotNull(halfSecond);
        assertNotNull(sixDigits);
        assertEquals(500L, halfSecond - base);
        assertEquals(123L, sixDigits - base);

        // Invalid calendar date or malformed string returns null
        assertNull(DateCountdownUtil.parseIsoTimestampMillis("2026-02-30T10:00:00Z"));
        assertNull(DateCountdownUtil.parseIsoTimestampMillis("not-a-date"));
        assertNull(DateCountdownUtil.parseIsoTimestampMillis(""));
        assertNull(DateCountdownUtil.parseIsoTimestampMillis(null));
    }

    @Test
    public void formatRemainingCountdown_deterministicOffsetsAndExpiredAndInvalid() {
        Long now = DateCountdownUtil.parseIsoTimestampMillis("2026-11-26T10:00:00Z");
        assertNotNull(now);

        // Target is 2 days and 5 hours after now, written in +07:00
        String futurePlus07 = "2026-11-28T22:00:00+07:00";
        assertEquals("Còn lại: 2 ngày 5 giờ",
                DateCountdownUtil.formatRemainingCountdown(futurePlus07, now));

        // Exact same instant or past returns ongoing
        assertEquals("Đang diễn ra Giờ Vàng",
                DateCountdownUtil.formatRemainingCountdown("2026-11-26T17:00:00+07:00", now));
        assertEquals("Đang diễn ra Giờ Vàng",
                DateCountdownUtil.formatRemainingCountdown("2026-11-26T09:59:59Z", now));

        // Null/invalid falls back gracefully
        assertEquals("Còn lại: 5 ngày 12 giờ",
                DateCountdownUtil.formatRemainingCountdown(null, now));
        assertEquals("Còn lại: 5 ngày 12 giờ",
                DateCountdownUtil.formatRemainingCountdown("2026-02-30T10:00:00Z", now));
    }

    @Test
    public void formatVietnameseDate_convertsUtcTimestampsToVietnamTimeAndSupportsPlainDates() {
        // 2026-11-26T20:00:00+00:00 is 2026-11-27 03:00:00 in Asia/Ho_Chi_Minh (+07:00)
        assertEquals("27/11/2026", DateCountdownUtil.formatVietnameseDate("2026-11-26T20:00:00+00:00"));
        assertEquals("26/11/2026", DateCountdownUtil.formatVietnameseDate("2026-11-26T15:00:00+07:00"));
        assertEquals("05/12/2026", DateCountdownUtil.formatVietnameseDate("2026-12-05"));
        assertEquals("", DateCountdownUtil.formatVietnameseDate(""));
        assertEquals("", DateCountdownUtil.formatVietnameseDate(null));
    }

    @Test
    public void subHourCountdownAndFutureTimestampCheck_behaveAccurately() {
        Long now = DateCountdownUtil.parseIsoTimestampMillis("2026-11-26T10:00:00Z");
        assertNotNull(now);

        assertEquals("Còn lại: 25 phút",
                DateCountdownUtil.formatRemainingCountdown("2026-11-26T10:25:30Z", now));
        assertEquals("Còn lại: 1 phút",
                DateCountdownUtil.formatRemainingCountdown("2026-11-26T10:00:05Z", now));

        assertTrue(DateCountdownUtil.isFutureTimestamp("2026-11-26T10:00:01Z", now));
        assertFalse(DateCountdownUtil.isFutureTimestamp("2026-11-26T10:00:00Z", now));
        assertFalse(DateCountdownUtil.isFutureTimestamp("2026-11-26T09:59:59Z", now));
        assertFalse(DateCountdownUtil.isFutureTimestamp(null, now));
    }
}
