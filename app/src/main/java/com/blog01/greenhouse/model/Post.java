package com.blog01.greenhouse.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.blog01.greenhouse.util.LegacyDates;
import com.google.firebase.database.Exclude;
import com.google.firebase.database.IgnoreExtraProperties;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** A post under {@code Posts/{key}}. Public fields are mapped by Firebase. */
@IgnoreExtraProperties
public class Post {
    public String uid;
    public String description;
    /** Images of newer posts (up to 4). */
    public List<String> postimages;
    /** Single image of older posts. */
    public String postimage;
    /** Copied author details; only used if the author's profile can't be loaded. */
    public String fullname;
    public String profileimage;
    /** Legacy display date/time, e.g. "16-March-2024" and "09:27". */
    public String date;
    public String time;
    /** Server timestamp in ms for new posts; a small running number for old ones. */
    public long counter;
    public boolean edited;

    @Exclude public String key;
    @Exclude public long commentCount;

    public Post() {
    }

    @Exclude
    @NonNull
    public List<String> images() {
        if (postimages != null && !postimages.isEmpty()) {
            List<String> out = new ArrayList<>();
            for (String s : postimages) {
                if (s != null && !s.isEmpty()) {
                    out.add(s);
                }
            }
            return out;
        }
        if (postimage != null && !postimage.isEmpty()) {
            return Collections.singletonList(postimage);
        }
        return Collections.emptyList();
    }

    /** Creation time in ms, or 0 if unknown. */
    @Exclude
    public long createdAt() {
        if (counter > LegacyDates.MIN_EPOCH_MS) {
            return counter;
        }
        return LegacyDates.parse(date, time);
    }

    @Override
    public boolean equals(@Nullable Object o) {
        if (!(o instanceof Post)) {
            return false;
        }
        Post p = (Post) o;
        return counter == p.counter && commentCount == p.commentCount && Objects.equals(key, p.key)
                && Objects.equals(uid, p.uid) && Objects.equals(description, p.description)
                && Objects.equals(images(), p.images()) && Objects.equals(date, p.date)
                && Objects.equals(time, p.time);
    }

    @Override
    public int hashCode() {
        return Objects.hash(key, description, counter);
    }
}
