package com.blog01.greenhouse.util;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Finds #hashtags and @mentions in posts and comments. */
public final class Hashtags {
    /** Longest tag kept in the index (the database rules allow up to this). */
    public static final int MAX_TAG = 40;
    /** Tags indexed per post; more are still shown as links, just not searchable. */
    public static final int MAX_TAGS_PER_POST = 10;

    // A tag or mention starts the text or follows something that isn't part of a word,
    // so "a#b" and "me@mail.com" don't count.
    private static final Pattern TAG = Pattern.compile("(?<![\\p{L}\\p{N}_&])#([\\p{L}\\p{N}_]+)");
    private static final Pattern MENTION = Pattern.compile("(?<![\\p{L}\\p{N}_.@])@([a-zA-Z0-9_.]{3,20})(?![a-zA-Z0-9_])");

    private Hashtags() {
    }

    /** A tag or mention's place in the text, and its normalized name. */
    public static final class Token {
        public final int start;
        public final int end;
        public final String name;
        public final boolean mention;

        Token(int start, int end, String name, boolean mention) {
            this.start = start;
            this.end = end;
            this.name = name;
            this.mention = mention;
        }
    }

    /** Tags and mentions in order of appearance. Tags that are only digits (like #1) aren't tags. */
    @NonNull
    public static List<Token> tokens(@Nullable CharSequence text) {
        List<Token> out = new ArrayList<>();
        if (text == null) {
            return out;
        }
        Matcher m = TAG.matcher(text);
        while (m.find()) {
            String tag = normalize(m.group(1));
            if (tag != null) {
                out.add(new Token(m.start(), m.end(), tag, false));
            }
        }
        m = MENTION.matcher(text);
        while (m.find()) {
            String name = m.group(1);
            // A trailing dot is usually the end of a sentence, not part of the username.
            int end = m.end();
            while (name.endsWith(".")) {
                name = name.substring(0, name.length() - 1);
                end--;
            }
            if (name.length() >= 3) {
                out.add(new Token(m.start(), end, name.toLowerCase(Locale.ROOT), true));
            }
        }
        out.sort((a, b) -> Integer.compare(a.start, b.start));
        return out;
    }

    /** The distinct tags to index for a post, at most {@link #MAX_TAGS_PER_POST}. */
    @NonNull
    public static Set<String> tags(@Nullable CharSequence text) {
        Set<String> out = new LinkedHashSet<>();
        for (Token t : tokens(text)) {
            if (!t.mention && out.size() < MAX_TAGS_PER_POST) {
                out.add(t.name);
            }
        }
        return out;
    }

    /** Lower-cased tag, or null if it's only digits or too long to index. */
    @Nullable
    public static String normalize(@Nullable String tag) {
        if (tag == null) {
            return null;
        }
        String t = tag.startsWith("#") ? tag.substring(1) : tag;
        t = t.toLowerCase(Locale.ROOT);
        if (t.isEmpty() || t.length() > MAX_TAG || t.matches("[0-9_]+")) {
            return null;
        }
        return t;
    }
}
