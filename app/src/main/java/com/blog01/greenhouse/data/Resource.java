package com.blog01.greenhouse.data;

import androidx.annotation.Nullable;

/** A loaded value, or the error that prevented loading it. */
public final class Resource<T> {
    @Nullable public final T data;
    @Nullable public final String error;

    private Resource(@Nullable T data, @Nullable String error) {
        this.data = data;
        this.error = error;
    }

    public static <T> Resource<T> ok(T data) {
        return new Resource<>(data, null);
    }

    public static <T> Resource<T> fail(String error) {
        return new Resource<>(null, error);
    }
}
