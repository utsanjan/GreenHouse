package com.blog01.greenhouse.ui.profile;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.blog01.greenhouse.R;
import com.blog01.greenhouse.databinding.ActivityFragmentHostBinding;
import com.blog01.greenhouse.ui.common.BaseActivity;
import com.blog01.greenhouse.ui.common.Motion;

/** Someone else's profile, full screen. */
public class UserProfileActivity extends BaseActivity {
    private static final String EXTRA_UID = "uid";

    /** Opens a profile, yours or someone else's. */
    public static void open(@NonNull Activity from, @Nullable String uid, @NonNull String me) {
        if (uid == null) {
            return;
        }
        Motion.start(from, new Intent(from, UserProfileActivity.class).putExtra(EXTRA_UID, uid),
                Motion.takeAvatar(), Motion.avatarName(uid));
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String uid = getIntent().getStringExtra(EXTRA_UID);
        if (requireUid() == null || uid == null) {
            finish();
            return;
        }
        ActivityFragmentHostBinding b = ActivityFragmentHostBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        Motion.postponeIfShared(this, savedInstanceState == null);
        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.fragment_container, ProfileFragment.newInstance(uid, true))
                    .commit();
        }
    }
}
