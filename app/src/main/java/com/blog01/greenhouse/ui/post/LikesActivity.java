package com.blog01.greenhouse.ui.post;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;

import com.blog01.greenhouse.R;
import com.blog01.greenhouse.data.PostRepository;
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

/** Who liked a post. */
public class LikesActivity extends BaseActivity {
    private static final String EXTRA_KEY = "post_key";

    public static Intent intent(@NonNull Context context, @NonNull String postKey) {
        return new Intent(context, LikesActivity.class).putExtra(EXTRA_KEY, postKey);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String me = requireUid();
        String key = getIntent().getStringExtra(EXTRA_KEY);
        if (me == null || key == null) {
            finish();
            return;
        }
        ActivityListBinding b = ActivityListBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        setUpToolbar(b.toolbar);
        b.toolbar.setTitle(R.string.likes_title);
        RowAdapter adapter = new RowAdapter(row -> UserProfileActivity.open(this, row.id, me), null, null);
        b.list.setAdapter(adapter);

        LiveData<List<String>> likers = PostRepository.likers(key);
        UserRepository.Directory users = UserRepository.directory();
        MediatorLiveData<Boolean> joined = new MediatorLiveData<>();
        joined.addSource(likers, x -> joined.setValue(true));
        joined.addSource(users, x -> joined.setValue(true));
        joined.observe(this, x -> {
            List<String> ids = likers.getValue();
            if (ids == null) {
                return;
            }
            Map<String, User> u = users.resolve(ids);
            if (u == null) {
                return;
            }
            b.loading.setVisibility(View.GONE);
            List<Row> rows = new ArrayList<>();
            for (String id : ids) {
                if (u.containsKey(id)) {
                    rows.add(Row.person(id, u.get(id), getString(R.string.unknown_user)));
                }
            }
            adapter.submitList(rows);
            if (rows.isEmpty()) {
                StateView.empty(b.state, R.drawable.ic_favorite_border, R.string.no_likes, 0);
            } else {
                StateView.hide(b.state);
            }
        });
    }
}
