package com.blog01.greenhouse.model;

import androidx.annotation.Nullable;

import com.blog01.greenhouse.util.LegacyDates;
import com.google.firebase.database.Exclude;
import com.google.firebase.database.IgnoreExtraProperties;

import java.util.Objects;

/** A comment under {@code Posts/{postKey}/comments/{key}}. */
@IgnoreExtraProperties
public class Comment {
    public String uid;
    public String comment;
    /** Username at the time of commenting (fallback only). */
    public String username;
    public String date;
    public String time;
    public long timestamp;
    public boolean edited;

    @Exclude public String key;

    public Comment() {
    }

    @Exclude
    public long createdAt() {
        return timestamp > LegacyDates.MIN_EPOCH_MS ? timestamp : LegacyDates.parse(date, time);
    }

    @Override
    public boolean equals(@Nullable Object o) {
        if (!(o instanceof Comment)) {
            return false;
        }
        Comment c = (Comment) o;
        return timestamp == c.timestamp && edited == c.edited && Objects.equals(key, c.key)
                && Objects.equals(comment, c.comment) && Objects.equals(uid, c.uid);
    }

    @Override
    public int hashCode() {
        return Objects.hash(key, comment);
    }
}
