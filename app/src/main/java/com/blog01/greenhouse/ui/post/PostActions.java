package com.blog01.greenhouse.ui.post;

import java.util.List;
import android.content.Intent;
import android.view.Menu;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.PopupMenu;

import com.blog01.greenhouse.R;
import com.blog01.greenhouse.data.PostRepository;
import com.blog01.greenhouse.data.SocialRepository;
import com.blog01.greenhouse.ui.common.BaseActivity;
import com.blog01.greenhouse.ui.common.Dialogs;
import com.blog01.greenhouse.ui.common.Motion;
import com.blog01.greenhouse.ui.common.Sheets;
import com.blog01.greenhouse.ui.photo.PhotoViewerActivity;
import com.blog01.greenhouse.ui.profile.UserProfileActivity;
import com.blog01.greenhouse.util.Validators;

import java.util.Set;

/** What tapping parts of a post card does; shared by the feed, profiles and the post screen. */
public class PostActions implements PostAdapter.Listener {
    private final BaseActivity activity;
    private final String me;
    @Nullable private final Runnable onDeleted;

    public PostActions(@NonNull BaseActivity activity, @NonNull String me, @Nullable Runnable onDeleted) {
        this.activity = activity;
        this.me = me;
        this.onDeleted = onDeleted;
    }

    @Override
    public void onOpen(@NonNull FeedItem item, @Nullable View photo) {
        Motion.start(activity, PostDetailActivity.intent(activity, item.post.key, false), photo,
                Motion.photoName(item.post.key));
    }

    @Override
    public void onAuthor(@NonNull FeedItem item) {
        UserProfileActivity.open(activity, item.post.uid, me);
    }

    @Override
    public void onLike(@NonNull FeedItem item, boolean like) {
        PostRepository.setLiked(item.post, me, like).addOnFailureListener(activity::showError);
    }

    @Override
    public void onPhoto(@NonNull FeedItem item, int index, @NonNull View view) {
        PhotoViewerActivity.open(activity, item.post.images(), index, view, Motion.photoName(item.post.key));
    }

    @Override
    public void onLikes(@NonNull FeedItem item) {
        activity.startActivity(LikesActivity.intent(activity, item.post.key));
    }

    @Override
    public void onMore(@NonNull FeedItem item, @NonNull View anchor) {
        boolean mine = me.equals(item.post.uid);
        PopupMenu popup = new PopupMenu(activity, anchor);
        popup.inflate(R.menu.menu_post);
        Menu m = popup.getMenu();
        m.findItem(R.id.action_edit).setVisible(mine);
        m.findItem(R.id.action_delete).setVisible(mine);
        m.findItem(R.id.action_report).setVisible(!mine);
        m.findItem(R.id.action_block).setVisible(!mine);
        Sheets.menu(activity, m, Set.of(R.id.action_delete, R.id.action_report, R.id.action_block), menuItem -> {
            int id = menuItem.getItemId();
            if (id == R.id.action_share) {
                share(item);
            } else if (id == R.id.action_edit) {
                edit(item);
            } else if (id == R.id.action_delete) {
                delete(item);
            } else if (id == R.id.action_report) {
                Dialogs.reportReason(activity, reason ->
                        SocialRepository.report(me, item.post.uid, item.post.key, reason)
                                .addOnSuccessListener(v -> activity.showMessage(R.string.report_sent))
                                .addOnFailureListener(activity::showError));
            } else if (id == R.id.action_block) {
                block(activity, me, item.post.uid, item.authorName());
            }
        });
    }

    /** Sends the post's text (and its first photo's link) through Android's share sheet. */
    private void share(FeedItem item) {
        StringBuilder body = new StringBuilder();
        String text = item.post.description == null ? "" : item.post.description.trim();
        body.append(text);
        List<String> photos = item.post.images();
        if (!photos.isEmpty()) {
            if (body.length() > 0) {
                body.append("\n\n");
            }
            body.append(photos.get(0));
        }
        String name = item.authorName().isEmpty() ? activity.getString(R.string.unknown_user) : item.authorName();
        Intent send = new Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, activity.getString(R.string.share_post_text, name, body));
        activity.startActivity(Intent.createChooser(send, activity.getString(R.string.share_post)));
    }

    private void edit(FeedItem item) {
        Dialogs.editText(activity, R.string.edit_post, item.post.description, Validators.MAX_POST_LENGTH, text ->
                PostRepository.edit(item.post, text)
                        .addOnSuccessListener(v -> activity.showMessage(R.string.post_updated))
                        .addOnFailureListener(activity::showError));
    }

    private void delete(FeedItem item) {
        Dialogs.confirm(activity, R.string.delete_post_title, activity.getString(R.string.delete_post_message),
                R.string.delete, () -> {
                    PostRepository.delete(item.post)
                            .addOnSuccessListener(v -> activity.showMessage(R.string.post_deleted))
                            .addOnFailureListener(activity::showError);
                    if (onDeleted != null) {
                        onDeleted.run();
                    }
                });
    }

    public static void block(@NonNull BaseActivity activity, @NonNull String me, @NonNull String other,
                             @NonNull String name) {
        Dialogs.confirm(activity, R.string.block_title, activity.getString(R.string.block_message, name),
                R.string.block, () -> SocialRepository.block(me, other)
                        .addOnSuccessListener(v -> activity.showMessage(activity.getString(R.string.blocked_name, name)))
                        .addOnFailureListener(activity::showError));
    }
}
