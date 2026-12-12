package com.blog01.greenhouse.ui.common;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;

import androidx.annotation.NonNull;

import com.blog01.greenhouse.R;

/** The project's public pages, opened in the browser. */
public final class Links {
    private static final String REPO = "https://github.com/utsanjan/GreenHouse";
    public static final String SOURCE = REPO;
    public static final String PRIVACY = REPO + "/blob/master/docs/privacy-policy.md";
    public static final String LICENSE = REPO + "/blob/master/LICENSE";
    public static final String ISSUES = REPO + "/issues";

    private Links() {
    }

    public static void open(@NonNull BaseActivity activity, @NonNull String url) {
        try {
            activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            activity.showMessage(R.string.error_no_browser);
        }
    }
}
