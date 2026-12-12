package com.blog01.greenhouse.ui.friends;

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
import com.google.android.material.tabs.TabLayout;

import java.text.Collator;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** A person's friends; for yourself also the friend requests you've received. */
public class FriendsActivity extends BaseActivity {
    private static final String EXTRA_UID = "uid";
    private static final String EXTRA_REQUESTS = "requests";

    private ActivityListBinding b;
    private RowAdapter adapter;
    private String me;
    private String uid;
    private boolean showRequests;
    private LiveData<Set<String>> friends;
    private LiveData<Set<String>> requests;
    private UserRepository.Directory users;

    public static Intent intent(@NonNull Context context, @NonNull String uid) {
        return new Intent(context, FriendsActivity.class).putExtra(EXTRA_UID, uid);
    }

    public static Intent requests(@NonNull Context context, @NonNull String me) {
        return intent(context, me).putExtra(EXTRA_REQUESTS, true);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        me = requireUid();
        uid = getIntent().getStringExtra(EXTRA_UID);
        if (me == null || uid == null) {
            finish();
            return;
        }
        b = ActivityListBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        setUpToolbar(b.toolbar);
        b.toolbar.setTitle(R.string.friends);
        boolean self = me.equals(uid);

        adapter = new RowAdapter(row -> UserProfileActivity.open(this, row.id, me),
                row -> SocialRepository.accept(me, row.id).addOnFailureListener(this::showError),
                row -> SocialRepository.decline(me, row.id).addOnFailureListener(this::showError));
        b.list.setAdapter(adapter);

        friends = SocialRepository.friends(uid);
        users = UserRepository.directory();
        MediatorLiveData<Boolean> joined = new MediatorLiveData<>();
        joined.addSource(friends, x -> joined.setValue(true));
        joined.addSource(users, x -> joined.setValue(true));
        if (self) {
            requests = SocialRepository.incomingRequests(me);
            joined.addSource(requests, x -> joined.setValue(true));
            b.tabs.setVisibility(View.VISIBLE);
            b.tabs.addTab(b.tabs.newTab().setText(R.string.friends));
            b.tabs.addTab(b.tabs.newTab().setText(R.string.requests));
            showRequests = getIntent().getBooleanExtra(EXTRA_REQUESTS, false);
            if (savedInstanceState != null) {
                showRequests = savedInstanceState.getBoolean(EXTRA_REQUESTS, showRequests);
            }
            TabLayout.Tab tab = b.tabs.getTabAt(showRequests ? 1 : 0);
            if (tab != null) {
                tab.select();
            }
            b.tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
                @Override
                public void onTabSelected(TabLayout.Tab t) {
                    showRequests = t.getPosition() == 1;
                    render();
                }

                @Override
                public void onTabUnselected(TabLayout.Tab t) {
                }

                @Override
                public void onTabReselected(TabLayout.Tab t) {
                }
            });
        }
        joined.observe(this, x -> render());
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(EXTRA_REQUESTS, showRequests);
    }

    private void render() {
        Set<String> ids = showRequests && requests != null ? requests.getValue() : friends.getValue();
        if (ids == null) {
            return;
        }
        Map<String, User> u = users.resolve(ids);
        if (u == null) {
            return;
        }
        b.loading.setVisibility(View.GONE);
        if (requests != null && requests.getValue() != null) {
            int n = requests.getValue().size();
            TabLayout.Tab tab = b.tabs.getTabAt(1);
            if (tab != null) {
                tab.setText(n > 0 ? getString(R.string.requests_count, n) : getString(R.string.requests));
            }
        }
        Collator collator = Collator.getInstance();
        List<Row> rows = new ArrayList<>();
        for (String id : ids) {
            User user = u.get(id);
            if (user == null) {
                continue;
            }
            Row row = Row.person(id, user, getString(R.string.unknown_user));
            rows.add(showRequests ? row.withActions(getString(R.string.accept), getString(R.string.decline)) : row);
        }
        rows.sort((x, y) -> collator.compare(x.title.toString(), y.title.toString()));
        adapter.submitList(rows);
        if (!rows.isEmpty()) {
            StateView.hide(b.state);
        } else if (showRequests) {
            StateView.empty(b.state, R.drawable.ic_person_add, R.string.no_requests, 0);
        } else {
            StateView.empty(b.state, R.drawable.ic_group, R.string.no_friends,
                    me.equals(uid) ? R.string.no_friends_message : 0);
        }
    }
}
