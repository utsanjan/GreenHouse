package com.blog01.greenhouse.ui.notifications;

import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.StyleSpan;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;

import com.blog01.greenhouse.R;
import com.blog01.greenhouse.data.NotificationRepository;
import com.blog01.greenhouse.data.Resource;
import com.blog01.greenhouse.data.UserRepository;
import com.blog01.greenhouse.databinding.ActivityListBinding;
import com.blog01.greenhouse.model.AppNotification;
import com.blog01.greenhouse.model.User;
import com.blog01.greenhouse.ui.common.BaseActivity;
import com.blog01.greenhouse.ui.common.Dialogs;
import com.blog01.greenhouse.ui.common.Row;
import com.blog01.greenhouse.ui.common.RowAdapter;
import com.blog01.greenhouse.ui.common.StateView;
import com.blog01.greenhouse.ui.friends.FriendsActivity;
import com.blog01.greenhouse.ui.post.PostDetailActivity;
import com.blog01.greenhouse.ui.profile.UserProfileActivity;
import com.blog01.greenhouse.util.TimeText;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Likes, comments and friend activity addressed to you. */
public class NotificationsActivity extends BaseActivity {
    private String me;
    private List<AppNotification> current = Collections.emptyList();

    public static Intent intent(@NonNull Context context) {
        return new Intent(context, NotificationsActivity.class);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        me = requireUid();
        if (me == null) {
            return;
        }
        ActivityListBinding b = ActivityListBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        setUpToolbar(b.toolbar);
        b.toolbar.setTitle(R.string.notifications);
        b.toolbar.inflateMenu(R.menu.menu_notifications);
        b.toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.action_mark_read) {
                NotificationRepository.markAllRead(me, current).addOnFailureListener(this::showError);
            } else if (item.getItemId() == R.id.action_clear) {
                Dialogs.confirm(this, R.string.clear_notifications_title, null, R.string.clear_all,
                        () -> NotificationRepository.clear(me).addOnFailureListener(this::showError));
            } else {
                return false;
            }
            return true;
        });
        RowAdapter adapter = new RowAdapter(row -> open((AppNotification) row.payload), null, null);
        b.list.setAdapter(adapter);

        LiveData<Resource<List<AppNotification>>> list = NotificationRepository.list(me);
        UserRepository.Directory users = UserRepository.directory();
        MediatorLiveData<Boolean> both = new MediatorLiveData<>();
        both.addSource(list, x -> both.setValue(true));
        both.addSource(users, x -> both.setValue(true));
        both.observe(this, x -> {
            Resource<List<AppNotification>> r = list.getValue();
            if (r == null) {
                return;
            }
            if (r.data == null) {
                b.loading.setVisibility(View.GONE);
                StateView.error(b.state, r.error, null);
                return;
            }
            List<String> senders = new ArrayList<>();
            for (AppNotification n : r.data) {
                senders.add(n.fromUid);
            }
            Map<String, User> u = users.resolve(senders);
            if (u == null) {
                return;
            }
            b.loading.setVisibility(View.GONE);
            current = r.data;
            List<Row> rows = new ArrayList<>();
            for (AppNotification n : r.data) {
                User from = u.get(n.fromUid);
                if (from == null) {
                    continue; // the sender deleted their account
                }
                rows.add(new Row(n.key, from, describe(this, from.displayName(), n.type), null,
                        TimeText.relative(this, n.timestamp), !n.read, null, null, n));
            }
            adapter.submitList(rows);
            if (rows.isEmpty()) {
                StateView.empty(b.state, R.drawable.ic_notifications, R.string.no_notifications,
                        R.string.no_notifications_message);
            } else {
                StateView.hide(b.state);
            }
        });
    }

    @Override
    protected void onStop() {
        super.onStop();
        // Leaving the screen marks what was seen as read.
        if (me != null) {
            NotificationRepository.markAllRead(me, current);
        }
    }

    private void open(@Nullable AppNotification n) {
        if (n == null) {
            return;
        }
        if (!n.read) {
            NotificationRepository.markAllRead(me, Collections.singletonList(n));
        }
        if (AppNotification.FRIEND_REQUEST.equals(n.type)) {
            startActivity(FriendsActivity.requests(this, me));
        } else if (n.postKey != null) {
            startActivity(PostDetailActivity.intent(this, n.postKey, AppNotification.COMMENT.equals(n.type)));
        } else {
            UserProfileActivity.open(this, n.fromUid, me);
        }
    }

    static CharSequence describe(Context c, String name, String type) {
        int res;
        if (AppNotification.LIKE.equals(type)) {
            res = R.string.notif_like;
        } else if (AppNotification.COMMENT.equals(type)) {
            res = R.string.notif_comment;
        } else if (AppNotification.FRIEND_REQUEST.equals(type)) {
            res = R.string.notif_friend_request;
        } else {
            res = R.string.notif_friend_accept;
        }
        String text = c.getString(res, name);
        SpannableStringBuilder s = new SpannableStringBuilder(text);
        int start = text.indexOf(name);
        if (start >= 0) {
            s.setSpan(new StyleSpan(Typeface.BOLD), start, start + name.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return s;
    }
}
