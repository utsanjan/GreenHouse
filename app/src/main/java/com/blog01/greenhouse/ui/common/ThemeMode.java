package com.blog01.greenhouse.ui.common;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AppCompatDelegate;

import com.blog01.greenhouse.R;

/** The app's light/dark choice, stored on this device and applied at startup. */
public final class ThemeMode {
    /** In the order the Appearance dialog lists them. */
    public static final int[] MODES = {
            AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM,
            AppCompatDelegate.MODE_NIGHT_NO,
            AppCompatDelegate.MODE_NIGHT_YES,
    };
    private static final int[] LABELS = {R.string.theme_system, R.string.theme_light, R.string.theme_dark};

    private static final String PREFS = "settings";
    private static final String KEY = "theme";

    private ThemeMode() {
    }

    public static int get(@NonNull Context context) {
        int mode = prefs(context).getInt(KEY, AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        for (int m : MODES) {
            if (m == mode) {
                return mode;
            }
        }
        return AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
    }

    /**
     * Saves the choice. It takes effect in the next screen created (see {@link #applyIfChanged});
     * other open screens are then recreated by AppCompat.
     */
    public static void save(@NonNull Context context, int mode) {
        prefs(context).edit().putInt(KEY, mode).apply();
    }

    /** Applies the saved choice if it differs from the current one. */
    public static void applyIfChanged(@NonNull Context context) {
        int mode = get(context);
        if (AppCompatDelegate.getDefaultNightMode() != mode) {
            AppCompatDelegate.setDefaultNightMode(mode);
        }
    }

    public static void apply(@NonNull Context context) {
        AppCompatDelegate.setDefaultNightMode(get(context));
    }

    @StringRes
    public static int label(int mode) {
        for (int i = 0; i < MODES.length; i++) {
            if (MODES[i] == mode) {
                return LABELS[i];
            }
        }
        return R.string.theme_system;
    }

    @NonNull
    public static CharSequence[] labels(@NonNull Context context) {
        CharSequence[] out = new CharSequence[LABELS.length];
        for (int i = 0; i < LABELS.length; i++) {
            out[i] = context.getString(LABELS[i]);
        }
        return out;
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
