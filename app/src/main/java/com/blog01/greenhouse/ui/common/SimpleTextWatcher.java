package com.blog01.greenhouse.ui.common;

import android.text.Editable;
import android.text.TextWatcher;

import androidx.annotation.NonNull;

/** Runs a callback after every text change. */
public final class SimpleTextWatcher implements TextWatcher {
    private final Runnable onChange;

    public SimpleTextWatcher(@NonNull Runnable onChange) {
        this.onChange = onChange;
    }

    @Override
    public void beforeTextChanged(CharSequence s, int start, int count, int after) {
    }

    @Override
    public void onTextChanged(CharSequence s, int start, int before, int count) {
    }

    @Override
    public void afterTextChanged(Editable s) {
        onChange.run();
    }
}
