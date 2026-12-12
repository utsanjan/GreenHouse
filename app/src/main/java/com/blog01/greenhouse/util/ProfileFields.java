package com.blog01.greenhouse.util;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.text.Collator;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;

/** The fixed formats behind the profile's date of birth and country fields. */
public final class ProfileFields {
    /** How a date of birth is shown and stored, e.g. "11 August 1999". */
    public static final DateTimeFormatter DOB = DateTimeFormatter.ofPattern("d MMMM uuuu", Locale.ENGLISH);

    /** Formats older profiles typed by hand; tried in order after ordinals and commas are removed. */
    private static final DateTimeFormatter[] LEGACY = {
            DOB,
            DateTimeFormatter.ofPattern("d MMM uuuu", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("MMMM d uuuu", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("MMM d uuuu", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("d-MMMM-uuuu", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("d-MMM-uuuu", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("uuuu-M-d", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("d/M/uuuu", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("d.M.uuuu", Locale.ENGLISH),
    };

    private ProfileFields() {
    }

    /** Reads a stored date of birth, or returns null if it isn't a date we understand. */
    @Nullable
    public static LocalDate parseDob(@Nullable String text) {
        if (text == null) {
            return null;
        }
        String s = text.trim()
                .replaceAll("(?i)(\\d)(st|nd|rd|th)\\b", "$1")
                .replace(",", " ")
                .replaceAll("\\s+", " ");
        if (s.isEmpty()) {
            return null;
        }
        // Month names are matched case-sensitively, so "august" becomes "August".
        StringBuilder titled = new StringBuilder(s.length());
        boolean start = true;
        for (char c : s.toCharArray()) {
            titled.append(start ? Character.toUpperCase(c) : Character.toLowerCase(c));
            start = !Character.isLetter(c);
        }
        for (DateTimeFormatter f : LEGACY) {
            try {
                return LocalDate.parse(titled, f.withResolverStyle(ResolverStyle.STRICT));
            } catch (DateTimeParseException ignored) {
                // try the next format
            }
        }
        return null;
    }

    /** Shows a stored date of birth in the fixed format, or as typed if it can't be read. */
    @NonNull
    public static String displayDob(@Nullable String text) {
        LocalDate d = parseDob(text);
        return d != null ? DOB.format(d) : text == null ? "" : text.trim();
    }

    /** Every country name, in English (as profiles have always stored it), sorted. */
    @NonNull
    public static List<String> countries() {
        Collator collator = Collator.getInstance(Locale.ENGLISH);
        collator.setStrength(Collator.PRIMARY);
        TreeSet<String> names = new TreeSet<>(collator);
        for (String code : Locale.getISOCountries()) {
            String name = new Locale.Builder().setRegion(code).build().getDisplayCountry(Locale.ENGLISH);
            if (!name.isEmpty() && !name.equals(code)) {
                names.add(name);
            }
        }
        return new ArrayList<>(names);
    }

    /** The list entry matching what was typed, ignoring case and accents, or null. */
    @Nullable
    public static String matchCountry(@Nullable String typed, @NonNull List<String> countries) {
        if (typed == null || typed.trim().isEmpty()) {
            return null;
        }
        Collator collator = Collator.getInstance(Locale.ENGLISH);
        collator.setStrength(Collator.PRIMARY);
        for (String c : countries) {
            if (collator.compare(c, typed.trim()) == 0) {
                return c;
            }
        }
        return null;
    }
}
