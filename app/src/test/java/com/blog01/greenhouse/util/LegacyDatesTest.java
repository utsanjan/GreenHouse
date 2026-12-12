package com.blog01.greenhouse.util;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

public class LegacyDatesTest {
    private static final ZoneId UTC = ZoneOffset.UTC;

    @Test
    public void parsesDateAndTime() {
        long expected = LocalDateTime.of(2024, 3, 16, 9, 27).toInstant(ZoneOffset.UTC).toEpochMilli();
        assertEquals(expected, LegacyDates.parse("16-March-2024", "09:27", UTC));
    }

    @Test
    public void singleDigitDayAndHour() {
        long expected = LocalDateTime.of(2022, 8, 5, 2, 55).toInstant(ZoneOffset.UTC).toEpochMilli();
        assertEquals(expected, LegacyDates.parse("5-August-2022", "2:55", UTC));
    }

    @Test
    public void missingTimeMeansMidnight() {
        long expected = LocalDateTime.of(2022, 3, 9, 0, 0).toInstant(ZoneOffset.UTC).toEpochMilli();
        assertEquals(expected, LegacyDates.parse("09-March-2022", null, UTC));
        assertEquals(expected, LegacyDates.parse("09-March-2022", "garbage", UTC));
    }

    @Test
    public void unreadableDateIsZero() {
        assertEquals(0, LegacyDates.parse(null, "09:27", UTC));
        assertEquals(0, LegacyDates.parse("", "09:27", UTC));
        assertEquals(0, LegacyDates.parse("2024-03-16", "09:27", UTC));
    }
}
