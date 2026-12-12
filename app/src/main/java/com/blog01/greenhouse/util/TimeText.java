package com.blog01.greenhouse.util;

import android.content.Context;
import android.text.format.DateUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.blog01.greenhouse.R;

import java.util.Calendar;

/** Compact times: "now", "5m", "2h", "3d", then "Mar 16" (this year) or "Mar 16, 2024". */
public final class TimeText {
    /** A short span: a unit and an amount, e.g. {@code HOURS, 2}. */
    public enum Unit { NOW, MINUTES, HOURS, DAYS }

    public static final class Span {
        public final Unit unit;
        public final long amount;

        Span(Unit unit, long amount) {
            this.unit = unit;
            this.amount = amount;
        }
    }

    private TimeText() {
    }

    /** The short form for anything under a week old (future times count as now), else null. */
    @Nullable
    public static Span span(long nowMs, long thenMs) {
        long diff = Math.max(0, nowMs - thenMs);
        if (diff < DateUtils.MINUTE_IN_MILLIS) {
            return new Span(Unit.NOW, 0);
        }
        if (diff < DateUtils.HOUR_IN_MILLIS) {
            return new Span(Unit.MINUTES, diff / DateUtils.MINUTE_IN_MILLIS);
        }
        if (diff < DateUtils.DAY_IN_MILLIS) {
            return new Span(Unit.HOURS, diff / DateUtils.HOUR_IN_MILLIS);
        }
        if (diff < DateUtils.WEEK_IN_MILLIS) {
            return new Span(Unit.DAYS, diff / DateUtils.DAY_IN_MILLIS);
        }
        return null;
    }

    @NonNull
    public static CharSequence relative(@NonNull Context context, long epochMs) {
        if (epochMs <= 0) {
            return "";
        }
        long now = System.currentTimeMillis();
        Span s = span(now, epochMs);
        if (s != null) {
            switch (s.unit) {
                case NOW:
                    return context.getString(R.string.time_now);
                case MINUTES:
                    return context.getString(R.string.time_minutes, s.amount);
                case HOURS:
                    return context.getString(R.string.time_hours, s.amount);
                default:
                    return context.getString(R.string.time_days, s.amount);
            }
        }
        return date(context, epochMs, now);
    }

    /** "Today", "Yesterday", "Mar 16" or "Mar 16, 2024": for chat date labels. */
    @NonNull
    public static CharSequence day(@NonNull Context context, long epochMs) {
        if (DateUtils.isToday(epochMs)) {
            return context.getString(R.string.today);
        }
        if (DateUtils.isToday(epochMs + DateUtils.DAY_IN_MILLIS)) {
            return context.getString(R.string.yesterday);
        }
        return date(context, epochMs, System.currentTimeMillis());
    }

    /** True when both times fall on the same calendar day. */
    public static boolean sameDay(long a, long b) {
        Calendar ca = Calendar.getInstance();
        ca.setTimeInMillis(a);
        Calendar cb = Calendar.getInstance();
        cb.setTimeInMillis(b);
        return ca.get(Calendar.YEAR) == cb.get(Calendar.YEAR)
                && ca.get(Calendar.DAY_OF_YEAR) == cb.get(Calendar.DAY_OF_YEAR);
    }

    private static CharSequence date(Context context, long epochMs, long now) {
        Calendar then = Calendar.getInstance();
        then.setTimeInMillis(epochMs);
        Calendar today = Calendar.getInstance();
        today.setTimeInMillis(now);
        int flags = DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_ABBREV_MONTH;
        if (then.get(Calendar.YEAR) != today.get(Calendar.YEAR)) {
            flags |= DateUtils.FORMAT_SHOW_YEAR;
        } else {
            flags |= DateUtils.FORMAT_NO_YEAR;
        }
        return DateUtils.formatDateTime(context, epochMs, flags);
    }
}
