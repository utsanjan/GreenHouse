package com.blog01.greenhouse.ui.auth;

import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Animatable;
import android.graphics.drawable.Animatable2;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.blog01.greenhouse.R;
import com.blog01.greenhouse.databinding.ActivityResetPasswordBinding;
import com.blog01.greenhouse.ui.common.BaseActivity;
import com.blog01.greenhouse.ui.common.Ui;
import com.blog01.greenhouse.util.Validators;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseAuth;

public class ResetPasswordActivity extends BaseActivity {
    private static final String EXTRA_EMAIL = "email";
    private ActivityResetPasswordBinding b;

    public static Intent intent(@NonNull Context context, @Nullable String email) {
        return new Intent(context, ResetPasswordActivity.class).putExtra(EXTRA_EMAIL, email);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityResetPasswordBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        setUpToolbar(b.toolbar);
        b.toolbar.setTitle(R.string.reset_password);
        if (savedInstanceState == null) {
            b.etEmail.setText(getIntent().getStringExtra(EXTRA_EMAIL));
        }
        startIllustration();
        b.etEmail.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId != EditorInfo.IME_ACTION_SEND) return false;
            send();
            return true;
        });
        b.btnSend.setOnClickListener(v -> send());
    }

    /** Loops the illustration like the original GIF, with a short pause between plays. */
    private void startIllustration() {
        if (!(b.illustration.getDrawable() instanceof Animatable2)) return;
        Animatable2 art = (Animatable2) b.illustration.getDrawable();
        art.registerAnimationCallback(new Animatable2.AnimationCallback() {
            @Override
            public void onAnimationEnd(Drawable drawable) {
                b.illustration.postDelayed(replay, 300);
            }
        });
        art.start();
    }

    private final Runnable replay = () -> {
        if (!isFinishing() && b.illustration.getDrawable() instanceof Animatable) {
            ((Animatable) b.illustration.getDrawable()).start();
        }
    };

    @Override
    protected void onDestroy() {
        b.illustration.removeCallbacks(replay);
        if (b.illustration.getDrawable() instanceof Animatable2) {
            Animatable2 art = (Animatable2) b.illustration.getDrawable();
            art.clearAnimationCallbacks();
            art.stop();
        }
        super.onDestroy();
    }

    private void send() {
        String email = Ui.text(b.etEmail);
        if (!Validators.isValidEmail(email)) {
            b.etEmail.setError(getString(R.string.error_email_invalid));
            return;
        }
        Ui.hideKeyboard(b.getRoot());
        b.progress.setVisibility(View.VISIBLE);
        b.btnSend.setEnabled(false);
        FirebaseAuth.getInstance().sendPasswordResetEmail(email)
                .addOnCompleteListener(this, t -> {
                    b.progress.setVisibility(View.INVISIBLE);
                    b.btnSend.setEnabled(true);
                    if (!t.isSuccessful() && t.getException() instanceof com.google.firebase.FirebaseNetworkException) {
                        showError(t.getException());
                        return;
                    }
                    // Same answer whether or not the address has an account, so it can't be probed.
                    new MaterialAlertDialogBuilder(this)
                            .setTitle(R.string.reset_sent_title)
                            .setMessage(getString(R.string.reset_sent_message, email))
                            .setPositiveButton(R.string.ok, (d, w) -> finish())
                            .setCancelable(false)
                            .show();
                });
    }
}
