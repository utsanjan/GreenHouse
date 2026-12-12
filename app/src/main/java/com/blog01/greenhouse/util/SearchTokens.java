package com.blog01.greenhouse.util;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Words a profile can be found by. Each becomes a key under {@code Search/{word}/{uid}},
 * so the server can answer "names with a word starting with …" without anyone
 * downloading every profile.
 */
public final class SearchTokens {
    public static final int MAX_LENGTH = 40;

    private SearchTokens() {
    }

    /** Lower-case, accent-free words of the full name. */
    @NonNull
    public static Set<String> of(@Nullable String fullName) {
        Set<String> out = new LinkedHashSet<>();
        for (String word : UserSearch.fold(fullName).split("[^\\p{L}\\p{N}]+")) {
            if (!word.isEmpty()) {
                out.add(word.length() > MAX_LENGTH ? word.substring(0, MAX_LENGTH) : word);
            }
        }
        return out;
    }

    /** The word of a query to ask the server for: its first word, folded the same way. */
    @NonNull
    public static String queryWord(@Nullable String query) {
        Set<String> words = of(query);
        return words.isEmpty() ? "" : words.iterator().next();
    }
}
