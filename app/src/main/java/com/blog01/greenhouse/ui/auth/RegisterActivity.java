package com.blog01.greenhouse.ui.auth;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.Nullable;

import com.blog01.greenhouse.R;
import com.blog01.greenhouse.databinding.ActivityRegisterBinding;
import com.blog01.greenhouse.ui.common.BaseActivity;
import com.blog01.greenhouse.ui.common.Ui;
import com.blog01.greenhouse.ui.profile.EditProfileActivity;
import com.blog01.greenhouse.util.Validators;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class RegisterActivity extends BaseActivity {
    private ActivityRegisterBinding b;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        b = ActivityRegisterBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        b.btnRegister.setOnClickListener(v -> register());
        b.btnHaveAccount.setOnClickListener(v -> finish());
    }

    @Override
    protected boolean hasGreenStatusBar() {
        return false;
    }

    private void register() {
        String email = Ui.text(b.etEmail);
        String password = b.etPassword.getText() == null ? "" : b.etPassword.getText().toString();
        String confirm = b.etConfirm.getText() == null ? "" : b.etConfirm.getText().toString();
        boolean ok = true;
        if (!Validators.isValidEmail(email)) {
            b.etEmail.setError(getString(R.string.error_email_invalid));
            ok = false;
        }
        if (!Validators.isValidPassword(password)) {
            b.etPassword.setError(getString(R.string.error_password_short));
            ok = false;
        }
        if (!password.equals(confirm)) {
            b.etConfirm.setError(getString(R.string.error_password_mismatch));
            ok = false;
        }
        if (!ok) {
            return;
        }
        Ui.hideKeyboard(b.getRoot());
        setBusy(true);
        FirebaseAuth.getInstance().createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(this, r -> {
                    FirebaseUser user = r.getUser();
                    if (user != null) {
                        user.sendEmailVerification();
                    }
                    startActivity(EditProfileActivity.setup(this));
                    finishAffinity();
                })
                .addOnFailureListener(this, e -> {
                    setBusy(false);
                    showError(e);
                });
    }

    private void setBusy(boolean busy) {
        b.progress.setVisibility(busy ? View.VISIBLE : View.INVISIBLE);
        b.btnRegister.setEnabled(!busy);
    }
}
