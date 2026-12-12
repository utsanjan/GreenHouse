package com.blog01.greenhouse.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.view.inputmethod.EditorInfo;

import androidx.annotation.Nullable;

import com.blog01.greenhouse.R;
import com.blog01.greenhouse.data.AccountRepository;
import com.blog01.greenhouse.databinding.ActivityLoginBinding;
import com.blog01.greenhouse.ui.MainActivity;
import com.blog01.greenhouse.ui.common.BaseActivity;
import com.blog01.greenhouse.ui.common.Ui;
import com.blog01.greenhouse.util.Validators;
import com.google.firebase.auth.FirebaseAuth;

public class LoginActivity extends BaseActivity {
    private ActivityLoginBinding b;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (AccountRepository.current() != null) {
            openMain();
            return;
        }
        b = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());

        b.etPassword.setOnEditorActionListener((v, actionId, e) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                logIn();
                return true;
            }
            return false;
        });
        b.btnLogin.setOnClickListener(v -> logIn());
        b.btnRegister.setOnClickListener(v -> startActivity(new Intent(this, RegisterActivity.class)));
        b.btnForgot.setOnClickListener(v -> startActivity(
                ResetPasswordActivity.intent(this, Ui.text(b.etEmail))));
    }

    @Override
    protected boolean hasGreenStatusBar() {
        return false;
    }

    private void logIn() {
        String email = Ui.text(b.etEmail);
        String password = b.etPassword.getText() == null ? "" : b.etPassword.getText().toString();
        boolean ok = true;
        if (!Validators.isValidEmail(email)) {
            b.etEmail.setError(getString(R.string.error_email_invalid));
            ok = false;
        }
        if (password.isEmpty()) {
            b.etPassword.setError(getString(R.string.error_password_required));
            ok = false;
        }
        if (!ok) {
            return;
        }
        Ui.hideKeyboard(b.getRoot());
        setBusy(true);
        FirebaseAuth.getInstance().signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(this, r -> openMain())
                .addOnFailureListener(this, e -> {
                    setBusy(false);
                    showError(e);
                });
    }

    private void setBusy(boolean busy) {
        b.progress.setVisibility(busy ? android.view.View.VISIBLE : android.view.View.INVISIBLE);
        b.btnLogin.setEnabled(!busy);
        b.btnRegister.setEnabled(!busy);
    }

    private void openMain() {
        startActivity(new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        finish();
    }
}
