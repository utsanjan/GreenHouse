package com.blog01.greenhouse.ui.profile;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModel;

import com.blog01.greenhouse.data.AccountRepository;
import com.blog01.greenhouse.data.PostRepository;
import com.blog01.greenhouse.data.Resource;
import com.blog01.greenhouse.data.SocialRepository;
import com.blog01.greenhouse.data.UserRepository;
import com.blog01.greenhouse.model.User;
import com.blog01.greenhouse.ui.post.FeedItem;
import com.blog01.greenhouse.ui.post.PostFeed;

import java.util.List;
import java.util.Objects;
import java.util.Set;

public class ProfileViewModel extends ViewModel {
    final String uid;
    final String me;
    final LiveData<User> user;
    final LiveData<SocialRepository.Relation> relation;
    final LiveData<Resource<List<FeedItem>>> posts;
    final LiveData<Set<String>> friends;

    public ProfileViewModel(@NonNull SavedStateHandle saved) {
        uid = Objects.requireNonNull(saved.get(ProfileFragment.ARG_UID));
        me = Objects.requireNonNull(AccountRepository.uid());
        user = UserRepository.profile(uid);
        relation = SocialRepository.relation(me, uid);
        posts = PostFeed.build(PostRepository.byUser(uid), me);
        friends = SocialRepository.friends(uid);
    }
}
