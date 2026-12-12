package com.blog01.greenhouse.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;

import com.blog01.greenhouse.model.AppNotification;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.ServerValue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** In-app notifications: likes, comments and friend requests addressed to a user. */
public final class NotificationRepository {
    private static final int LIMIT = 100;

    private NotificationRepository() {
    }

    /** Newest first. */
    public static LiveData<Resource<List<AppNotification>>> list(@NonNull String uid) {
        return Transformations.map(new FirebaseLiveData(
                Db.ref(Db.NOTIFICATIONS).child(uid).orderByChild("timestamp").limitToLast(LIMIT)), r -> {
            if (r.error != null) {
                return Resource.fail(r.error.getMessage());
            }
            List<AppNotification> out = new ArrayList<>();
            for (DataSnapshot c : r.snapshot.getChildren()) {
                AppNotification n = c.getValue(AppNotification.class);
                if (n != null && n.type != null && n.fromUid != null) {
                    n.key = c.getKey();
                    out.add(n);
                }
            }
            Collections.reverse(out);
            return Resource.ok(out);
        });
    }

    public static LiveData<Integer> unreadCount(@NonNull String uid) {
        return Transformations.map(list(uid), r -> {
            int n = 0;
            if (r.data != null) {
                for (AppNotification a : r.data) {
                    if (!a.read) {
                        n++;
                    }
                }
            }
            return n;
        });
    }

    public static Task<Void> markAllRead(@NonNull String uid, @NonNull List<AppNotification> items) {
        Map<String, Object> update = new HashMap<>();
        for (AppNotification n : items) {
            if (!n.read && n.key != null) {
                update.put(Db.path(n.key, "read"), true);
            }
        }
        if (update.isEmpty()) {
            return Tasks.forResult(null);
        }
        return Db.ref(Db.NOTIFICATIONS).child(uid).updateChildren(update);
    }

    public static Task<Void> clear(@NonNull String uid) {
        return Db.ref(Db.NOTIFICATIONS).child(uid).removeValue();
    }

    /** Adds the notification's fields to a multi-path update; nothing when notifying yourself. */
    static void add(@NonNull Map<String, Object> update, @NonNull String to, @NonNull String from,
                    @NonNull String type, @Nullable String postKey) {
        if (to.equals(from)) {
            return;
        }
        String key = Db.ref(Db.NOTIFICATIONS).child(to).push().getKey();
        Map<String, Object> n = new HashMap<>();
        n.put("type", type);
        n.put("fromUid", from);
        n.put("postKey", postKey);
        n.put("timestamp", ServerValue.TIMESTAMP);
        n.put("read", false);
        update.put(Db.path(Db.NOTIFICATIONS, to, key), n);
    }
}
