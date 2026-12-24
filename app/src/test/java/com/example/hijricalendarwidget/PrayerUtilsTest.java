package com.example.hijricalendarwidget;

import org.junit.Test;
import static org.junit.Assert.*;

public class PrayerUtilsTest {

    @Test
    public void testFormatTimeUsesTwelveHourDisplay() {
        assertEquals("2:47", PrayerUtils.formatTime("14:47", 0));
        assertEquals("2:47", PrayerUtils.formatTime("02:47", 0));
        assertEquals("12:05", PrayerUtils.formatTime("00:05", 0));
        assertEquals("١٢:٠٥", PrayerUtils.formatTime("00:05", 1));
    }

    @Test
    public void testFormatTimeRejectsInvalidInput() {
        assertEquals("--:--", PrayerUtils.formatTime("", 0));
        assertEquals("--:--", PrayerUtils.formatTime("25:00", 0));
        assertEquals("--:--", PrayerUtils.formatTime("not-a-time", 0));
        assertEquals("--:--", PrayerUtils.formatTime(null, 0));
    }
}
