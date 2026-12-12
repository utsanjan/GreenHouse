package com.blog01.greenhouse.util;

import androidx.annotation.Nullable;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;

/** Reads the "16-March-2024" / "09:27" strings that older posts and comments stored. */
public final class LegacyDates {
    /** Anything below this (1 Jan 2001) is a legacy counter, not a timestamp. */
    public static final long MIN_EPOCH_MS = 978_307_200_000L;

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d-MMMM-yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("H:mm", Locale.ENGLISH);

    private LegacyDates() {
    }

    /** Returns epoch ms in the device time zone, or 0 if the date can't be read. */
    public static long parse(@Nullable String date, @Nullable String time) {
        return parse(date, time, ZoneId.systemDefault());
    }

    public static long parse(@Nullable String date, @Nullable String time, ZoneId zone) {
        if (date == null || date.trim().isEmpty()) {
            return 0;
        }
        try {
            LocalDate d = LocalDate.parse(date.trim(), DATE);
            LocalTime t = LocalTime.MIDNIGHT;
            if (time != null && !time.trim().isEmpty()) {
                try {
                    t = LocalTime.parse(time.trim(), TIME);
                } catch (DateTimeParseException ignored) {
                    // keep midnight
                }
            }
            return LocalDateTime.of(d, t).atZone(zone).toInstant().toEpochMilli();
        } catch (DateTimeParseException e) {
            return 0;
        }
    }
}
