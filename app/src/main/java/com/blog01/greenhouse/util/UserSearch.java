package com.blog01.greenhouse.util;

import androidx.annotation.Nullable;

import java.text.Normalizer;
import java.util.Locale;

/** Case- and accent-insensitive matching of a query against any word of a name or username. */
public final class UserSearch {
    private UserSearch() {
    }

    public static boolean matches(@Nullable String query, @Nullable String fullName, @Nullable String username) {
        String q = fold(query);
        if (q.isEmpty()) {
            return true;
        }
        return fold(fullName).contains(q) || fold(username).contains(q.replaceFirst("^@", ""));
    }

    static String fold(@Nullable String s) {
        if (s == null) {
            return "";
        }
        String n = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return n.toLowerCase(Locale.ROOT).trim();
    }
}
