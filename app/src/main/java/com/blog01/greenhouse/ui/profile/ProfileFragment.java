package com.blog01.greenhouse.ui.profile;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.ConcatAdapter;

import com.blog01.greenhouse.R;
import com.blog01.greenhouse.data.Db;
import com.blog01.greenhouse.data.SocialRepository;
import com.blog01.greenhouse.data.SocialRepository.Relation;
import com.blog01.greenhouse.databinding.FragmentProfileBinding;
import com.blog01.greenhouse.model.User;
import com.blog01.greenhouse.ui.account.AccountActivity;
import com.blog01.greenhouse.ui.chat.ChatActivity;
import com.blog01.greenhouse.ui.common.BaseActivity;
import com.blog01.greenhouse.ui.common.Ui;
import com.blog01.greenhouse.ui.common.Dialogs;
import com.blog01.greenhouse.ui.friends.FriendsActivity;
import com.blog01.greenhouse.ui.post.PostActions;
import com.blog01.greenhouse.ui.post.PostAdapter;

import java.util.Collections;

/** A person's profile card and posts: yours or someone else's. */
public class ProfileFragment extends Fragment {
    static final String ARG_UID = "uid";
    private static final String ARG_UP = "show_up";

    private FragmentProfileBinding b;
    private ProfileViewModel vm;
    private BaseActivity activity;

    public static ProfileFragment newInstance(@NonNull String uid, boolean showUp) {
        ProfileFragment f = new ProfileFragment();
        Bundle args = new Bundle();
        args.putString(ARG_UID, uid);
        args.putBoolean(ARG_UP, showUp);
        f.setArguments(args);
        return f;
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        b = FragmentProfileBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        activity = (BaseActivity) requireActivity();
        vm = new ViewModelProvider(this).get(ProfileViewModel.class);
        boolean self = vm.uid.equals(vm.me);

        if (requireArguments().getBoolean(ARG_UP)) {
            b.toolbar.setNavigationIcon(R.drawable.ic_arrow_back);
            b.toolbar.setNavigationContentDescription(R.string.navigate_up);
            b.toolbar.setNavigationOnClickListener(v -> activity.getOnBackPressedDispatcher().onBackPressed());
        }
        b.toolbar.inflateMenu(self ? R.menu.menu_profile_own : R.menu.menu_profile_other);
        b.toolbar.setOnMenuItemClickListener(item -> onMenu(item.getItemId()));

        ProfileHeaderAdapter header = new ProfileHeaderAdapter(new ProfileHeaderAdapter.Listener() {
            @Override
            public void onPrimary(@NonNull Relation r) {
                primary(r);
            }

            @Override
            public void onSecondary(@NonNull Relation r) {
                SocialRepository.decline(vm.me, vm.uid).addOnFailureListener(activity::showError);
            }

            @Override
            public void onMessage() {
                startActivity(ChatActivity.intent(requireContext(), vm.uid));
            }

            @Override
            public void onFriends() {
                startActivity(FriendsActivity.intent(requireContext(), vm.uid));
            }

            @Override
            public void onPosts() {
                b.list.smoothScrollToPosition(1);
            }

            @Override
            public void onAvatar() {
                if (self) {
                    startActivity(EditProfileActivity.edit(requireContext()));
                }
            }
        });
        Ui.capWidth(b.list); // the fragment's list isn't part of the activity layout
        PostAdapter posts = new PostAdapter(new PostActions(activity, vm.me, null), false);
        b.list.setAdapter(new ConcatAdapter(header, posts));
        b.swipe.setColorSchemeResources(R.color.colorPrimaryDark);
        b.swipe.setOnRefreshListener(() -> Db.ref(Db.POSTS).orderByChild(Db.UID).equalTo(vm.uid).get()
                .addOnCompleteListener(t -> {
                    if (b != null) {
                        b.swipe.setRefreshing(false);
                    }
                }));

        vm.user.observe(getViewLifecycleOwner(), u -> {
            b.loading.setVisibility(View.GONE);
            header.setUser(u);
            String handle = u != null ? User.clean(u.username) : null;
            b.toolbar.setTitle(handle != null ? "@" + handle : (u != null ? u.displayName() : ""));
        });
        vm.relation.observe(getViewLifecycleOwner(), r -> {
            header.setRelation(r);
            updateMenu(r);
            // Blocked people's posts aren't shown.
            if (r == Relation.BLOCKED) {
                posts.submitList(Collections.emptyList());
            }
        });
        vm.friends.observe(getViewLifecycleOwner(), f -> header.setCounts(-1, f.size()));
        vm.posts.observe(getViewLifecycleOwner(), r -> {
            if (r.data == null) {
                activity.showMessage(R.string.error_load);
                return;
            }
            header.setCounts(r.data.size(), -1);
            if (vm.relation.getValue() != Relation.BLOCKED) {
                posts.submitList(r.data);
            }
        });
        b.state.getRoot().setVisibility(View.GONE);
    }

    private void primary(Relation r) {
        switch (r) {
            case SELF:
                startActivity(EditProfileActivity.edit(requireContext()));
                break;
            case NONE:
                SocialRepository.sendRequest(vm.me, vm.uid)
                        .addOnSuccessListener(v -> activity.showMessage(R.string.request_sent))
                        .addOnFailureListener(activity::showError);
                break;
            case REQUEST_SENT:
                SocialRepository.cancelRequest(vm.me, vm.uid).addOnFailureListener(activity::showError);
                break;
            case REQUEST_RECEIVED:
                SocialRepository.accept(vm.me, vm.uid).addOnFailureListener(activity::showError);
                break;
            case FRIENDS:
                confirmUnfriend();
                break;
            case BLOCKED:
                SocialRepository.unblock(vm.me, vm.uid).addOnFailureListener(activity::showError);
                break;
        }
    }

    private void confirmUnfriend() {
        Dialogs.confirm(requireContext(), R.string.unfriend_title, getString(R.string.unfriend_message, name()),
                R.string.unfriend, () -> SocialRepository.unfriend(vm.me, vm.uid)
                        .addOnFailureListener(activity::showError));
    }

    private String name() {
        User u = vm.user.getValue();
        return u != null ? u.displayName() : getString(R.string.unknown_user);
    }

    private void updateMenu(@Nullable Relation r) {
        Menu m = b.toolbar.getMenu();
        if (m.findItem(R.id.action_block) == null) {
            return; // own profile
        }
        m.findItem(R.id.action_unfriend).setVisible(r == Relation.FRIENDS);
        m.findItem(R.id.action_block).setVisible(r != Relation.BLOCKED);
        m.findItem(R.id.action_unblock).setVisible(r == Relation.BLOCKED);
    }

    private boolean onMenu(int id) {
        if (id == R.id.action_edit) {
            startActivity(EditProfileActivity.edit(requireContext()));
        } else if (id == R.id.action_settings) {
            startActivity(AccountActivity.intent(requireContext()));
        } else if (id == R.id.action_unfriend) {
            confirmUnfriend();
        } else if (id == R.id.action_block) {
            PostActions.block(activity, vm.me, vm.uid, name());
        } else if (id == R.id.action_unblock) {
            SocialRepository.unblock(vm.me, vm.uid).addOnFailureListener(activity::showError);
        } else if (id == R.id.action_report) {
            Dialogs.reportReason(requireContext(), reason -> SocialRepository.report(vm.me, vm.uid, null, reason)
                    .addOnSuccessListener(v -> activity.showMessage(R.string.report_sent))
                    .addOnFailureListener(activity::showError));
        } else {
            return false;
        }
        return true;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }
}
