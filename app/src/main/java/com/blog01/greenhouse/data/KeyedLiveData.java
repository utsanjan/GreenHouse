package com.blog01.greenhouse.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.MediatorLiveData;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseReference;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Watches {@code parent/{key}} for just the keys a screen asks for, instead of
 * downloading the whole parent. Call {@link #resolve} with the keys you need: it
 * starts any missing listeners and returns the values once all of them have loaded.
 * Listeners only run while the screen is observing, like {@link FirebaseLiveData}.
 */
public class KeyedLiveData<T> extends MediatorLiveData<Map<String, T>> {

    /** Turns one child snapshot into a value; null when it doesn't exist. */
    public interface Parser<T> {
        @Nullable
        T parse(@NonNull DataSnapshot snapshot);
    }

    private final DatabaseReference parent;
    private final Parser<T> parser;
    private final Map<String, T> values = new HashMap<>();
    private final Set<String> watched = new HashSet<>();
    private final Set<String> loaded = new HashSet<>();

    public KeyedLiveData(@NonNull DatabaseReference parent, @NonNull Parser<T> parser) {
        this.parent = parent;
        this.parser = parser;
    }

    /** Seeds a value already known (e.g. from a cache) so it shows without waiting. */
    protected void prime(@NonNull String key, @NonNull T value) {
        if (!loaded.contains(key)) {
            values.put(key, value);
            loaded.add(key);
        }
    }

    /**
     * Starts watching any of {@code keys} not watched yet. Returns the values when every
     * key has loaded (missing entries are simply absent), or null while some are pending;
     * the LiveData emits again when they arrive.
     */
    @Nullable
    public Map<String, T> resolve(@NonNull Collection<String> keys) {
        boolean ready = true;
        for (String key : keys) {
            if (key == null || key.isEmpty() || !validKey(key)) {
                continue;
            }
            if (watched.add(key)) {
                primeFromCache(key);
                addSource(new FirebaseLiveData(parent.child(key)), r -> {
                    loaded.add(key);
                    T value = r.snapshot != null ? parser.parse(r.snapshot) : null;
                    if (value != null) {
                        values.put(key, value);
                    } else if (r.error == null) {
                        values.remove(key);
                    }
                    setValue(Collections.unmodifiableMap(new HashMap<>(values)));
                });
            }
            if (!loaded.contains(key)) {
                ready = false;
            }
        }
        return ready ? Collections.unmodifiableMap(new HashMap<>(values)) : null;
    }

    /** Hook for subclasses that keep a cache. */
    protected void primeFromCache(@NonNull String key) {
    }

    private static boolean validKey(String key) {
        for (int i = 0; i < key.length(); i++) {
            char c = key.charAt(i);
            if (c == '.' || c == '#' || c == '$' || c == '[' || c == ']' || c == '/') {
                return false;
            }
        }
        return true;
    }
}
