package com.blog01.greenhouse.data;

import androidx.lifecycle.MediatorLiveData;
import android.content.Context;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;

import com.blog01.greenhouse.util.Hashtags;
import com.blog01.greenhouse.model.AppNotification;
import com.blog01.greenhouse.model.Post;
import com.blog01.greenhouse.model.User;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseException;
import com.google.firebase.database.Query;
import com.google.firebase.database.ServerValue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Posts and likes. */
public final class PostRepository {
    public static final int MAX_IMAGES = 4;
    /** Posts loaded per page of the home feed. */
    public static final int PAGE_SIZE = 20;
    /** Posts shown on a #hashtag page. */
    private static final int TAG_PAGE = 50;

    /** Reports overall progress of a multi-image post from 0 to 1. */
    public interface Progress {
        void onProgress(float fraction);
    }

    private PostRepository() {
    }

    @Nullable
    public static Post fromSnapshot(@NonNull DataSnapshot s) {
        try {
            Post p = s.getValue(Post.class);
            if (p == null) {
                return null;
            }
            p.key = s.getKey();
            p.commentCount = s.child(Db.COMMENTS).getChildrenCount();
            return p;
        } catch (DatabaseException e) {
            return null; // malformed entry: skip it rather than crash the feed
        }
    }

    private static LiveData<Resource<List<Post>>> list(Query query) {
        return Transformations.map(new FirebaseLiveData(query), PostRepository::parse);
    }

    private static Resource<List<Post>> parse(FirebaseLiveData.Result r) {
        if (r.error != null) {
            return Resource.fail(r.error.getMessage());
        }
        List<Post> out = new ArrayList<>();
        for (DataSnapshot c : r.snapshot.getChildren()) {
            Post p = fromSnapshot(c);
            if (p != null && p.uid != null) {
                out.add(p);
            }
        }
        // Older posts store a running number, newer ones a timestamp: sort by real time.
        out.sort((a, b) -> Long.compare(b.createdAt(), a.createdAt()));
        return Resource.ok(out);
    }

    /**
     * The home feed, newest first, a page at a time. It stays live: new posts, edits and
     * deletions show up without a refresh. {@link #loadMore} widens it by one page.
     */
    public static final class Feed {
        private final MutableLiveData<Integer> limit = new MutableLiveData<>(PAGE_SIZE);
        private int loadedLimit;
        private long loadedCount;
        public final LiveData<Resource<List<Post>>> posts = Transformations.switchMap(limit, n ->
                Transformations.map(new FirebaseLiveData(query(n)), r -> {
                    loadedLimit = n;
                    loadedCount = r.snapshot != null ? r.snapshot.getChildrenCount() : 0;
                    return parse(r);
                }));

        private static Query query(int n) {
            return Db.ref(Db.POSTS).orderByChild(Db.COUNTER).limitToLast(n);
        }

        /** Asks for the next page, unless one is already on its way or there are no more. */
        public void loadMore() {
            int n = limit.getValue() != null ? limit.getValue() : PAGE_SIZE;
            boolean pageArrived = loadedLimit == n;
            boolean full = loadedCount >= n;
            if (pageArrived && full) {
                limit.setValue(n + PAGE_SIZE);
            }
        }

        /** Re-reads what's loaded from the server (pull to refresh). */
        public Task<DataSnapshot> refresh() {
            int n = limit.getValue() != null ? limit.getValue() : PAGE_SIZE;
            return query(n).get();
        }
    }

    public static Feed feed() {
        return new Feed();
    }

    public static LiveData<Resource<List<Post>>> byUser(@NonNull String uid) {
        return list(Db.ref(Db.POSTS).orderByChild(Db.UID).equalTo(uid));
    }

    /** One post; the value is null once it's deleted. */
    public static LiveData<Resource<Post>> post(@NonNull String key) {
        return Transformations.map(new FirebaseLiveData(Db.ref(Db.POSTS).child(key)), r -> {
            if (r.error != null) {
                return Resource.fail(r.error.getMessage());
            }
            return Resource.ok(r.snapshot.exists() ? fromSnapshot(r.snapshot) : null);
        });
    }

    /** Who liked which post (post key → user ids), loaded only for the posts on screen. */
    public static final class Likes extends KeyedLiveData<Set<String>> {
        Likes() {
            super(Db.ref(Db.LIKES), s -> {
                Set<String> users = new HashSet<>();
                for (DataSnapshot u : s.getChildren()) {
                    users.add(u.getKey());
                }
                return users;
            });
        }
    }

    public static Likes likes() {
        return new Likes();
    }

    public static LiveData<List<String>> likers(@NonNull String postKey) {
        return Transformations.map(new FirebaseLiveData(Db.ref(Db.LIKES).child(postKey)), r -> {
            List<String> out = new ArrayList<>();
            if (r.snapshot != null) {
                for (DataSnapshot u : r.snapshot.getChildren()) {
                    out.add(u.getKey());
                }
            }
            return out;
        });
    }

    public static Task<Void> setLiked(@NonNull Post post, @NonNull String uid, boolean liked) {
        Map<String, Object> update = new HashMap<>();
        update.put(Db.path(Db.LIKES, post.key, uid), liked ? true : null);
        if (liked) {
            NotificationRepository.add(update, post.uid, uid, AppNotification.LIKE, post.key);
        }
        return Db.root().updateChildren(update);
    }

