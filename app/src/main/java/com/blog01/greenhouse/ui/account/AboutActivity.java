package com.blog01.greenhouse.ui.account;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.blog01.greenhouse.BuildConfig;
import com.blog01.greenhouse.R;
import com.blog01.greenhouse.databinding.ActivityAboutBinding;
import com.blog01.greenhouse.ui.common.BaseActivity;
import com.blog01.greenhouse.ui.common.Links;

/** The app's name, version, and links to its policy, license, source and issue tracker. */
public class AboutActivity extends BaseActivity {

    public static Intent intent(@NonNull Context context) {
        return new Intent(context, AboutActivity.class);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ActivityAboutBinding b = ActivityAboutBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        setUpToolbar(b.toolbar);
        b.version.setText(getString(R.string.version_label, BuildConfig.VERSION_NAME));
        b.rowPrivacy.setOnClickListener(v -> Links.open(this, Links.PRIVACY));
        b.rowLicense.setOnClickListener(v -> Links.open(this, Links.LICENSE));
        b.rowSource.setOnClickListener(v -> Links.open(this, Links.SOURCE));
        b.rowReport.setOnClickListener(v -> Links.open(this, Links.ISSUES));
    }
}
