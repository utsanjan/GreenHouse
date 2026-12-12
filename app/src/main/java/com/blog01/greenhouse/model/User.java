package com.blog01.greenhouse.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.firebase.database.Exclude;
import com.google.firebase.database.IgnoreExtraProperties;

import java.util.Objects;

/** A user profile under {@code Users/{uid}}. */
@IgnoreExtraProperties
public class User {
    public String username;
    public String fullname;
    public String status;
    public String dob;
    public String country;
    public String gender;
    public String relationshipstatus;
    public String profileimage;

    @Exclude public String uid;

    public User() {
    }

    /** Old accounts stored the placeholder "none" for unset fields. */
    @Exclude
    @Nullable
    public static String clean(@Nullable String value) {
        if (value == null) {
            return null;
        }
        String v = value.trim();
        return v.isEmpty() || v.equalsIgnoreCase("none") ? null : v;
    }

    @Exclude
    @NonNull
    public String displayName() {
        String name = clean(fullname);
        if (name != null) {
            return name;
        }
        String user = clean(username);
        return user != null ? user : "";
    }

    @Exclude
    @NonNull
    public User copy() {
        User u = new User();
        u.uid = uid;
        u.username = username;
        u.fullname = fullname;
        u.status = status;
        u.dob = dob;
        u.country = country;
        u.gender = gender;
        u.relationshipstatus = relationshipstatus;
        u.profileimage = profileimage;
        return u;
    }

    @Override
    public boolean equals(@Nullable Object o) {
        if (!(o instanceof User)) {
            return false;
        }
        User u = (User) o;
        return Objects.equals(uid, u.uid) && Objects.equals(username, u.username)
                && Objects.equals(fullname, u.fullname) && Objects.equals(status, u.status)
                && Objects.equals(profileimage, u.profileimage) && Objects.equals(country, u.country)
                && Objects.equals(dob, u.dob) && Objects.equals(gender, u.gender)
                && Objects.equals(relationshipstatus, u.relationshipstatus);
    }

    @Override
    public int hashCode() {
        return Objects.hash(uid, username, fullname);
    }
}
