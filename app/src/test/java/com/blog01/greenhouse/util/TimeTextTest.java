package com.blog01.greenhouse.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class TimeTextTest {
    private static final long MIN = 60_000L;
    private static final long NOW = 1_800_000_000_000L;

    private static void check(long ago, TimeText.Unit unit, long amount) {
        TimeText.Span s = TimeText.span(NOW, NOW - ago);
        assertEquals(unit, s.unit);
        assertEquals(amount, s.amount);
    }

    @Test
    public void shortSpans() {
        check(10_000, TimeText.Unit.NOW, 0);
        check(-5 * MIN, TimeText.Unit.NOW, 0); // clock skew: a future time reads as now
        check(5 * MIN, TimeText.Unit.MINUTES, 5);
        check(59 * MIN, TimeText.Unit.MINUTES, 59);
        check(60 * MIN, TimeText.Unit.HOURS, 1);
        check(23 * 60 * MIN, TimeText.Unit.HOURS, 23);
        check(24 * 60 * MIN, TimeText.Unit.DAYS, 1);
        check(6 * 24 * 60 * MIN, TimeText.Unit.DAYS, 6);
    }

    @Test
    public void olderThanAWeekUsesADate() {
        assertNull(TimeText.span(NOW, NOW - 7 * 24 * 60 * MIN));
    }
}
