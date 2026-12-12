package com.blog01.greenhouse.data;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import androidx.lifecycle.MutableLiveData;
import android.content.Context;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;

import com.blog01.greenhouse.model.ChatSummary;
import com.blog01.greenhouse.model.Message;
import com.blog01.greenhouse.util.ChatIds;
import com.google.android.gms.tasks.Task;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.ServerValue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Direct messages.
 * <ul>
 *   <li>{@code Messages/{chatId}/{key} = {from, text | image, timestamp}}</li>
 *   <li>{@code ChatSeen/{chatId}/{uid} = when uid last looked at the chat}</li>
 *   <li>{@code UserChats/{uid}/{otherUid} = {lastMessage, lastFrom, timestamp, read}}</li>
 * </ul>
 */
public final class ChatRepository {
    public static final int MAX_MESSAGE_LENGTH = 1000;
    /** Chat-list preview of a photo message. */
    public static final String PHOTO_PREVIEW = "\uD83D\uDCF7 Photo";
    /** Messages loaded at a time; scrolling to the top loads another page. */
    public static final int PAGE = 50;
    /** Messages written on this device that the server hasn't confirmed yet. */
    private static final Set<String> pendingKeys = new HashSet<>();
    private static final MutableLiveData<Set<String>> pending = new MutableLiveData<>(Collections.emptySet());

    private ChatRepository() {
    }

    /** The latest {@code limit} messages, oldest first. */
    public static LiveData<Resource<List<Message>>> messages(@NonNull String me, @NonNull String other, int limit) {
        return Transformations.map(new FirebaseLiveData(Db.ref(Db.MESSAGES).child(ChatIds.of(me, other))
                .orderByChild("timestamp").limitToLast(limit)), r -> {
            if (r.error != null) {
                return Resource.fail(r.error.getMessage());
            }
            List<Message> out = new ArrayList<>();
            for (DataSnapshot c : r.snapshot.getChildren()) {
                Message m = c.getValue(Message.class);
                if (m != null && (m.text != null || m.image != null)) {
                    m.key = c.getKey();
                    out.add(m);
                }
            }
            return Resource.ok(out);
        });
    }

    /** Conversations, most recent first. */
    public static LiveData<Resource<List<ChatSummary>>> chats(@NonNull String me) {
        return Transformations.map(new FirebaseLiveData(Db.ref(Db.USER_CHATS).child(me)), r -> {
            if (r.error != null) {
                return Resource.fail(r.error.getMessage());
            }
            List<ChatSummary> out = new ArrayList<>();
            for (DataSnapshot c : r.snapshot.getChildren()) {
                ChatSummary s = c.getValue(ChatSummary.class);
                if (s != null) {
                    s.otherUid = c.getKey();
                    out.add(s);
                }
            }
            out.sort((a, b) -> Long.compare(b.timestamp, a.timestamp));
            return Resource.ok(out);
        });
    }

    public static LiveData<Integer> unreadCount(@NonNull String me) {
        return Transformations.map(chats(me), r -> {
            int n = 0;
            if (r.data != null) {
                for (ChatSummary s : r.data) {
                    if (!s.read) {
                        n++;
                    }
                }
            }
            return n;
        });
    }

    public static Task<Void> send(@NonNull String me, @NonNull String other, @NonNull String text) {
        return send(me, other, text, null);
    }

    /** Uploads a photo, then sends it as a message. */
    public static Task<Void> sendPhoto(@NonNull Context context, @NonNull String me, @NonNull String other,
                                       @NonNull Uri photo) {
        return CloudinaryUploader.upload(context.getApplicationContext(), photo, CloudinaryUploader.FOLDER_CHATS)
                .continueWithTask(t -> send(me, other, null, Tasks2.result(t)));
    }

    private static Task<Void> send(String me, String other, @Nullable String text, @Nullable String image) {
        String chatId = ChatIds.of(me, other);
        String key = Db.ref(Db.MESSAGES).child(chatId).push().getKey();
        Map<String, Object> message = new HashMap<>();
        message.put("from", me);
        message.put("text", text);
        message.put("image", image);
        message.put("timestamp", ServerValue.TIMESTAMP);
        String preview = text != null ? text : PHOTO_PREVIEW;
        Map<String, Object> update = new HashMap<>();
        update.put(Db.path(Db.MESSAGES, chatId, key), message);
        update.put(Db.path(Db.USER_CHATS, me, other), summary(me, preview, true));
        update.put(Db.path(Db.USER_CHATS, other, me), summary(me, preview, false));
        setPending(key, true);
        // Offline, this stays pending until the connection returns (the database retries itself).
        return Db.root().updateChildren(update).addOnCompleteListener(t -> setPending(key, false));
    }

    /** Keys of your messages still on their way to the server; they show "Sending…". */
    public static LiveData<Set<String>> pending() {
        return pending;
    }

    private static void setPending(String key, boolean on) {
        synchronized (pendingKeys) {
            if (on) {
                pendingKeys.add(key);
            } else {
                pendingKeys.remove(key);
            }
            pending.postValue(Collections.unmodifiableSet(new HashSet<>(pendingKeys)));
        }
    }

    /** Records that {@code me} has seen the chat up to now, so the sender can show "Seen". */
    public static void markSeen(@NonNull String me, @NonNull String other) {
        Db.ref(Db.CHAT_SEEN).child(ChatIds.of(me, other)).child(me).setValue(ServerValue.TIMESTAMP);
    }

    /** When {@code other} last looked at the chat with {@code me}; 0 if never (or unknown). */
    public static LiveData<Long> seenBy(@NonNull String me, @NonNull String other) {
        return Transformations.map(new FirebaseLiveData(
                Db.ref(Db.CHAT_SEEN).child(ChatIds.of(me, other)).child(other)), r -> {
            Long t = r.snapshot != null ? r.snapshot.getValue(Long.class) : null;
            return t != null ? t : 0L;
        });
    }

    public static void markRead(@NonNull String me, @NonNull String other) {
        Db.ref(Db.USER_CHATS).child(me).child(other).child("read").get().addOnSuccessListener(s -> {
            if (s.exists() && !Boolean.TRUE.equals(s.getValue(Boolean.class))) {
                s.getRef().setValue(true);
            }
        });
    }

    public static Task<Void> deleteConversation(@NonNull String me, @NonNull String other) {
        return Db.ref(Db.USER_CHATS).child(me).child(other).removeValue();
    }

    private static Map<String, Object> summary(String from, String text, boolean read) {
        Map<String, Object> s = new HashMap<>();
        s.put("lastMessage", text);
        s.put("lastFrom", from);
        s.put("timestamp", ServerValue.TIMESTAMP);
        s.put("read", read);
        return s;
    }
}
