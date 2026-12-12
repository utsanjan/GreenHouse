package com.blog01.greenhouse.ui.post;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.blog01.greenhouse.model.Post;
import com.blog01.greenhouse.model.User;

import java.util.Objects;

/** A post as shown in a list: with its author's current profile and like state. */
public final class FeedItem {
    @NonNull public final Post post;
    @Nullable public final User author;
    public final int likeCount;
    public final boolean liked;

    public FeedItem(@NonNull Post post, @Nullable User author, int likeCount, boolean liked) {
        this.post = post;
        this.author = author;
        this.likeCount = likeCount;
        this.liked = liked;
    }

    @NonNull
    public String authorName() {
        if (author != null && !author.displayName().isEmpty()) {
            return author.displayName();
        }
        String name = User.clean(post.fullname);
        return name != null ? name : "";
    }

    @Nullable
    public String authorImage() {
        if (author != null && User.clean(author.profileimage) != null) {
            return author.profileimage;
        }
        return post.profileimage;
    }

    @Override
    public boolean equals(@Nullable Object o) {
        if (!(o instanceof FeedItem)) {
            return false;
        }
        FeedItem f = (FeedItem) o;
        return likeCount == f.likeCount && liked == f.liked && post.equals(f.post)
                && post.edited == f.post.edited && Objects.equals(author, f.author);
    }

    @Override
    public int hashCode() {
        return Objects.hash(post.key, likeCount, liked);
    }
}
