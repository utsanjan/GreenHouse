package com.blog01.greenhouse.ui.chat;

import com.blog01.greenhouse.ui.common.Motion;
import java.util.Objects;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.lifecycle.Transformations;
import androidx.lifecycle.MutableLiveData;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.net.Uri;
import android.view.View;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.lifecycle.Lifecycle;
import com.blog01.greenhouse.push.Push;
import com.blog01.greenhouse.ui.photo.PhotoViewerActivity;
import java.util.Collections;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.blog01.greenhouse.R;
import com.blog01.greenhouse.data.ChatRepository;
import com.blog01.greenhouse.data.SocialRepository;
import com.blog01.greenhouse.data.UserRepository;
import com.blog01.greenhouse.databinding.ActivityChatBinding;
import com.blog01.greenhouse.model.User;
import com.blog01.greenhouse.ui.common.BaseActivity;
import com.blog01.greenhouse.ui.common.Dialogs;
import com.blog01.greenhouse.ui.common.SimpleTextWatcher;
import com.blog01.greenhouse.ui.common.StateView;
import com.blog01.greenhouse.ui.common.Ui;
import com.blog01.greenhouse.ui.profile.UserProfileActivity;

/** A one-to-one conversation. */
public class ChatActivity extends BaseActivity {
    private static final String EXTRA_UID = "uid";
    private ActivityChatBinding b;
    private String me;
    private String other;
    private boolean blocked;
    private boolean uploading;
    private ActivityResultLauncher<PickVisualMediaRequest> pickPhoto;
    private final MutableLiveData<Integer> limit = new MutableLiveData<>(ChatRepository.PAGE);
    private boolean hasEarlier;
    private boolean loadingEarlier;
    @Nullable private String newestKey;

    public static Intent intent(@NonNull Context context, @NonNull String otherUid) {
        return new Intent(context, ChatActivity.class).putExtra(EXTRA_UID, otherUid);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        me = requireUid();
        other = getIntent().getStringExtra(EXTRA_UID);
        if (me == null || other == null || other.equals(me)) {
            finish();
            return;
        }
        b = ActivityChatBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        setUpToolbar(b.toolbar);
        b.toolbar.inflateMenu(R.menu.menu_chat);
        b.toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.action_profile) {
                UserProfileActivity.open(this, other, me);
            } else if (item.getItemId() == R.id.action_delete_chat) {
                Dialogs.confirm(this, R.string.delete_conversation, getString(R.string.delete_conversation_message),
                        R.string.delete, () -> ChatRepository.deleteConversation(me, other)
                                .addOnSuccessListener(v -> finish())
                                .addOnFailureListener(this::showError));
            } else {
                return false;
            }
            return true;
        });
        b.toolbar.setOnClickListener(v -> UserProfileActivity.open(this, other, me));

        UserRepository.user(other).observe(this, (User u) -> {
            b.toolbar.setTitle(u != null ? u.displayName() : getString(R.string.unknown_user));
            String handle = u != null ? User.clean(u.username) : null;
            b.toolbar.setSubtitle(handle != null ? "@" + handle : null);
        });

        pickPhoto = registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), this::sendPhoto);
        b.btnPhoto.setOnClickListener(v -> pickPhoto.launch(new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE).build()));

        MessageAdapter adapter = new MessageAdapter(me, (m, view) -> PhotoViewerActivity.open(this,
                Collections.singletonList(m.image), 0, view, "chat_" + m.key));
        b.list.setAdapter(adapter);
        LinearLayoutManager lm = (LinearLayoutManager) b.list.getLayoutManager();
        Transformations.switchMap(limit, n -> ChatRepository.messages(me, other, n)).observe(this, r -> {
            if (r.data == null) {
                StateView.error(b.state, r.error, null);
                return;
            }
            Integer n = limit.getValue();
            hasEarlier = n != null && r.data.size() >= n;
            loadingEarlier = false;
            String newest = r.data.isEmpty() ? null : r.data.get(r.data.size() - 1).key;
            boolean newAtBottom = !Objects.equals(newest, newestKey);
            newestKey = newest;
            // Earlier messages arrive above what's on screen: keep the view where it is.
            int added = r.data.size() - adapter.getItemCount();
            int first = lm != null ? lm.findFirstVisibleItemPosition() : RecyclerView.NO_POSITION;
            View firstView = lm != null && first != RecyclerView.NO_POSITION ? lm.findViewByPosition(first) : null;
            int offset = firstView != null ? firstView.getTop() : 0;
            adapter.submitList(r.data, () -> {
                if (newAtBottom && !r.data.isEmpty()) {
                    b.list.scrollToPosition(r.data.size() - 1);
                } else if (added > 0 && first != RecyclerView.NO_POSITION && lm != null) {
                    lm.scrollToPositionWithOffset(first + added, offset);
                }
            });
            if (r.data.isEmpty()) {
                StateView.empty(b.state, R.drawable.ic_chat, R.string.say_hello, 0);
            } else {
                StateView.hide(b.state);
            }
            ChatRepository.markRead(me, other);
            if (getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED)) {
                ChatRepository.markSeen(me, other);
            }
        });
        ChatRepository.seenBy(me, other).observe(this, adapter::setSeenAt);
        ChatRepository.pending().observe(this, adapter::setPending);
        b.list.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView rv, int dx, int dy) {
                if (dy < 0 && hasEarlier && !loadingEarlier && !rv.canScrollVertically(-1)) {
                    loadingEarlier = true;
                    Integer n = limit.getValue();
                    limit.setValue((n != null ? n : 0) + ChatRepository.PAGE);
                }
            }
        });
        SocialRepository.relation(me, other).observe(this, rel -> {
            blocked = rel == SocialRepository.Relation.BLOCKED;
            b.etInput.setEnabled(!blocked);
            b.etInput.setHint(blocked ? R.string.chat_blocked : R.string.write_message);
            b.btnPhoto.setEnabled(!blocked && !uploading);
            b.btnPhoto.setAlpha(blocked ? 0.4f : 1f);
            updateSend();
        });

        b.etInput.addTextChangedListener(new SimpleTextWatcher(this::updateSend));
        b.btnSend.setOnClickListener(v -> send());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (me != null && other != null) {
            ChatRepository.markSeen(me, other);
            Push.chatOpened(other, this);
        }
    }

    @Override
    protected void onPause() {
        Push.chatOpened(null, this);
        super.onPause();
    }

    private void sendPhoto(@Nullable Uri photo) {
        if (photo == null || blocked) {
            return;
        }
        uploading = true;
        b.btnPhoto.setEnabled(false);
        b.uploadProgress.setVisibility(View.VISIBLE);
        ChatRepository.sendPhoto(this, me, other, photo).addOnCompleteListener(this, t -> {
            uploading = false;
            b.btnPhoto.setEnabled(!blocked);
            b.uploadProgress.setVisibility(View.INVISIBLE);
            if (!t.isSuccessful()) {
                showError(t.getException());
            }
        });
    }

    private void updateSend() {
        String t = Ui.text(b.etInput);
        b.btnSend.setEnabled(!blocked && !t.isEmpty() && t.length() <= ChatRepository.MAX_MESSAGE_LENGTH);
    }

    private void send() {
        String text = Ui.text(b.etInput);
        if (text.isEmpty() || blocked) {
            return;
        }
        b.etInput.setText(null);
        Motion.tick(b.btnSend);
        ChatRepository.send(me, other, text).addOnFailureListener(this, e -> {
            showError(e);
            b.etInput.setText(text);
        });
    }
}
