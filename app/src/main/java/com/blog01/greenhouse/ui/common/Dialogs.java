package com.blog01.greenhouse.ui.common;

import android.content.Context;
import android.view.LayoutInflater;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AlertDialog;
import androidx.core.util.Consumer;

import com.blog01.greenhouse.R;
import com.blog01.greenhouse.databinding.DialogTextInputBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/** Confirmation, text and choice dialogs. */
public final class Dialogs {
    private Dialogs() {
    }

    public static void confirm(@NonNull Context context, @StringRes int title, @Nullable CharSequence message,
                               @StringRes int action, @NonNull Runnable onConfirm) {
        new MaterialAlertDialogBuilder(context)
                .setTitle(title)
                .setMessage(message)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(action, (d, w) -> onConfirm.run())
                .show();
    }

    /** Asks for text (e.g. editing a post); the save button is disabled while it's blank or too long. */
    public static void editText(@NonNull Context context, @StringRes int title, @Nullable String initial,
                                int maxLength, @NonNull Consumer<String> onSave) {
        DialogTextInputBinding b = DialogTextInputBinding.inflate(LayoutInflater.from(context));
        b.tilText.setCounterMaxLength(maxLength);
        b.etText.setText(initial);
        if (initial != null) {
            b.etText.setSelection(initial.length());
        }
        AlertDialog dialog = new MaterialAlertDialogBuilder(context)
                .setTitle(title)
                .setView(b.getRoot())
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, (d, w) -> onSave.accept(Ui.text(b.etText)))
                .show();
        Runnable validate = () -> {
            String t = Ui.text(b.etText);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(!t.isEmpty() && t.length() <= maxLength);
        };
        b.etText.addTextChangedListener(new SimpleTextWatcher(validate));
        validate.run();
        b.etText.requestFocus();
    }

    /** Lets the user pick a report reason. */
    public static void reportReason(@NonNull Context context, @NonNull Consumer<String> onReason) {
        String[] reasons = context.getResources().getStringArray(R.array.report_reasons);
        new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.report_title)
                .setItems(reasons, (d, which) -> onReason.accept(reasons[which]))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }
}
