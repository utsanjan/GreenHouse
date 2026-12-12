package com.blog01.greenhouse.data;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;

import com.blog01.greenhouse.model.AppNotification;
import com.blog01.greenhouse.model.Comment;
import com.google.android.gms.tasks.Task;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseException;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.ServerValue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Comments under {@code Posts/{postKey}/comments}. */
public final class CommentRepository {
    private CommentRepository() {
    }

    private static DatabaseReference ref(String postKey) {
        return Db.ref(Db.POSTS).child(postKey).child(Db.COMMENTS);
    }

    /** Comments loaded at a time; "Show earlier comments" adds another page. */
    public static final int PAGE = 30;

    /**
     * The latest {@code limit} comments, oldest first like a conversation. Old comments
     * without a timestamp sort before all others, which matches their age.
     */
    public static LiveData<Resource<List<Comment>>> comments(@NonNull String postKey, int limit) {
        return Transformations.map(new FirebaseLiveData(ref(postKey).orderByChild("timestamp").limitToLast(limit)), r -> {
            if (r.error != null) {
                return Resource.fail(r.error.getMessage());
            }
            List<Comment> out = new ArrayList<>();
            for (DataSnapshot c : r.snapshot.getChildren()) {
                try {
                    Comment comment = c.getValue(Comment.class);
                    if (comment != null && comment.comment != null) {
                        comment.key = c.getKey();
                        out.add(comment);
                    }
                } catch (DatabaseException ignored) {
                    // skip malformed entries
                }
            }
            out.sort((a, b) -> Long.compare(a.createdAt(), b.createdAt()));
            return Resource.ok(out);
        });
    }

    public static Task<Void> add(@NonNull String postKey, @NonNull String postOwner, @NonNull String uid,
                                 @NonNull String username, @NonNull String text) {
        String key = ref(postKey).push().getKey();
        Map<String, Object> c = new HashMap<>();
        c.put("uid", uid);
        c.put("comment", text);
        c.put("username", username);
        c.put("timestamp", ServerValue.TIMESTAMP);
        Map<String, Object> update = new HashMap<>();
        update.put(Db.path(Db.POSTS, postKey, Db.COMMENTS, key), c);
        NotificationRepository.add(update, postOwner, uid, AppNotification.COMMENT, postKey);
        return Db.root().updateChildren(update);
    }

    public static Task<Void> edit(@NonNull String postKey, @NonNull String commentKey, @NonNull String text) {
        Map<String, Object> update = new HashMap<>();
        update.put("comment", text);
        update.put("edited", true);
        return ref(postKey).child(commentKey).updateChildren(update);
    }

    public static Task<Void> delete(@NonNull String postKey, @NonNull String commentKey) {
        return ref(postKey).child(commentKey).removeValue();
    }
}
