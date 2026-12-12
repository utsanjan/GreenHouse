package com.blog01.greenhouse.ui.common;

import android.view.View;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.blog01.greenhouse.R;
import com.blog01.greenhouse.databinding.ViewStateBinding;

/** Empty and error placeholders for lists. */
public final class StateView {
    private StateView() {
    }

    public static void hide(@NonNull ViewStateBinding s) {
        s.getRoot().setVisibility(View.GONE);
    }

    public static void empty(@NonNull ViewStateBinding s, @DrawableRes int icon, @StringRes int title,
                             @StringRes int message) {
        show(s, icon, s.getRoot().getContext().getString(title),
                message == 0 ? null : s.getRoot().getContext().getString(message), 0, null);
    }

    public static void error(@NonNull ViewStateBinding s, @Nullable String detail, @Nullable Runnable retry) {
        show(s, R.drawable.ic_broken_image, s.getRoot().getContext().getString(R.string.error_load),
                detail, retry != null ? R.string.retry : 0, retry);
    }

    public static void show(@NonNull ViewStateBinding s, @DrawableRes int icon, @NonNull String title,
                            @Nullable String message, @StringRes int action, @Nullable Runnable onAction) {
        s.getRoot().setVisibility(View.VISIBLE);
        s.stateIcon.setImageResource(icon);
        s.stateTitle.setText(title);
        s.stateMessage.setText(message);
        Ui.visible(s.stateMessage, message != null);
        Ui.visible(s.stateAction, action != 0);
        if (action != 0) {
            s.stateAction.setText(action);
            s.stateAction.setOnClickListener(v -> {
                if (onAction != null) {
                    onAction.run();
                }
            });
        }
    }
}
