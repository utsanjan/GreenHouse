package com.blog01.greenhouse.data;

import java.util.HashSet;
import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.util.Consumer;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.Transformations;

import com.blog01.greenhouse.model.User;
import com.blog01.greenhouse.util.SearchTokens;
import com.blog01.greenhouse.util.UserSearch;
import com.blog01.greenhouse.util.Validators;
import com.google.android.gms.tasks.Tasks;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.TaskCompletionSource;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.MutableData;
import com.google.firebase.database.Transaction;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Profiles, the username registry and a small in-memory profile cache for list rows. */
public final class UserRepository {

    /** Thrown when a username belongs to someone else. */
    public static final class UsernameTakenException extends Exception {
        UsernameTakenException() {
            super("username taken");
        }
    }

    private static final Map<String, User> CACHE = new HashMap<>();
    /** Fields only the owner and their friends may read; kept in {@code UserDetails/{uid}}. */
    static final List<String> PRIVATE_FIELDS = Arrays.asList(Db.DOB, Db.GENDER, Db.RELATIONSHIP);

    private UserRepository() {
    }

    @Nullable
    public static User fromSnapshot(@NonNull DataSnapshot s) {
        User u = s.getValue(User.class);
        if (u != null) {
            u.uid = s.getKey();
        }
        return u;
    }

    /** Live profile of one user (null while missing). */
    public static LiveData<User> user(@NonNull String uid) {
        return Transformations.map(new FirebaseLiveData(Db.ref(Db.USERS).child(uid)), r -> {
            if (r.snapshot == null) {
                return null;
            }
            User u = fromSnapshot(r.snapshot);
            if (u != null) {
                CACHE.put(uid, u);
            }
            return u;
        });
    }

    /**
     * Profiles for the user ids a screen shows, loaded one by one (never the whole list).
     * Each screen makes its own and calls {@link KeyedLiveData#resolve} with the ids it needs.
     */
    public static final class Directory extends KeyedLiveData<User> {
        Directory() {
            super(Db.ref(Db.USERS), s -> {
                User u = fromSnapshot(s);
                if (u != null) {
                    CACHE.put(u.uid, u);
                }
                return u;
            });
        }

        @Override
        protected void primeFromCache(@NonNull String key) {
            User cached = CACHE.get(key);
            if (cached != null) {
                prime(key, cached); // show the name at once, refresh when the database answers
            }
        }
    }

    public static Directory directory() {
        return new Directory();
    }

    /**
     * A profile with its private details (birthday, gender, relationship) merged in. The
     * details are only readable by the owner and their friends; others just don't get them.
     */
    public static LiveData<User> profile(@NonNull String uid) {
        MediatorLiveData<User> out = new MediatorLiveData<>();
        LiveData<User> base = user(uid);
        FirebaseLiveData details = new FirebaseLiveData(Db.ref(Db.USER_DETAILS).child(uid));
        boolean[] loaded = new boolean[2]; // profile, details
        DataSnapshot[] extra = new DataSnapshot[1];
        Runnable emit = () -> {
            if (!loaded[0] || !loaded[1]) {
                return; // wait for both, so forms aren't filled from half a profile
            }
            User u = base.getValue();
            if (u == null) {
                out.setValue(null);
                return;
            }
            User merged = u.copy();
            if (extra[0] != null && extra[0].exists()) {
                merged.dob = extra[0].child(Db.DOB).getValue(String.class);
                merged.gender = extra[0].child(Db.GENDER).getValue(String.class);
                merged.relationshipstatus = extra[0].child(Db.RELATIONSHIP).getValue(String.class);
            }
            out.setValue(merged);
        };
        out.addSource(base, u -> {
            loaded[0] = true;
            emit.run();
        });
        out.addSource(details, r -> {
            extra[0] = r.snapshot; // null when not allowed to read: show the public profile only
            loaded[1] = true;
            emit.run();
        });
        return out;
    }

