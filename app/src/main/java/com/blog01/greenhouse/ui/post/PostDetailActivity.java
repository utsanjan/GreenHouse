package com.blog01.greenhouse.ui.post;

import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowCompat;
import com.blog01.greenhouse.ui.common.LoadMoreAdapter;
import androidx.lifecycle.MutableLiveData;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.Menu;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.PopupMenu;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.Transformations;
import androidx.recyclerview.widget.ConcatAdapter;

import com.blog01.greenhouse.R;
import com.blog01.greenhouse.data.CommentRepository;
import com.blog01.greenhouse.data.PostRepository;
import com.blog01.greenhouse.data.Resource;
import com.blog01.greenhouse.data.UserRepository;
import com.blog01.greenhouse.databinding.ActivityPostDetailBinding;
import com.blog01.greenhouse.model.Comment;
import com.blog01.greenhouse.model.Post;
import com.blog01.greenhouse.model.User;
import com.blog01.greenhouse.ui.common.BaseActivity;
import com.blog01.greenhouse.ui.common.Dialogs;
import com.blog01.greenhouse.ui.common.Motion;
import com.blog01.greenhouse.ui.common.Sheets;
import com.blog01.greenhouse.ui.common.HeaderAdapter;
import com.blog01.greenhouse.ui.common.SimpleTextWatcher;
import com.blog01.greenhouse.ui.common.StateView;
import com.blog01.greenhouse.ui.common.Ui;
import com.blog01.greenhouse.ui.profile.UserProfileActivity;
import com.blog01.greenhouse.util.Validators;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** One post with its comments, and a box to add one. */
public class PostDetailActivity extends BaseActivity {
    private static final String EXTRA_KEY = "post_key";
    private static final String EXTRA_FOCUS = "focus_comment";

    private ActivityPostDetailBinding b;
    private String me;
    private String postKey;
    @Nullable private FeedItem current;
    private boolean scrollToEnd;

    public static Intent intent(@NonNull Context context, @NonNull String postKey, boolean showComments) {
        return new Intent(context, PostDetailActivity.class)
                .putExtra(EXTRA_KEY, postKey)
                .putExtra(EXTRA_FOCUS, showComments);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        me = requireUid();
        postKey = getIntent().getStringExtra(EXTRA_KEY);
        if (me == null || postKey == null) {
            finish();
            return;
        }
        b = ActivityPostDetailBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        setUpToolbar(b.toolbar);
        Motion.postponeIfShared(this, savedInstanceState == null);
        scrollToEnd = getIntent().getBooleanExtra(EXTRA_FOCUS, false);

        PostAdapter postAdapter = new PostAdapter(new PostActions(this, me, this::finish) {
            @Override
            public void onOpen(@NonNull FeedItem item, @Nullable View photo) {
                b.etInput.requestFocus();
                android.view.inputmethod.InputMethodManager imm =
                        getSystemService(android.view.inputmethod.InputMethodManager.class);
                imm.showSoftInput(b.etInput, 0);
            }
        }, true);
        HeaderAdapter header = new HeaderAdapter();
        CommentAdapter comments = new CommentAdapter(new CommentAdapter.Listener() {
            @Override
            public void onAuthor(@NonNull CommentAdapter.Item item) {
                UserProfileActivity.open(PostDetailActivity.this, item.comment.uid, me);
            }

            @Override
            public void onLongPress(@NonNull CommentAdapter.Item item, @NonNull View anchor) {
                commentMenu(item, anchor);
            }

            @Override
            public void onReply(@NonNull CommentAdapter.Item item) {
                reply(item);
            }
        });
        MutableLiveData<Integer> commentLimit = new MutableLiveData<>(CommentRepository.PAGE);
        LoadMoreAdapter earlier = new LoadMoreAdapter(getString(R.string.show_earlier_comments), () -> {
            Integer n = commentLimit.getValue();
            commentLimit.setValue((n != null ? n : 0) + CommentRepository.PAGE);
        });
        b.list.setAdapter(new ConcatAdapter(postAdapter, header, earlier, comments));
        // The post grows when its photo's shape is known; with row animations running at the
        // same time, comments were drawn over the post mid-slide, so rows just snap into place.
        b.list.setItemAnimator(null);

        LiveData<Resource<List<Post>>> single = Transformations.map(PostRepository.post(postKey), r -> {
            if (r.error != null) {
                return Resource.fail(r.error);
            }
            return Resource.ok(r.data != null ? Collections.singletonList(r.data) : Collections.emptyList());
        });
        PostFeed.build(single, me).observe(this, r -> {
            b.loading.setVisibility(View.GONE);
            if (r.data == null) {
                StateView.error(b.state, r.error, null);
                return;
            }
            if (r.data.isEmpty()) {
                current = null;
                postAdapter.submitList(Collections.emptyList());
                StateView.empty(b.state, R.drawable.ic_delete, R.string.post_unavailable, 0);
                b.etInput.setEnabled(false);
                return;
            }
            current = r.data.get(0);
            postAdapter.submitList(r.data);
            b.etInput.setEnabled(true);
        });

        LiveData<Resource<List<Comment>>> commentList = Transformations.switchMap(commentLimit,
                n -> CommentRepository.comments(postKey, n));
        UserRepository.Directory users = UserRepository.directory();
        MediatorLiveData<Boolean> joined = new MediatorLiveData<>();
        joined.addSource(commentList, x -> joined.setValue(true));
        joined.addSource(users, x -> joined.setValue(true));
        joined.observe(this, x -> {
            Resource<List<Comment>> r = commentList.getValue();
            if (r == null || r.data == null) {
                return;
            }
            List<String> authors = new ArrayList<>();
            for (Comment c : r.data) {
                authors.add(c.uid);
            }
            Map<String, User> u = users.resolve(authors);
            if (u == null) {
                return; // wait for the authors so names don't flicker in
            }
            List<CommentAdapter.Item> items = new ArrayList<>();
            for (Comment c : r.data) {
                items.add(new CommentAdapter.Item(c, u.get(c.uid)));
            }
            header.setTitle(items.isEmpty() ? getString(R.string.no_comments_yet) : getString(R.string.comments_title));
            Integer limit = commentLimit.getValue();
            earlier.setShown(limit != null && r.data.size() >= limit);
            comments.submitList(items, () -> {
                if (scrollToEnd && !items.isEmpty()) {
                    scrollToEnd = false;
                    b.list.scrollToPosition(b.list.getAdapter().getItemCount() - 1);
                }
            });
        });

        b.etInput.addTextChangedListener(new SimpleTextWatcher(() -> {
            String t = Ui.text(b.etInput);
            b.btnSend.setEnabled(!t.isEmpty() && t.length() <= Validators.MAX_COMMENT_LENGTH);
        }));
        b.btnSend.setOnClickListener(v -> send());
    }

