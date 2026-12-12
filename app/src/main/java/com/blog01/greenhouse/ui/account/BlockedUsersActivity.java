package com.blog01.greenhouse.ui.account;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;

import com.blog01.greenhouse.R;
import com.blog01.greenhouse.data.SocialRepository;
import com.blog01.greenhouse.data.UserRepository;
import com.blog01.greenhouse.databinding.ActivityListBinding;
import com.blog01.greenhouse.model.User;
import com.blog01.greenhouse.ui.common.BaseActivity;
import com.blog01.greenhouse.ui.common.Row;
import com.blog01.greenhouse.ui.common.RowAdapter;
import com.blog01.greenhouse.ui.common.StateView;
import com.blog01.greenhouse.ui.profile.UserProfileActivity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** People you've blocked, with an Unblock button each. */
public class BlockedUsersActivity extends BaseActivity {

    public static Intent intent(@NonNull Context context) {
        return new Intent(context, BlockedUsersActivity.class);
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
        b.toolbar.setTitle(R.string.blocked_users);
        RowAdapter adapter = new RowAdapter(row -> UserProfileActivity.open(this, row.id, me),
                row -> SocialRepository.unblock(me, row.id).addOnFailureListener(this::showError), null);
        b.list.setAdapter(adapter);

        LiveData<Set<String>> blocked = SocialRepository.blocked(me);
        UserRepository.Directory users = UserRepository.directory();
        MediatorLiveData<Boolean> joined = new MediatorLiveData<>();
        joined.addSource(blocked, x -> joined.setValue(true));
        joined.addSource(users, x -> joined.setValue(true));
        joined.observe(this, x -> {
            Set<String> ids = blocked.getValue();
            if (ids == null) {
                return;
            }
            Map<String, User> u = users.resolve(ids);
            if (u == null) {
                return;
            }
            b.loading.setVisibility(View.GONE);
            List<Row> rows = new ArrayList<>();
            for (String id : SocialRepository.sorted(ids)) {
                rows.add(Row.person(id, u.get(id), getString(R.string.unknown_user))
                        .withActions(getString(R.string.unblock), null));
            }
            adapter.submitList(rows);
            if (rows.isEmpty()) {
                StateView.empty(b.state, R.drawable.ic_block, R.string.no_blocked, R.string.no_blocked_message);
            } else {
                StateView.hide(b.state);
            }
        });
    }
}
