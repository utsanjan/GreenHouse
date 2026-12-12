package com.blog01.greenhouse.model;

import androidx.annotation.Nullable;

import com.google.firebase.database.Exclude;
import com.google.firebase.database.IgnoreExtraProperties;

import java.util.Objects;

/** A conversation entry under {@code UserChats/{uid}/{otherUid}}. */
@IgnoreExtraProperties
public class ChatSummary {
    public String lastMessage;
    public String lastFrom;
    public long timestamp;
    public boolean read;

    @Exclude public String otherUid;

    public ChatSummary() {
    }

    @Override
    public boolean equals(@Nullable Object o) {
        if (!(o instanceof ChatSummary)) {
            return false;
        }
        ChatSummary c = (ChatSummary) o;
        return timestamp == c.timestamp && read == c.read && Objects.equals(otherUid, c.otherUid)
                && Objects.equals(lastMessage, c.lastMessage);
    }

    @Override
    public int hashCode() {
        return Objects.hash(otherUid, timestamp);
    }
}
