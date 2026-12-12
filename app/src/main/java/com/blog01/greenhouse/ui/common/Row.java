package com.blog01.greenhouse.ui.common;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.blog01.greenhouse.model.User;

import java.util.Objects;

/** One line of a people list: a person, a conversation or a notification. */
public final class Row {
    /** Stable id: a user id, chat partner or notification key. */
    @NonNull public final String id;
    @Nullable public final User user;
    @NonNull public final CharSequence title;
    @Nullable public final CharSequence subtitle;
    @Nullable public final CharSequence meta;
    public final boolean unread;
    @Nullable public final CharSequence action;
    @Nullable public final CharSequence action2;
    /** Whatever the screen needs back on a click. */
    @Nullable public final Object payload;

    public Row(@NonNull String id, @Nullable User user, @NonNull CharSequence title, @Nullable CharSequence subtitle,
               @Nullable CharSequence meta, boolean unread, @Nullable CharSequence action,
               @Nullable CharSequence action2, @Nullable Object payload) {
        this.id = id;
        this.user = user;
        this.title = title;
        this.subtitle = subtitle;
        this.meta = meta;
        this.unread = unread;
        this.action = action;
        this.action2 = action2;
        this.payload = payload;
    }

    public static Row person(@NonNull String uid, @Nullable User user, @NonNull CharSequence fallbackName) {
        String name = user != null && !user.displayName().isEmpty() ? user.displayName() : fallbackName.toString();
        String status = user != null ? User.clean(user.status) : null;
        String handle = user != null ? User.clean(user.username) : null;
        String subtitle = status != null ? status : handle != null ? "@" + handle : null;
        return new Row(uid, user, name, subtitle, null, false, null, null, null);
    }

    public Row withActions(@Nullable CharSequence action, @Nullable CharSequence action2) {
        return new Row(id, user, title, subtitle, meta, unread, action, action2, payload);
    }

    @Override
    public boolean equals(@Nullable Object o) {
        if (!(o instanceof Row)) {
            return false;
        }
        Row r = (Row) o;
        return unread == r.unread && id.equals(r.id) && Objects.equals(user, r.user)
                && title.toString().equals(r.title.toString())
                && Objects.equals(str(subtitle), str(r.subtitle)) && Objects.equals(str(meta), str(r.meta))
                && Objects.equals(str(action), str(r.action)) && Objects.equals(str(action2), str(r.action2));
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Nullable
    private static String str(@Nullable CharSequence c) {
        return c == null ? null : c.toString();
    }
}
