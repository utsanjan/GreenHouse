package com.blog01.greenhouse.model;

import androidx.annotation.Nullable;

import com.google.firebase.database.Exclude;
import com.google.firebase.database.IgnoreExtraProperties;

import java.util.Objects;

/** An in-app notification under {@code Notifications/{uid}/{key}}. */
@IgnoreExtraProperties
public class AppNotification {
    public static final String LIKE = "like";
    public static final String COMMENT = "comment";
    public static final String FRIEND_REQUEST = "friend_request";
    public static final String FRIEND_ACCEPT = "friend_accept";

    public String type;
    public String fromUid;
    public String postKey;
    public long timestamp;
    public boolean read;

    @Exclude public String key;

    public AppNotification() {
    }

    @Override
    public boolean equals(@Nullable Object o) {
        if (!(o instanceof AppNotification)) {
            return false;
        }
        AppNotification n = (AppNotification) o;
        return timestamp == n.timestamp && read == n.read && Objects.equals(key, n.key);
    }

    @Override
    public int hashCode() {
        return Objects.hash(key);
    }
}
