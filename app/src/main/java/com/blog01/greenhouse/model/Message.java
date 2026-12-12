package com.blog01.greenhouse.model;

import androidx.annotation.Nullable;

import com.google.firebase.database.Exclude;
import com.google.firebase.database.IgnoreExtraProperties;

import java.util.Objects;

/** A chat message under {@code Messages/{chatId}/{key}}. */
@IgnoreExtraProperties
public class Message {
    public String from;
    public String text;
    /** Photo URL of a picture message (then text may be null). */
    public String image;
    public long timestamp;

    @Exclude public String key;

    public Message() {
    }

    @Override
    public boolean equals(@Nullable Object o) {
        if (!(o instanceof Message)) {
            return false;
        }
        Message m = (Message) o;
        return timestamp == m.timestamp && Objects.equals(key, m.key) && Objects.equals(text, m.text)
                && Objects.equals(image, m.image);
    }

    @Override
    public int hashCode() {
        return Objects.hash(key);
    }
}
