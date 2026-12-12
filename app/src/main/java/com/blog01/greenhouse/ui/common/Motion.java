package com.blog01.greenhouse.ui.common;

import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.animation.OvershootInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.ActivityCompat;
import androidx.core.app.ActivityOptionsCompat;

import java.lang.ref.WeakReference;

/** Small motion helpers: tap feedback and shared-element screen transitions. */
public final class Motion {
    private static final String EXTRA_SHARED = "motion_shared";
    private static final long TRANSITION_TIMEOUT_MS = 600;

    private static WeakReference<View> offeredAvatar = new WeakReference<>(null);
    private static long offeredAt;

    private Motion() {
    }

    /** A springy scale-in, e.g. when a heart turns red. */
    public static void pop(@NonNull View view) {
        view.animate().cancel();
        view.setScaleX(0.6f);
        view.setScaleY(0.6f);
        view.animate().scaleX(1f).scaleY(1f).setDuration(320)
                .setInterpolator(new OvershootInterpolator(3f)).start();
    }

    /** A light confirmation tick. */
    public static void tick(@NonNull View view) {
        view.performHapticFeedback(Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                ? HapticFeedbackConstants.CONFIRM : HapticFeedbackConstants.VIRTUAL_KEY);
    }

    @NonNull
    public static String photoName(@NonNull String postKey) {
        return "photo_" + postKey;
    }

    @NonNull
    public static String avatarName(@NonNull String uid) {
        return "avatar_" + uid;
    }

    /** Starts a screen, morphing {@code shared} into the view with the same transition name there. */
    public static void start(@NonNull Activity from, @NonNull Intent intent, @Nullable View shared, @Nullable String name) {
        if (shared == null || name == null || !shared.isAttachedToWindow() || !shared.isShown()) {
            from.startActivity(intent);
            return;
        }
        shared.setTransitionName(name);
        intent.putExtra(EXTRA_SHARED, true);
        from.startActivity(intent, ActivityOptionsCompat.makeSceneTransitionAnimation(from, shared, name).toBundle());
    }

    /**
     * Call in onCreate of a screen that may be opened with {@link #start}: waits (briefly) for
     * {@link #ready} so the shared view has its content before the morph begins.
     */
    public static void postponeIfShared(@NonNull Activity activity, boolean firstCreate) {
        if (!firstCreate || !activity.getIntent().getBooleanExtra(EXTRA_SHARED, false)) {
            return;
        }
        ActivityCompat.postponeEnterTransition(activity);
        activity.getWindow().getDecorView().postDelayed(() -> ready(activity), TRANSITION_TIMEOUT_MS);
    }

    /** The shared view is ready; harmless when nothing was postponed. */
    public static void ready(@NonNull Activity activity) {
        ActivityCompat.startPostponedEnterTransition(activity);
    }

    /** Lists hand over the tapped avatar just before opening a profile. */
    public static void offerAvatar(@NonNull View avatar) {
        offeredAvatar = new WeakReference<>(avatar);
        offeredAt = SystemClock.uptimeMillis();
    }

    @Nullable
    public static View takeAvatar() {
        View v = offeredAvatar.get();
        offeredAvatar = new WeakReference<>(null);
        return v != null && SystemClock.uptimeMillis() - offeredAt < 1000 ? v : null;
    }

    /** The activity a view lives in, if any. */
    @Nullable
    public static Activity activityOf(@NonNull View view) {
        android.content.Context c = view.getContext();
        while (c instanceof android.content.ContextWrapper) {
            if (c instanceof Activity) {
                return (Activity) c;
            }
            c = ((android.content.ContextWrapper) c).getBaseContext();
        }
        return null;
    }
}
