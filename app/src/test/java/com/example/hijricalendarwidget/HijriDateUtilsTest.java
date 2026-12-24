package com.example.hijricalendarwidget;

import org.junit.Test;
import static org.junit.Assert.*;

public class HijriDateUtilsTest {

    @Test
    public void testLocalizeDigitsBothDirections() {
        assertEquals("٠١٢٣٤٥٦٧٨٩", HijriDateUtils.localizeDigits("0123456789", 1));
        assertEquals("0123456789", HijriDateUtils.localizeDigits("٠١٢٣٤٥٦٧٨٩", 0));
        assertEquals("١٤٤٧ / ٥", HijriDateUtils.localizeDigits("1447 / 5", 1));
        assertNull(HijriDateUtils.localizeDigits(null, 1));
    }

    @Test
    public void testGregorianToHijriKnownDates() {
        // The local JVM has no java.time; these assertions exercise the tabulated fallback.
        assertArrayEquals(new int[] { 1448, 7, 6 }, HijriDateUtils.gregorianToHijri(2026, 12, 16));
        assertArrayEquals(new int[] { 1445, 1, 1 }, HijriDateUtils.gregorianToHijri(2023, 7, 19));
        assertArrayEquals(new int[] { 1445, 9, 1 }, HijriDateUtils.gregorianToHijri(2024, 3, 11));
    }

    @Test
    public void testHijriAdjustmentRollsOverMonthAndYear() {
        assertArrayEquals(new int[] { 1445, 9, 1 },
                HijriDateUtils.getHijriDateWithAdjustment(2024, 3, 10, 1));
        assertArrayEquals(new int[] { 1445, 1, 1 },
                HijriDateUtils.getHijriDateWithAdjustment(2023, 7, 18, 1));
        assertArrayEquals(new int[] { 1444, 12, 29 },
                HijriDateUtils.getHijriDateWithAdjustment(2023, 7, 19, -1));
    }

    @Test
    public void testHijriToGregorianTabulated() {
        assertArrayEquals(new int[] { 2026, 12, 16 },
                HijriDateUtils.hijriToGregorian(1448, 7, 6, 0));
        assertArrayEquals(new int[] { 2023, 7, 19 },
                HijriDateUtils.hijriToGregorian(1445, 1, 1, 0));
        assertArrayEquals(new int[] { 2026, 12, 16 },
                HijriDateUtils.hijriToGregorian(1448, 7, 9, 3));
        assertNull(HijriDateUtils.hijriToGregorian(1445, 8, 30, 0));
        assertNull(HijriDateUtils.hijriToGregorian(1448, 13, 1, 0));
    }

    @Test
    public void testGregorianHijriRoundTrip() {
        int[][] dates = {
                { 2026, 12, 16 }, { 2023, 7, 19 }, { 2024, 3, 11 }, { 2026, 1, 12 }
        };
        for (int[] date : dates) {
            int[] hijri = HijriDateUtils.gregorianToHijri(date[0], date[1], date[2]);
            assertArrayEquals(date,
                    HijriDateUtils.hijriToGregorian(hijri[0], hijri[1], hijri[2], 0));
        }
    }

    @Test
    public void testFormatHijriDate() {
        int[] sampleDate = { 1447, 5, 12 };
        assertEquals("12 جمادى الأولى 1447",
                HijriDateUtils.formatHijriDate(sampleDate, "ar", 0, false));
        assertEquals("Jumada I 12, 1447",
                HijriDateUtils.formatHijriDate(sampleDate, "en", 0, false));
        assertEquals("12 / 05 / 1447",
                HijriDateUtils.formatHijriDate(sampleDate, "ar", 1, true));
        assertEquals("", HijriDateUtils.formatHijriDate(new int[] { 1447, 0, 12 }, "en", 0, false));
        assertEquals("", HijriDateUtils.formatHijriDate(null, "en", 0, false));
    }
}
