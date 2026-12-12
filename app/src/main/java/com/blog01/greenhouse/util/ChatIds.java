package com.blog01.greenhouse.util;

import androidx.annotation.NonNull;

/** A conversation id that is the same whichever of the two users computes it. */
public final class ChatIds {
    private ChatIds() {
    }

    @NonNull
    public static String of(@NonNull String a, @NonNull String b) {
        return a.compareTo(b) < 0 ? a + "_" + b : b + "_" + a;
    }
}
