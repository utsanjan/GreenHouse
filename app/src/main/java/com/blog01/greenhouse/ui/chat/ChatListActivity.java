package com.blog01.greenhouse.ui.chat;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;

import com.blog01.greenhouse.R;
import com.blog01.greenhouse.data.ChatRepository;
import com.blog01.greenhouse.data.Resource;
import com.blog01.greenhouse.data.UserRepository;
import com.blog01.greenhouse.databinding.ActivityListBinding;
import com.blog01.greenhouse.model.ChatSummary;
import com.blog01.greenhouse.model.User;
import com.blog01.greenhouse.ui.common.BaseActivity;
import com.blog01.greenhouse.ui.common.Dialogs;
import com.blog01.greenhouse.ui.common.Row;
import com.blog01.greenhouse.ui.common.RowAdapter;
import com.blog01.greenhouse.ui.common.StateView;
import com.blog01.greenhouse.util.TimeText;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Your conversations, most recent first. */
public class ChatListActivity extends BaseActivity {

    public static Intent intent(@NonNull Context context) {
        return new Intent(context, ChatListActivity.class);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String me = requireUid();
        if (me == null) {
            return;
        }
        ActivityListBinding b = ActivityListBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        setUpToolbar(b.toolbar);
        b.toolbar.setTitle(R.string.messages);
        RowAdapter adapter = new RowAdapter(row -> startActivity(ChatActivity.intent(this, row.id)), null, null);
        adapter.setOnLongClick(row -> Dialogs.confirm(this, R.string.delete_conversation,
                getString(R.string.delete_conversation_message), R.string.delete,
                () -> ChatRepository.deleteConversation(me, row.id).addOnFailureListener(this::showError)));
        b.list.setAdapter(adapter);

        LiveData<Resource<List<ChatSummary>>> chats = ChatRepository.chats(me);
        UserRepository.Directory users = UserRepository.directory();
        MediatorLiveData<Boolean> joined = new MediatorLiveData<>();
        joined.addSource(chats, x -> joined.setValue(true));
        joined.addSource(users, x -> joined.setValue(true));
        joined.observe(this, x -> {
            Resource<List<ChatSummary>> r = chats.getValue();
            if (r == null) {
                return;
            }
            if (r.data == null) {
                b.loading.setVisibility(View.GONE);
                StateView.error(b.state, r.error, null);
                return;
            }
            List<String> others = new ArrayList<>();
            for (ChatSummary s : r.data) {
                others.add(s.otherUid);
            }
            Map<String, User> u = users.resolve(others);
            if (u == null) {
                return;
            }
            b.loading.setVisibility(View.GONE);
            List<Row> rows = new ArrayList<>();
            for (ChatSummary s : r.data) {
                User other = u.get(s.otherUid);
                if (other == null) {
                    continue;
                }
                String preview = me.equals(s.lastFrom) ? getString(R.string.you_said, s.lastMessage) : s.lastMessage;
                rows.add(new Row(s.otherUid, other, other.displayName(), preview,
                        TimeText.relative(this, s.timestamp), !s.read, null, null, null));
            }
            adapter.submitList(rows);
            if (rows.isEmpty()) {
                StateView.empty(b.state, R.drawable.ic_chat, R.string.no_messages, R.string.no_messages_message);
            } else {
                StateView.hide(b.state);
            }
        });
    }
}