    /**
     * Uploads the images one by one, then writes the post. The author's name
     * and picture are copied only as a fallback for screens that can't load the profile.
     */
    public static Task<String> create(@NonNull Context context, @NonNull String uid, @Nullable User author,
                                      @NonNull String text, @NonNull List<Uri> images,
                                      @Nullable Progress progress) {
        Context app = context.getApplicationContext();
        List<String> urls = new ArrayList<>();
        Task<Void> chain = Tasks.forResult(null);
        int total = images.size();
        for (int i = 0; i < total; i++) {
            final int index = i;
            Uri image = images.get(i);
            chain = chain.continueWithTask(t -> {
                Tasks2.result(t);
                return CloudinaryUploader.upload(app, image, CloudinaryUploader.FOLDER_POSTS, f -> {
                    if (progress != null) {
                        progress.onProgress((index + f) / total);
                    }
                });
            }).continueWith(t -> {
                urls.add(Tasks2.result(t));
                return null;
            });
        }
        return chain.continueWithTask(t -> {
            Tasks2.result(t);
            String key = Db.ref(Db.POSTS).push().getKey();
            Map<String, Object> post = new HashMap<>();
            post.put(Db.UID, uid);
            post.put(Db.DESCRIPTION, text);
            if (!urls.isEmpty()) {
                post.put("postimages", urls);
            }
            if (author != null) {
                post.put(Db.FULLNAME, author.fullname);
                post.put(Db.PROFILE_IMAGE, author.profileimage);
            }
            post.put(Db.COUNTER, ServerValue.TIMESTAMP);
            Map<String, Object> update = new HashMap<>();
            update.put(Db.path(Db.POSTS, key), post);
            for (String tag : Hashtags.tags(text)) {
                update.put(Db.path(Db.TAGS, tag, key), ServerValue.TIMESTAMP);
            }
            return Db.root().updateChildren(update).continueWith(w -> {
                Tasks2.result(w);
                return key;
            });
        });
    }

    /** Saves new text and moves the post between #hashtag pages to match. */
    public static Task<Void> edit(@NonNull Post post, @NonNull String text) {
        Map<String, Object> update = new HashMap<>();
        update.put(Db.path(Db.POSTS, post.key, Db.DESCRIPTION), text);
        update.put(Db.path(Db.POSTS, post.key, "edited"), true);
        Set<String> before = Hashtags.tags(post.description);
        Set<String> after = Hashtags.tags(text);
        for (String tag : before) {
            if (!after.contains(tag)) {
                update.put(Db.path(Db.TAGS, tag, post.key), null);
            }
        }
        for (String tag : after) {
            if (!before.contains(tag)) {
                update.put(Db.path(Db.TAGS, tag, post.key), post.createdAt());
            }
        }
        return Db.root().updateChildren(update);
    }

    /** Removes the post with its comments, likes and #hashtag entries. */
    public static Task<Void> delete(@NonNull Post post) {
        Map<String, Object> update = new HashMap<>();
        update.put(Db.path(Db.POSTS, post.key), null);
        update.put(Db.path(Db.LIKES, post.key), null);
        for (String tag : Hashtags.tags(post.description)) {
            update.put(Db.path(Db.TAGS, tag, post.key), null);
        }
        return Db.root().updateChildren(update);
    }

    /** Most recent posts with a #hashtag, newest first. Deleted posts are skipped. */
    public static LiveData<Resource<List<Post>>> tagged(@NonNull String tag) {
        MediatorLiveData<Resource<List<Post>>> out = new MediatorLiveData<>();
        KeyedLiveData<Post> posts = new KeyedLiveData<>(Db.ref(Db.POSTS), s -> s.exists() ? fromSnapshot(s) : null);
        List<String> order = new ArrayList<>();
        Runnable emit = () -> {
            Map<String, Post> found = posts.resolve(order);
            if (found == null) {
                return;
            }
            List<Post> list = new ArrayList<>();
            for (String key : order) {
                Post p = found.get(key);
                if (p != null) {
                    list.add(p);
                }
            }
            out.setValue(Resource.ok(Collections.unmodifiableList(list)));
        };
        out.addSource(new FirebaseLiveData(Db.ref(Db.TAGS).child(tag).orderByValue().limitToLast(TAG_PAGE)), r -> {
            if (r.error != null) {
                out.setValue(Resource.fail(r.error.getMessage()));
                return;
            }
            order.clear();
            for (DataSnapshot c : r.snapshot.getChildren()) {
                order.add(0, c.getKey());
            }
            emit.run();
        });
        out.addSource(posts, m -> emit.run());
        return out;
    }

    public static List<Post> withoutAuthors(@NonNull List<Post> posts, @NonNull Set<String> hidden) {
        if (hidden.isEmpty()) {
            return posts;
        }
        List<Post> out = new ArrayList<>();
        for (Post p : posts) {
            if (!hidden.contains(p.uid)) {
                out.add(p);
            }
        }
        return Collections.unmodifiableList(out);
    }
}
