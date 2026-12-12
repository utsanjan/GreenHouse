package com.blog01.greenhouse.ui.account;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.app.NotificationManagerCompat;

import com.blog01.greenhouse.BuildConfig;
import com.blog01.greenhouse.R;
import com.blog01.greenhouse.data.AccountRepository;
import com.blog01.greenhouse.databinding.ActivityAccountBinding;
import com.blog01.greenhouse.databinding.DialogPasswordBinding;
import com.blog01.greenhouse.ui.auth.LoginActivity;
import com.blog01.greenhouse.ui.common.BaseActivity;
import com.blog01.greenhouse.ui.common.Dialogs;
import com.blog01.greenhouse.ui.common.Links;
import com.blog01.greenhouse.ui.common.ThemeMode;
import com.blog01.greenhouse.ui.common.Ui;
import com.blog01.greenhouse.ui.profile.EditProfileActivity;
import com.blog01.greenhouse.util.Validators;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseUser;

/** Settings: profile and account, appearance, notifications, about, sign-out and deleting the account. */
public class AccountActivity extends BaseActivity {
    private ActivityAccountBinding b;

    public static Intent intent(@NonNull Context context) {
        return new Intent(context, AccountActivity.class);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String me = requireUid();
        if (me == null) {
            return;
        }
        b = ActivityAccountBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        setUpToolbar(b.toolbar);
        FirebaseUser user = AccountRepository.current();
        b.email.setText(user != null ? user.getEmail() : null);
        b.version.setText(getString(R.string.version_text, getString(R.string.app_name), BuildConfig.VERSION_NAME));

        b.rowEditProfile.setOnClickListener(v -> startActivity(EditProfileActivity.edit(this)));
        b.rowTheme.setOnClickListener(v -> chooseTheme());
        b.rowNotifications.setOnClickListener(v -> openNotificationSettings());
        b.rowAbout.setOnClickListener(v -> startActivity(AboutActivity.intent(this)));
        b.rowPrivacy.setOnClickListener(v -> Links.open(this, Links.PRIVACY));
        showTheme();
        b.rowBlocked.setOnClickListener(v -> startActivity(BlockedUsersActivity.intent(this)));
        b.rowChangePassword.setOnClickListener(v -> changePassword());
        b.rowSignOut.setOnClickListener(v -> Dialogs.confirm(this, R.string.log_out_title, null, R.string.logout,
                this::signOut));
        b.rowDelete.setOnClickListener(v -> deleteAccount());
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Notifications may have been switched in the system settings meanwhile.
        b.notificationsValue.setText(NotificationManagerCompat.from(this).areNotificationsEnabled()
                ? R.string.notifications_on : R.string.notifications_off);
    }

    private void showTheme() {
        b.themeValue.setText(ThemeMode.label(ThemeMode.get(this)));
    }

    private void chooseTheme() {
        int current = ThemeMode.get(this);
        int checked = 0;
        for (int i = 0; i < ThemeMode.MODES.length; i++) {
            if (ThemeMode.MODES[i] == current) {
                checked = i;
            }
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.appearance)
                .setSingleChoiceItems(ThemeMode.labels(this), checked, (dialog, which) -> {
                    dialog.dismiss();
                    if (ThemeMode.MODES[which] != current) {
                        switchTheme(ThemeMode.MODES[which]);
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    /**
     * Recreating this visible screen in place would reuse its window, which then loses the
     * edge-to-edge layout; so it reopens itself instead, and the new screen applies the mode.
     */
    @SuppressWarnings("deprecation") // overridePendingTransition, only below Android 14
    private void switchTheme(int mode) {
        ThemeMode.save(this, mode);
        startActivity(intent(this).addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION));
        finish();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0);
        } else {
            overridePendingTransition(0, 0);
        }
    }

    /** Android keeps the on/off switches for each kind of notification; open them there. */
    private void openNotificationSettings() {
        Intent intent = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", getPackageName(), null)));
        }
    }

    private void changePassword() {
        DialogPasswordBinding d = DialogPasswordBinding.inflate(LayoutInflater.from(this));
        d.tilNew.setVisibility(View.VISIBLE);
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.change_password)
                .setView(d.getRoot())
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, null)
                .show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String current = d.etCurrent.getText() == null ? "" : d.etCurrent.getText().toString();
            String next = d.etNew.getText() == null ? "" : d.etNew.getText().toString();
            if (current.isEmpty()) {
                d.tilCurrent.setError(getString(R.string.error_password_required));
                return;
            }
            if (!Validators.isValidPassword(next)) {
                d.tilNew.setError(getString(R.string.error_password_short));
                return;
            }
            dialog.dismiss();
            setBusy(true);
            AccountRepository.changePassword(current, next)
                    .addOnSuccessListener(this, x -> {
                        setBusy(false);
                        showMessage(R.string.password_changed);
                    })
                    .addOnFailureListener(this, e -> {
                        setBusy(false);
                        showError(e);
                    });
        });
    }

    private void deleteAccount() {
        DialogPasswordBinding d = DialogPasswordBinding.inflate(LayoutInflater.from(this));
        d.message.setVisibility(View.VISIBLE);
        d.message.setText(R.string.delete_account_message);
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.delete_account)
                .setView(d.getRoot())
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, null)
                .show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String password = d.etCurrent.getText() == null ? "" : d.etCurrent.getText().toString();
            if (password.isEmpty()) {
                d.tilCurrent.setError(getString(R.string.error_password_required));
                return;
            }
            dialog.dismiss();
            setBusy(true);
            AccountRepository.deleteAccount(password)
                    .addOnSuccessListener(this, x -> {
                        AccountRepository.signOut();
                        openLogin();
                    })
                    .addOnFailureListener(this, e -> {
                        setBusy(false);
                        showError(e);
                    });
        });
    }

    private void setBusy(boolean busy) {
        b.progress.setVisibility(busy ? View.VISIBLE : View.INVISIBLE);
        Ui.visible(b.rowDelete, !busy);
    }

    private void signOut() {
        AccountRepository.signOut();
        openLogin();
    }

    private void openLogin() {
        startActivity(new Intent(this, LoginActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        finish();
    }
}