    /**
     * People whose name has a word starting with the query's first word, or whose username
     * starts with it; then narrowed on the device to the whole query. At most ~40 results.
     */
    /** Friends' lists read for suggestions, and how many people are suggested. */
    private static final int SUGGEST_FROM_FRIENDS = 15;
    private static final int SUGGESTIONS = 10;

    /**
     * People you may know: friends of your friends (most mutual friends first), then people
     * who posted recently. Never you, your friends, or anyone you blocked.
     */
    public static Task<List<User>> suggestions(@NonNull String me) {
        Task<DataSnapshot> friendsTask = Db.ref(Db.FRIENDS).child(me).get();
        Task<DataSnapshot> blockedTask = Db.ref(Db.BLOCKS).child(me).get();
        Task<DataSnapshot> recentTask = Db.ref(Db.POSTS).orderByChild(Db.COUNTER).limitToLast(30).get();
        return Tasks.whenAllComplete(friendsTask, blockedTask, recentTask).continueWithTask(all -> {
            Set<String> exclude = new HashSet<>();
            exclude.add(me);
            List<String> friends = new ArrayList<>();
            if (friendsTask.isSuccessful()) {
                for (DataSnapshot c : friendsTask.getResult().getChildren()) {
                    friends.add(c.getKey());
                }
            }
            exclude.addAll(friends);
            if (blockedTask.isSuccessful()) {
                for (DataSnapshot c : blockedTask.getResult().getChildren()) {
                    exclude.add(c.getKey());
                }
            }
            List<String> recent = new ArrayList<>();
            if (recentTask.isSuccessful()) {
                for (DataSnapshot c : recentTask.getResult().getChildren()) {
                    Object uid = c.child(Db.UID).getValue();
                    if (uid instanceof String) {
                        recent.add(0, (String) uid); // newest first
                    }
                }
            }
            List<Task<DataSnapshot>> theirs = new ArrayList<>();
            for (String f : friends.subList(0, Math.min(friends.size(), SUGGEST_FROM_FRIENDS))) {
                theirs.add(Db.ref(Db.FRIENDS).child(f).get());
            }
            return Tasks.whenAllComplete(theirs).continueWithTask(done -> {
                Map<String, Integer> mutual = new HashMap<>();
                for (Task<DataSnapshot> t : theirs) {
                    if (t.isSuccessful()) {
                        for (DataSnapshot c : t.getResult().getChildren()) {
                            if (!exclude.contains(c.getKey())) {
                                mutual.merge(c.getKey(), 1, Integer::sum);
                            }
                        }
                    }
                }
                List<String> ranked = new ArrayList<>(mutual.keySet());
                ranked.sort((x, y) -> Integer.compare(mutual.get(y), mutual.get(x)));
                Set<String> picked = new LinkedHashSet<>(ranked);
                for (String uid : recent) {
                    if (!exclude.contains(uid)) {
                        picked.add(uid);
                    }
                }
                List<String> ids = new ArrayList<>(picked).subList(0, Math.min(picked.size(), SUGGESTIONS));
                List<Task<DataSnapshot>> profiles = new ArrayList<>();
                for (String uid : ids) {
                    profiles.add(Db.ref(Db.USERS).child(uid).get());
                }
                return Tasks.whenAllComplete(profiles).continueWith(p -> {
                    List<User> out = new ArrayList<>();
                    for (Task<DataSnapshot> t : profiles) {
                        User u = t.isSuccessful() ? fromSnapshot(t.getResult()) : null;
                        if (u != null && !u.displayName().isEmpty()) {
                            out.add(u);
                        }
                    }
                    return out;
                });
            });
        });
    }

