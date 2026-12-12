package com.blog01.greenhouse.data;

import androidx.annotation.NonNull;

import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

/** Realtime Database layout. See database.rules.json for who may read and write each path. */
public final class Db {
    public static final String USERS = "Users";
    public static final String USERNAMES = "Usernames";
    public static final String USER_DETAILS = "UserDetails";
    public static final String SEARCH = "Search";
    /** Tags/{tag}/{postKey} = the post's time, for #hashtag pages. */
    public static final String TAGS = "Tags";
    public static final String CHAT_SEEN = "ChatSeen";
    public static final String TOKENS = "Tokens";
    public static final String POSTS = "Posts";
    public static final String LIKES = "Likes";
    public static final String FRIENDS = "Friends";
    public static final String FRIEND_REQUESTS = "FriendRequests";
    public static final String MESSAGES = "Messages";
    public static final String USER_CHATS = "UserChats";
    public static final String NOTIFICATIONS = "Notifications";
    public static final String BLOCKS = "Blocks";
    public static final String REPORTS = "Reports";
    public static final String COMMENTS = "comments";

    // Users/{uid}
    public static final String USERNAME = "username";
    public static final String FULLNAME = "fullname";
    public static final String STATUS = "status";
    public static final String COUNTRY = "country";
    public static final String DOB = "dob";
    public static final String GENDER = "gender";
    public static final String RELATIONSHIP = "relationshipstatus";
    public static final String PROFILE_IMAGE = "profileimage";

    // Posts/{key}
    public static final String UID = "uid";
    public static final String COUNTER = "counter";
    public static final String DESCRIPTION = "description";

    private Db() {
    }

    @NonNull
    public static DatabaseReference root() {
        return FirebaseDatabase.getInstance().getReference();
    }

    @NonNull
    public static DatabaseReference ref(@NonNull String path) {
        return root().child(path);
    }

    @NonNull
    public static String path(@NonNull String... parts) {
        return String.join("/", parts);
    }
}
