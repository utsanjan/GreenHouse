package com.blog01.greenhouse.data;

import com.blog01.greenhouse.push.Push;
import com.blog01.greenhouse.util.Hashtags;
import com.blog01.greenhouse.util.Validators;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;

import java.util.HashMap;
import java.util.Map;

/** Sign-in state, password changes and account deletion. */
public final class AccountRepository {
    private AccountRepository() {
    }

    @Nullable
    public static FirebaseUser current() {
        return FirebaseAuth.getInstance().getCurrentUser();
    }

    @Nullable
    public static String uid() {
        FirebaseUser u = current();
        return u != null ? u.getUid() : null;
    }

    public static void signOut() {
        Push.unregister(); // no more notifications for this account on this device
        FirebaseAuth.getInstance().signOut();
    }

    /** Sensitive changes need a recent sign-in, so ask for the password again first. */
    public static Task<Void> reauthenticate(@NonNull String password) {
        FirebaseUser user = current();
        if (user == null || user.getEmail() == null) {
            return Tasks.forException(new IllegalStateException("Not signed in"));
        }
        return user.reauthenticate(EmailAuthProvider.getCredential(user.getEmail(), password));
    }

    public static Task<Void> changePassword(@NonNull String current, @NonNull String next) {
        return reauthenticate(current).continueWithTask(t -> {
            Tasks2.result(t);
            FirebaseUser user = current();
            if (user == null) {
                throw new IllegalStateException("Not signed in");
            }
            return user.updatePassword(next);
        });
    }

    /**
     * Removes the profile, posts, likes, friendships, requests, chats and
     * notifications of the signed-in user, then the sign-in account itself.
     */
    public static Task<Void> deleteAccount(@NonNull String password) {
        return reauthenticate(password).continueWithTask(t -> {
            Tasks2.result(t);
            FirebaseUser user = current();
            if (user == null) {
                throw new IllegalStateException("Not signed in");
            }
            String uid = user.getUid();
            Task<DataSnapshot> profile = Db.ref(Db.USERS).child(uid).get();
            Task<DataSnapshot> posts = Db.ref(Db.POSTS).orderByChild(Db.UID).equalTo(uid).get();
            Task<DataSnapshot> friends = Db.ref(Db.FRIENDS).child(uid).get();
            Task<DataSnapshot> chats = Db.ref(Db.USER_CHATS).child(uid).get();
            return Tasks.whenAll(profile, posts, friends, chats).continueWithTask(all -> {
                Tasks2.result(all);
                Map<String, Object> update = new HashMap<>();
                String username = profile.getResult().child(Db.USERNAME).getValue(String.class);
                if (username != null && !username.isEmpty()) {
                    update.put(Db.path(Db.USERNAMES, Validators.usernameKey(username)), null);
                }
                UserRepository.searchIndex(update, uid, profile.getResult().child(Db.FULLNAME).getValue(String.class), null);
                for (DataSnapshot p : posts.getResult().getChildren()) {
                    update.put(Db.path(Db.POSTS, p.getKey()), null);
                    update.put(Db.path(Db.LIKES, p.getKey()), null);
                    for (String tag : Hashtags.tags(p.child(Db.DESCRIPTION).getValue(String.class))) {
                        update.put(Db.path(Db.TAGS, tag, p.getKey()), null);
                    }
                }
                for (DataSnapshot f : friends.getResult().getChildren()) {
                    update.put(Db.path(Db.FRIENDS, f.getKey(), uid), null);
                }
                for (DataSnapshot c : chats.getResult().getChildren()) {
                    update.put(Db.path(Db.USER_CHATS, c.getKey(), uid), null);
                }
                update.put(Db.path(Db.USERS, uid), null);
                update.put(Db.path(Db.USER_DETAILS, uid), null);
                update.put(Db.path(Db.TOKENS, uid), null);
                update.put(Db.path(Db.FRIENDS, uid), null);
                update.put(Db.path(Db.FRIEND_REQUESTS, uid), null);
                update.put(Db.path(Db.USER_CHATS, uid), null);
                update.put(Db.path(Db.NOTIFICATIONS, uid), null);
                update.put(Db.path(Db.BLOCKS, uid), null);
                return Db.root().updateChildren(update);
            }).continueWithTask(cleaned -> {
                Tasks2.result(cleaned);
                return user.delete();
            });
        });
    }
}
