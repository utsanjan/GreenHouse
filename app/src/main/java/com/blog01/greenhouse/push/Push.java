package com.blog01.greenhouse.push;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.app.TaskStackBuilder;
import androidx.core.content.ContextCompat;

import com.blog01.greenhouse.R;
import com.blog01.greenhouse.data.AccountRepository;
import com.blog01.greenhouse.data.Db;
import com.blog01.greenhouse.model.AppNotification;
import com.blog01.greenhouse.ui.MainActivity;
import com.blog01.greenhouse.ui.chat.ChatActivity;
import com.blog01.greenhouse.ui.friends.FriendsActivity;
import com.blog01.greenhouse.ui.notifications.NotificationsActivity;
import com.blog01.greenhouse.ui.post.PostDetailActivity;
import com.google.firebase.database.ServerValue;
import com.google.firebase.messaging.FirebaseMessaging;

import java.util.Map;

/**
 * Push notifications. Each device registers with FCM and gets a Firebase Installation ID,
 * stored under {@code Tokens/{uid}/{fid}}; the Cloud Function in {@code functions/} sends a
 * data message to those devices when a
 * message or an in-app notification is created, and {@link #show} turns it into a notification.
 */
public final class Push {
    static final String CHANNEL_MESSAGES = "messages";
    static final String CHANNEL_ACTIVITY = "activity";
    public static final String TYPE_MESSAGE = "message";

    /** The person whose chat is on screen; their messages don't need a notification. */
    @Nullable
    private static volatile String openChat;

    private Push() {
    }

    public static void createChannels(@NonNull Context context) {
        NotificationManager nm = context.getSystemService(NotificationManager.class);
        NotificationChannel messages = new NotificationChannel(CHANNEL_MESSAGES,
                context.getString(R.string.channel_messages), NotificationManager.IMPORTANCE_HIGH);
        messages.setDescription(context.getString(R.string.channel_messages_desc));
        NotificationChannel activity = new NotificationChannel(CHANNEL_ACTIVITY,
                context.getString(R.string.channel_activity), NotificationManager.IMPORTANCE_DEFAULT);
        activity.setDescription(context.getString(R.string.channel_activity_desc));
        nm.createNotificationChannel(messages);
        nm.createNotificationChannel(activity);
    }

    /**
     * Registers this device with FCM; {@link PushService#onRegistered} then saves its
     * installation ID for the signed-in user (and again whenever the ID changes).
     */
    public static void register() {
        FirebaseMessaging.getInstance().register();
    }

    static void save(@NonNull String uid, @NonNull String installationId) {
        Db.ref(Db.TOKENS).child(uid).child(installationId).setValue(ServerValue.TIMESTAMP);
    }

    /**
     * Stops pushes to this device (on sign-out). The stored ID stops working, and the
     * Cloud Function deletes it the next time a send to it fails.
     */
    public static void unregister() {
        FirebaseMessaging.getInstance().unregister();
    }

    public static void chatOpened(@Nullable String otherUid, @NonNull Context context) {
        openChat = otherUid;
        if (otherUid != null) {
            NotificationManagerCompat.from(context).cancel(tag(TYPE_MESSAGE, otherUid, null), 0);
        }
    }

    /** Shows a notification for a data message from the Cloud Function. */
    static void show(@NonNull Context context, @NonNull Map<String, String> data) {
        String type = data.get("type");
        String from = data.get("from");
        String title = data.get("title");
        String body = data.get("body");
        String postKey = data.get("postKey");
        String me = AccountRepository.uid();
        if (type == null || from == null || title == null || me == null) {
            return;
        }
        if (TYPE_MESSAGE.equals(type) && from.equals(openChat)) {
            return; // already reading this conversation
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        Intent target = target(context, type, from, postKey, me);
        String tag = tag(type, from, postKey);
        PendingIntent open = TaskStackBuilder.create(context)
                .addNextIntent(new Intent(context, MainActivity.class))
                .addNextIntent(target)
                .getPendingIntent(tag.hashCode(), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        boolean message = TYPE_MESSAGE.equals(type);
        NotificationCompat.Builder n = new NotificationCompat.Builder(context,
                message ? CHANNEL_MESSAGES : CHANNEL_ACTIVITY)
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(ContextCompat.getColor(context, R.color.colorPrimaryDark))
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                .setCategory(message ? NotificationCompat.CATEGORY_MESSAGE : NotificationCompat.CATEGORY_SOCIAL)
                .setAutoCancel(true)
                .setContentIntent(open);
        try {
            NotificationManagerCompat.from(context).notify(tag, 0, n.build());
        } catch (SecurityException ignored) {
            // permission withdrawn between the check and the post
        }
    }

    /** One notification per chat or per post (a newer one replaces it), one per friend event. */
    private static String tag(String type, String from, @Nullable String postKey) {
        return TYPE_MESSAGE.equals(type) ? "chat_" + from : type + "_" + (postKey != null ? postKey : from);
    }

    private static Intent target(Context context, String type, String from, @Nullable String postKey, String me) {
        switch (type) {
            case TYPE_MESSAGE:
                return ChatActivity.intent(context, from);
            case AppNotification.LIKE:
            case AppNotification.COMMENT:
                if (postKey != null) {
                    return PostDetailActivity.intent(context, postKey, AppNotification.COMMENT.equals(type));
                }
                return NotificationsActivity.intent(context);
            case AppNotification.FRIEND_REQUEST:
                return FriendsActivity.requests(context, me);
            default:
                return NotificationsActivity.intent(context);
        }
    }
}