    public static Task<List<User>> search(@NonNull String query, @NonNull String me) {
        String word = SearchTokens.queryWord(query);
        String key = Validators.usernameKey(query);
        Task<DataSnapshot> byName = word.isEmpty() ? Tasks.forResult(null)
                : Db.ref(Db.SEARCH).orderByKey().startAt(word).endAt(word + "\uf8ff").limitToFirst(30).get();
        Task<DataSnapshot> byUsername = !key.matches("[a-z0-9,_]+") ? Tasks.forResult(null)
                : Db.ref(Db.USERNAMES).orderByKey().startAt(key).endAt(key + "\uf8ff").limitToFirst(20).get();
        return Tasks.whenAllComplete(byName, byUsername).continueWithTask(all -> {
            Set<String> ids = new LinkedHashSet<>();
            if (byName.isSuccessful() && byName.getResult() != null) {
                for (DataSnapshot token : byName.getResult().getChildren()) {
                    for (DataSnapshot u : token.getChildren()) {
                        ids.add(u.getKey());
                    }
                }
            }
            if (byUsername.isSuccessful() && byUsername.getResult() != null) {
                for (DataSnapshot name : byUsername.getResult().getChildren()) {
                    String uid = name.getValue(String.class);
                    if (uid != null) {
                        ids.add(uid);
                    }
                }
            }
            if (!byName.isSuccessful() && !byUsername.isSuccessful()) {
                throw Objects.requireNonNull(byName.getException());
            }
            ids.remove(me);
            List<Task<DataSnapshot>> reads = new ArrayList<>();
            for (String uid : ids) {
                if (reads.size() >= 40) {
                    break;
                }
                reads.add(Db.ref(Db.USERS).child(uid).get());
            }
            return Tasks.whenAllComplete(reads).continueWith(done -> {
                List<User> out = new ArrayList<>();
                for (Task<DataSnapshot> r : reads) {
                    User u = r.isSuccessful() ? fromSnapshot(r.getResult()) : null;
                    if (u != null && User.clean(u.fullname) != null
                            && UserSearch.matches(query, u.fullname, u.username)) {
                        CACHE.put(u.uid, u);
                        out.add(u);
                    }
                }
                Collator collator = Collator.getInstance();
                out.sort((x, y) -> collator.compare(x.displayName(), y.displayName()));
                return out;
            });
        });
    }

    /** Cached profile if known, then a fresh copy from the database. */
    public static void get(@NonNull String uid, @NonNull Consumer<User> callback) {
        User cached = CACHE.get(uid);
        if (cached != null) {
            callback.accept(cached);
            return;
        }
        Db.ref(Db.USERS).child(uid).get().addOnSuccessListener(s -> {
            User u = fromSnapshot(s);
            if (u != null) {
                CACHE.put(uid, u);
                callback.accept(u);
            }
        });
    }

    @Nullable
    public static User cached(@NonNull String uid) {
        return CACHE.get(uid);
    }

    public static void forget(@NonNull String uid) {
        CACHE.remove(uid);
    }

    /**
     * Saves profile fields. If the username changed, it is claimed in
     * {@code Usernames/{name}} first, so two accounts can never share one. Birthday,
     * gender and relationship go to {@code UserDetails}, which only friends can read,
     * and the words of the name are indexed for search.
     */
    public static Task<Void> saveProfile(@NonNull String uid, @NonNull Map<String, Object> fields,
                                         @Nullable User original) {
        String username = Validators.normalizeUsername((String) fields.get(Db.USERNAME));
        fields.put(Db.USERNAME, username);
        String old = Validators.normalizeUsername(original != null ? original.username : null);
        // Claiming an unchanged name also back-fills the registry for older accounts.
        return claimUsername(uid, username).continueWithTask(t -> {
            Tasks2.result(t);
            Map<String, Object> update = new HashMap<>();
            for (Map.Entry<String, Object> e : fields.entrySet()) {
                if (PRIVATE_FIELDS.contains(e.getKey())) {
                    update.put(Db.path(Db.USER_DETAILS, uid, e.getKey()), e.getValue());
                    update.put(Db.path(Db.USERS, uid, e.getKey()), null);
                } else {
                    update.put(Db.path(Db.USERS, uid, e.getKey()), e.getValue());
                }
            }
            if (!old.isEmpty() && !old.equals(username)) {
                update.put(Db.path(Db.USERNAMES, Validators.usernameKey(old)), null);
            }
            searchIndex(update, uid, original != null ? original.fullname : null, (String) fields.get(Db.FULLNAME));
            return Db.root().updateChildren(update);
        }).addOnSuccessListener(v -> forget(uid));
    }