    private void send() {
        FeedItem item = current;
        String text = Ui.text(b.etInput);
        if (item == null || text.isEmpty()) {
            return;
        }
        b.btnSend.setEnabled(false);
        Motion.tick(b.btnSend);
        User self = UserRepository.cached(me);
        String username = self != null && self.username != null ? self.username : "";
        CommentRepository.add(postKey, item.post.uid, me, username, text)
                .addOnFailureListener(this, e -> {
                    showError(e);
                    b.etInput.setText(text);
                });
        b.etInput.setText(null);
        scrollToEnd = true;
    }

    /** Starts a comment addressed to the comment's author. */
    private void reply(CommentAdapter.Item item) {
        if (!b.etInput.isEnabled()) {
            return;
        }
        String handle = item.handle();
        String current = Ui.text(b.etInput);
        if (handle != null && !current.startsWith("@" + handle)) {
            String text = "@" + handle + " " + current;
            b.etInput.setText(text);
        }
        b.etInput.setSelection(b.etInput.length());
        b.etInput.requestFocus();
        WindowCompat.getInsetsController(getWindow(), b.etInput).show(WindowInsetsCompat.Type.ime());
    }

    private void commentMenu(CommentAdapter.Item item, View anchor) {
        boolean mine = me.equals(item.comment.uid);
        boolean myPost = current != null && me.equals(current.post.uid);
        PopupMenu popup = new PopupMenu(this, anchor);
        popup.inflate(R.menu.menu_comment);
        Menu m = popup.getMenu();
        m.findItem(R.id.action_edit).setVisible(mine);
        m.findItem(R.id.action_delete).setVisible(mine || myPost);
        Sheets.menu(this, m, Set.of(R.id.action_delete), menuItem -> {
            int id = menuItem.getItemId();
            if (id == R.id.action_copy) {
                ClipboardManager cm = getSystemService(ClipboardManager.class);
                cm.setPrimaryClip(ClipData.newPlainText(getString(R.string.comment), item.comment.comment));
            } else if (id == R.id.action_edit) {
                Dialogs.editText(this, R.string.edit_comment, item.comment.comment, Validators.MAX_COMMENT_LENGTH,
                        text -> CommentRepository.edit(postKey, item.comment.key, text)
                                .addOnFailureListener(this, this::showError));
            } else if (id == R.id.action_delete) {
                Dialogs.confirm(this, R.string.delete_comment_title, null, R.string.delete, () ->
                        CommentRepository.delete(postKey, item.comment.key)
                                .addOnFailureListener(this, this::showError));
            }
        });
    }
}
