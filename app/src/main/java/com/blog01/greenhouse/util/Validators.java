package com.blog01.greenhouse.util;

import androidx.annotation.Nullable;

import java.util.Locale;
import java.util.regex.Pattern;

/** Input rules shared by the sign-up and profile forms. */
public final class Validators {
    public static final int MIN_PASSWORD = 6;
    public static final int MAX_POST_LENGTH = 2000;
    public static final int MAX_COMMENT_LENGTH = 500;

    private static final Pattern USERNAME = Pattern.compile("[a-z0-9._]{3,20}");
    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");

    private Validators() {
    }

    /** Usernames are stored lower-case: 3–20 letters, digits, dots or underscores. */
    public static String normalizeUsername(@Nullable String raw) {
        return raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT).replaceFirst("^@", "");
    }

    /**
     * The username as a database key: Firebase keys can't contain '.', so it is stored
     * as ','. Use this for {@code Usernames/{key}}; the profile keeps the real name.
     */
    public static String usernameKey(@Nullable String raw) {
        return normalizeUsername(raw).replace('.', ',');
    }

    public static boolean isValidUsername(@Nullable String raw) {
        String u = normalizeUsername(raw);
        return USERNAME.matcher(u).matches() && !u.startsWith(".") && !u.endsWith(".");
    }

    public static boolean isValidEmail(@Nullable String email) {
        return email != null && EMAIL.matcher(email.trim()).matches();
    }

    public static boolean isValidPassword(@Nullable String password) {
        return password != null && password.length() >= MIN_PASSWORD;
    }
}
