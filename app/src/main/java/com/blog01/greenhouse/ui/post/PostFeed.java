package com.blog01.greenhouse.ui.post;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;

import com.blog01.greenhouse.data.PostRepository;
import com.blog01.greenhouse.data.Resource;
import com.blog01.greenhouse.data.SocialRepository;
import com.blog01.greenhouse.data.UserRepository;
import com.blog01.greenhouse.model.Post;
import com.blog01.greenhouse.model.User;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Joins posts with their authors, likes and the viewer's block list. */
public final class PostFeed {
    private PostFeed() {
    }

    public static LiveData<Resource<List<FeedItem>>> build(@NonNull LiveData<Resource<List<Post>>> posts,
                                                           @NonNull String me) {
        MediatorLiveData<Resource<List<FeedItem>>> out = new MediatorLiveData<>();
        UserRepository.Directory users = UserRepository.directory();
        PostRepository.Likes likes = PostRepository.likes();
        LiveData<Set<String>> blocked = SocialRepository.blocked(me);
        Runnable emit = () -> {
            Resource<List<Post>> p = posts.getValue();
            if (p == null) {
                return;
            }
            if (p.data == null) {
                out.setValue(Resource.fail(p.error));
                return;
            }
            List<String> authors = new ArrayList<>();
            List<String> keys = new ArrayList<>();
            for (Post post : p.data) {
                authors.add(post.uid);
                keys.add(post.key);
            }
            Map<String, User> u = users.resolve(authors);
            Map<String, Set<String>> l = likes.resolve(keys);
            if (u == null || l == null) {
                return; // wait for authors and like counts so nothing flickers in
            }
            Set<String> b = blocked.getValue();
            List<FeedItem> items = new ArrayList<>();
            for (Post post : p.data) {
                if (b != null && b.contains(post.uid)) {
                    continue;
                }
                Set<String> likers = l != null ? l.get(post.key) : null;
                if (likers == null) {
                    likers = Collections.emptySet();
                }
                items.add(new FeedItem(post, u.get(post.uid), likers.size(), likers.contains(me)));
            }
            out.setValue(Resource.ok(items));
        };
        out.addSource(posts, x -> emit.run());
        out.addSource(users, x -> emit.run());
        out.addSource(likes, x -> emit.run());
        out.addSource(blocked, x -> emit.run());
        return out;
    }
}
