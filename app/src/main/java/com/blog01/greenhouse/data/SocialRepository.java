package com.blog01.greenhouse.data;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.Transformations;

import com.blog01.greenhouse.model.AppNotification;
import com.google.android.gms.tasks.Task;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.ServerValue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Friends, friend requests, blocking and reports.
 * <ul>
 *   <li>{@code Friends/{uid}/{friendUid} = {date}} on both sides</li>
 *   <li>{@code FriendRequests/{toUid}/{fromUid} = {timestamp}}</li>
 *   <li>{@code Blocks/{uid}/{blockedUid} = true}</li>
 * </ul>
 */
public final class SocialRepository {

    public enum Relation { SELF, NONE, FRIENDS, REQUEST_SENT, REQUEST_RECEIVED, BLOCKED }

    /** Older app versions also stored a "sent" copy under the sender. */
    private static final String LEGACY_TYPE = "request_type";

    private SocialRepository() {
    }

    private static LiveData<Set<String>> keys(String root, String uid) {
        return Transformations.map(new FirebaseLiveData(Db.ref(root).child(uid)), r -> {
            Set<String> out = new HashSet<>();
            if (r.snapshot != null) {
                for (DataSnapshot c : r.snapshot.getChildren()) {
                    if (!"sent".equals(c.child(LEGACY_TYPE).getValue(String.class))) {
                        out.add(c.getKey());
                    }
                }
            }
            return out;
        });
    }

    public static LiveData<Set<String>> friends(@NonNull String uid) {
        return keys(Db.FRIENDS, uid);
    }

    public static LiveData<Set<String>> incomingRequests(@NonNull String uid) {
        return keys(Db.FRIEND_REQUESTS, uid);
    }

    public static LiveData<Set<String>> blocked(@NonNull String uid) {
        return keys(Db.BLOCKS, uid);
    }

    /** How {@code me} relates to {@code other}, kept up to date. */
    public static LiveData<Relation> relation(@NonNull String me, @NonNull String other) {
        MediatorLiveData<Relation> out = new MediatorLiveData<>();
        if (me.equals(other)) {
            out.setValue(Relation.SELF);
            return out;
        }
        boolean[] state = new boolean[4]; // friends, sent, received, blocked
        boolean[] loaded = new boolean[4];
        Runnable emit = () -> {
            for (boolean b : loaded) {
                if (!b) {
                    return;
                }
            }
            if (state[3]) {
                out.setValue(Relation.BLOCKED);
            } else if (state[0]) {
                out.setValue(Relation.FRIENDS);
            } else if (state[2]) {
                out.setValue(Relation.REQUEST_RECEIVED);
            } else if (state[1]) {
                out.setValue(Relation.REQUEST_SENT);
            } else {
                out.setValue(Relation.NONE);
            }
        };
        String[][] paths = {
                {Db.FRIENDS, me, other},
                {Db.FRIEND_REQUESTS, other, me},
                {Db.FRIEND_REQUESTS, me, other},
                {Db.BLOCKS, me, other},
        };
        for (int i = 0; i < paths.length; i++) {
            final int index = i;
            out.addSource(new FirebaseLiveData(Db.ref(Db.path(paths[i]))), r -> {
                boolean exists = r.snapshot != null && r.snapshot.exists();
                if (index == 2 && exists) {
                    exists = !"sent".equals(r.snapshot.child(LEGACY_TYPE).getValue(String.class));
                }
                state[index] = exists;
                loaded[index] = true;
                emit.run();
            });
        }
        return out;
    }

    public static Task<Void> sendRequest(@NonNull String me, @NonNull String other) {
        Map<String, Object> update = new HashMap<>();
        Map<String, Object> request = new HashMap<>();
        request.put("timestamp", ServerValue.TIMESTAMP);
        update.put(Db.path(Db.FRIEND_REQUESTS, other, me), request);
        NotificationRepository.add(update, other, me, AppNotification.FRIEND_REQUEST, null);
        return Db.root().updateChildren(update);
    }

    public static Task<Void> cancelRequest(@NonNull String me, @NonNull String other) {
        return Db.root().updateChildren(clearRequests(me, other));
    }

    public static Task<Void> decline(@NonNull String me, @NonNull String other) {
        return Db.root().updateChildren(clearRequests(me, other));
    }

    public static Task<Void> accept(@NonNull String me, @NonNull String other) {
        Map<String, Object> update = clearRequests(me, other);
        Map<String, Object> since = new HashMap<>();
        since.put("date", ServerValue.TIMESTAMP);
        update.put(Db.path(Db.FRIENDS, me, other), since);
        update.put(Db.path(Db.FRIENDS, other, me), since);
        NotificationRepository.add(update, other, me, AppNotification.FRIEND_ACCEPT, null);
        return Db.root().updateChildren(update);
    }

    public static Task<Void> unfriend(@NonNull String me, @NonNull String other) {
        Map<String, Object> update = new HashMap<>();
        update.put(Db.path(Db.FRIENDS, me, other), null);
        update.put(Db.path(Db.FRIENDS, other, me), null);
        return Db.root().updateChildren(update);
    }

    /** Blocking also ends any friendship and pending request. */
    public static Task<Void> block(@NonNull String me, @NonNull String other) {
        Map<String, Object> update = clearRequests(me, other);
        update.put(Db.path(Db.FRIENDS, me, other), null);
        update.put(Db.path(Db.FRIENDS, other, me), null);
        update.put(Db.path(Db.BLOCKS, me, other), true);
        return Db.root().updateChildren(update);
    }

    public static Task<Void> unblock(@NonNull String me, @NonNull String other) {
        return Db.ref(Db.BLOCKS).child(me).child(other).removeValue();
    }

    /** Files a report for moderators to review in the Firebase console. */
    public static Task<Void> report(@NonNull String me, @NonNull String targetUid, String postKey,
                                    @NonNull String reason) {
        Map<String, Object> report = new HashMap<>();
        report.put("from", me);
        report.put("targetUid", targetUid);
        report.put("postKey", postKey);
        report.put("reason", reason);
        report.put("timestamp", ServerValue.TIMESTAMP);
        return Db.ref(Db.REPORTS).push().setValue(report);
    }

    private static Map<String, Object> clearRequests(String me, String other) {
        Map<String, Object> update = new HashMap<>();
        update.put(Db.path(Db.FRIEND_REQUESTS, me, other), null);
        update.put(Db.path(Db.FRIEND_REQUESTS, other, me), null);
        return update;
    }

    public static List<String> sorted(Set<String> ids) {
        List<String> out = new ArrayList<>(ids);
        out.sort(String::compareTo);
        return out;
    }
}