    /** Adds the search-index changes for a name change to a multi-path update. */
    static void searchIndex(@NonNull Map<String, Object> update, @NonNull String uid,
                            @Nullable String oldName, @Nullable String newName) {
        Set<String> next = SearchTokens.of(User.clean(newName));
        for (String word : SearchTokens.of(User.clean(oldName))) {
            if (!next.contains(word)) {
                update.put(Db.path(Db.SEARCH, word, uid), null);
            }
        }
        for (String word : next) {
            update.put(Db.path(Db.SEARCH, word, uid), true);
        }
    }

    /**
     * Brings an older account up to date once per install: moves private details out of
     * the public profile, indexes the name for search and registers the username.
     */
    public static void upgradeAccount(@NonNull Context context, @NonNull String uid) {
        SharedPreferences prefs = context.getApplicationContext()
                .getSharedPreferences("account_upgrades", Context.MODE_PRIVATE);
        String flag = "v2_" + uid;
        if (prefs.getBoolean(flag, false)) {
            return;
        }
        Db.ref(Db.USERS).child(uid).get().addOnSuccessListener(s -> {
            User u = fromSnapshot(s);
            if (u == null || User.clean(u.fullname) == null) {
                return; // not set up yet: the setup screen saves everything in the new shape
            }
            Map<String, Object> update = new HashMap<>();
            for (String field : PRIVATE_FIELDS) {
                Object value = s.child(field).getValue();
                if (value == null) {
                    continue;
                }
                String clean = value instanceof String ? User.clean((String) value) : null;
                if (clean != null) {
                    update.put(Db.path(Db.USER_DETAILS, uid, field),
                            clean.length() > 30 ? clean.substring(0, 30) : clean);
                }
                update.put(Db.path(Db.USERS, uid, field), null);
            }
            searchIndex(update, uid, null, u.fullname);
            Task<Void> claim = Validators.isValidUsername(u.username)
                    ? claimUsername(uid, Validators.normalizeUsername(u.username)) : Tasks.forResult(null);
            Task<Void> write = Db.root().updateChildren(update);
            Tasks.whenAllComplete(claim, write).addOnSuccessListener(done -> {
                if (write.isSuccessful()) {
                    prefs.edit().putBoolean(flag, true).apply();
                }
            });
        });
    }

    private static Task<Void> claimUsername(String uid, String username) {
        TaskCompletionSource<Void> result = new TaskCompletionSource<>();
        Db.ref(Db.USERNAMES).child(Validators.usernameKey(username)).runTransaction(new Transaction.Handler() {
            @NonNull
            @Override
            public Transaction.Result doTransaction(@NonNull MutableData current) {
                Object owner = current.getValue();
                if (owner == null || uid.equals(owner)) {
                    current.setValue(uid);
                    return Transaction.success(current);
                }
                return Transaction.abort();
            }

            @Override
            public void onComplete(@Nullable DatabaseError error, boolean committed, @Nullable DataSnapshot s) {
                if (error != null) {
                    result.setException(error.toException());
                } else if (!committed) {
                    result.setException(new UsernameTakenException());
                } else {
                    result.setResult(null);
                }
            }
        });
        return result.getTask();
    }

    /** Sets just the profile picture URL. */
    public static Task<Void> setProfileImage(@NonNull String uid, @NonNull String url) {
        forget(uid);
        return Db.ref(Db.USERS).child(uid).child(Db.PROFILE_IMAGE).setValue(url);
    }

    public static Task<Boolean> hasProfile(@NonNull String uid) {
        return Db.ref(Db.USERS).child(uid).child(Db.FULLNAME).get()
                .continueWith(t -> Tasks2.result(t).exists());
    }
}
