package com.blog01.greenhouse.ui.common;

import android.content.Context;
import android.graphics.Outline;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.inputmethod.InputMethodManager;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.blog01.greenhouse.R;
import com.blog01.greenhouse.data.UserRepository;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;
import com.google.firebase.database.DatabaseException;

import java.io.IOException;

/** Small view helpers. */
public final class Ui {
    private Ui() {
    }

    /** Turns an exception into a sentence a person can act on. */
    @NonNull
    public static String errorText(@NonNull Context context, @Nullable Exception e) {
        @StringRes int res;
        if (e instanceof FirebaseNetworkException || e instanceof IOException) {
            res = R.string.error_network;
        } else if (e instanceof FirebaseAuthInvalidUserException) {
            res = R.string.error_no_account;
        } else if (e instanceof FirebaseAuthInvalidCredentialsException) {
            res = R.string.error_wrong_credentials;
        } else if (e instanceof FirebaseAuthUserCollisionException) {
            res = R.string.error_email_in_use;
        } else if (e instanceof FirebaseAuthWeakPasswordException) {
            res = R.string.error_password_short;
        } else if (e instanceof FirebaseTooManyRequestsException) {
            res = R.string.error_too_many_requests;
        } else if (e instanceof FirebaseAuthRecentLoginRequiredException) {
            res = R.string.error_recent_login;
        } else if (e instanceof UserRepository.UsernameTakenException) {
            res = R.string.error_username_taken;
        } else if (e instanceof DatabaseException && String.valueOf(e.getMessage()).contains("ermission")) {
            res = R.string.error_permission;
        } else {
            res = R.string.error_generic;
        }
        return context.getString(res);
    }

    public static int dp(@NonNull Context context, float dp) {
        return Math.round(dp * context.getResources().getDisplayMetrics().density);
    }

    /** Widest that reading content gets on tablets and in landscape. */
    private static final int MAX_CONTENT_DP = 600;

    /** Keeps the view's content at most 600dp wide, centred, by growing its side padding. */
    public static void capWidth(@NonNull View view) {
        int left = view.getPaddingLeft();
        int right = view.getPaddingRight();
        int max = dp(view.getContext(), MAX_CONTENT_DP);
        view.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            int extra = Math.max(0, (r - l - left - right - max) / 2);
            if (v.getPaddingLeft() != left + extra) {
                v.post(() -> v.setPadding(left + extra, v.getPaddingTop(), right + extra, v.getPaddingBottom()));
            }
        });
    }

    /** Like {@link #capWidth}, for a card that is spaced from the screen edges by margins. */
    public static void capWidthByMargins(@NonNull View view) {
        ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) view.getLayoutParams();
        int left = lp.leftMargin;
        int right = lp.rightMargin;
        int max = dp(view.getContext(), MAX_CONTENT_DP);
        View parent = (View) view.getParent();
        parent.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            int extra = Math.max(0, (r - l - left - right - max) / 2);
            ViewGroup.MarginLayoutParams p = (ViewGroup.MarginLayoutParams) view.getLayoutParams();
            if (p.leftMargin != left + extra) {
                p.leftMargin = left + extra;
                p.rightMargin = right + extra;
                view.post(() -> view.setLayoutParams(p));
            }
        });
    }

    public static void hideKeyboard(@NonNull View view) {
        InputMethodManager imm = view.getContext().getSystemService(InputMethodManager.class);
        if (imm != null) {
            imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
        }
    }

    @NonNull
    public static String text(@NonNull TextView view) {
        CharSequence t = view.getText();
        return t == null ? "" : t.toString().trim();
    }

    public static void visible(@NonNull View view, boolean visible) {
        view.setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    /** Clips a view (and everything it draws) to a rounded rectangle. */
    public static void roundCorners(@NonNull View view, float radius) {
        view.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View v, Outline outline) {
                outline.setRoundRect(0, 0, v.getWidth(), v.getHeight(), radius);
            }
        });
        view.setClipToOutline(true);
    }

    /** Switches a button between the filled (gradient) and tonal (soft green) look. */
    public static void buttonStyle(@NonNull TextView button, boolean filled) {
        button.setBackgroundResource(filled ? R.drawable.btn_background : R.drawable.bg_tonal);
        button.setTextColor(androidx.core.content.ContextCompat.getColor(button.getContext(),
                filled ? android.R.color.white : R.color.tonal_text));
    }
}
