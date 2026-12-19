package com.blog01.greenhouse.ui;

import android.Manifest;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.ContextCompat;
import com.blog01.greenhouse.push.Push;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.Nullable;
import androidx.annotation.OptIn;
import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.core.splashscreen.SplashScreen;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.blog01.greenhouse.R;
import com.blog01.greenhouse.ui.account.AboutActivity;
import com.blog01.greenhouse.ui.account.AccountActivity;
import com.blog01.greenhouse.data.AccountRepository;
import com.blog01.greenhouse.data.ChatRepository;
import com.blog01.greenhouse.data.Db;
import com.blog01.greenhouse.data.NotificationRepository;
import com.blog01.greenhouse.data.PostRepository;
import com.blog01.greenhouse.data.Resource;
import com.blog01.greenhouse.data.SocialRepository;
import com.blog01.greenhouse.data.UserRepository;
import com.blog01.greenhouse.databinding.ActivityMainBinding;
import com.blog01.greenhouse.databinding.NavigationHeaderBinding;
import com.blog01.greenhouse.model.User;
import com.blog01.greenhouse.ui.auth.LoginActivity;
import com.blog01.greenhouse.ui.chat.ChatListActivity;
import com.blog01.greenhouse.ui.common.BaseActivity;
import com.blog01.greenhouse.ui.common.Ui;
import com.blog01.greenhouse.ui.common.Dialogs;
import com.blog01.greenhouse.ui.common.Images;
import com.blog01.greenhouse.ui.common.Motion;
import com.blog01.greenhouse.ui.common.StateView;
import com.blog01.greenhouse.ui.friends.FriendsActivity;
import com.blog01.greenhouse.ui.notifications.NotificationsActivity;
import com.blog01.greenhouse.ui.post.FeedItem;
import com.blog01.greenhouse.ui.post.NewPostActivity;
import com.blog01.greenhouse.ui.post.PostActions;
import com.blog01.greenhouse.ui.post.PostAdapter;
import com.blog01.greenhouse.ui.post.PostFeed;
import com.blog01.greenhouse.ui.profile.EditProfileActivity;
import com.blog01.greenhouse.ui.profile.UserProfileActivity;
import com.blog01.greenhouse.ui.search.SearchActivity;
import com.google.android.material.badge.BadgeDrawable;
import com.google.android.material.badge.BadgeUtils;
import com.google.android.material.badge.ExperimentalBadgeUtils;

import java.util.List;
import java.util.Objects;

/** Home: the feed, with the original side drawer for everything else. */
public class MainActivity extends BaseActivity {

    public static class FeedViewModel extends ViewModel {
        final PostRepository.Feed source = PostRepository.feed();
        final LiveData<Resource<List<FeedItem>>> feed =
                PostFeed.build(source.posts, Objects.requireNonNull(AccountRepository.uid()));
    }

    private ActivityMainBinding b;
    private String me;
    private boolean checkingProfile;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        SplashScreen splash = SplashScreen.installSplashScreen(this);
        super.onCreate(savedInstanceState);
        me = requireUid();
        if (me == null) {
            return;
        }
        b = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());

        if (savedInstanceState == null) {
            // Accounts that never finished sign-up go to the setup screen first.
            checkingProfile = true;
            splash.setKeepOnScreenCondition(() -> checkingProfile);
            // Don't hold the splash for a slow network; the check still finishes in the background.
            b.getRoot().postDelayed(() -> checkingProfile = false, 1500);
            UserRepository.hasProfile(me).addOnCompleteListener(this, t -> {
                checkingProfile = false;
                if (t.isSuccessful() && Boolean.FALSE.equals(t.getResult())) {
                    startActivity(EditProfileActivity.setup(this));
                    finish();
                }
            });
        }

        // Older accounts: move private details out of the public profile, index the name for search.
        UserRepository.upgradeAccount(this, me);
        Push.register();
        askForNotifications();
        setUpDrawer();
        setUpFeed();
        setUpToolbarActions();
    }

    private final ActivityResultLauncher<String> notificationPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            });

    /** Asks once (Android 13+) whether GreenHouse may show notifications. */
    private void askForNotifications() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                || ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED) {
            return;
        }
        SharedPreferences prefs = getSharedPreferences("prompts", MODE_PRIVATE);
        if (!prefs.getBoolean("notifications_asked", false)) {
            prefs.edit().putBoolean("notifications_asked", true).apply();
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    @Override
    protected boolean drawsBehindNavigationBar() {
        return true; // the drawer and feed reach the bottom edge, under the gesture bar
    }

    @Override
    protected void onNavigationBarInset(int bottom) {
        if (b == null) {
            return;
        }
        int dp8 = Ui.dp(this, 8);
        b.list.setPadding(b.list.getPaddingLeft(), b.list.getPaddingTop(), b.list.getPaddingRight(),
                Ui.dp(this, 88) + bottom);
        ViewGroup.MarginLayoutParams fab = (ViewGroup.MarginLayoutParams) b.fabNewPost.getLayoutParams();
        fab.bottomMargin = Ui.dp(this, 16) + bottom;
        b.fabNewPost.setLayoutParams(fab);
        View footer = b.navigationView.findViewById(R.id.nav_footer);
        footer.setPadding(0, 0, 0, dp8 + bottom);
    }

    private void setUpDrawer() {
        DrawerLayout drawer = b.drawer;
        ActionBarDrawerToggle toggle = new ActionBarDrawerToggle(this, drawer, b.toolbar,
                R.string.drawer_open, R.string.drawer_close);
        drawer.addDrawerListener(toggle);
        toggle.syncState();
        b.navigationView.setCheckedItem(R.id.nav_home);

        NavigationHeaderBinding header = NavigationHeaderBinding.bind(b.navigationView.getHeaderView(0));
        UserRepository.user(me).observe(this, (User u) -> {
            Images.avatar(header.navProfileImage, u);
            header.navUserFullName.setText(u != null ? u.displayName() : "");
            String handle = u != null ? User.clean(u.username) : null;
            header.navUsername.setText(handle != null ? "@" + handle : null);
        });
        header.getRoot().setOnClickListener(v -> {
            // No photo morph here: the drawer slides away at the same time, which would leave
            // the photo floating on its own. Open it like the other drawer items.
            drawer.closeDrawers();
            UserProfileActivity.open(this, me, me);
        });
        b.navLogout.setOnClickListener(v -> {
            drawer.closeDrawer(GravityCompat.START);
            Dialogs.confirm(this, R.string.log_out_title, null, R.string.logout, this::signOut);
        });
        // Unread counts beside Friends (requests) and Messages.
        SocialRepository.incomingRequests(me).observe(this, set ->
                showCounter(R.id.nav_friends, set != null ? set.size() : 0));
        ChatRepository.unreadCount(me).observe(this, n -> showCounter(R.id.nav_messages, n != null ? n : 0));

        b.navigationView.setNavigationItemSelectedListener(item -> {
            int id = item.getItemId();
            drawer.closeDrawer(GravityCompat.START);
            if (id == R.id.nav_peoples) {
                startActivity(SearchActivity.intent(this));
            } else if (id == R.id.nav_friends) {
                startActivity(FriendsActivity.intent(this, me));
            } else if (id == R.id.nav_messages) {
                startActivity(ChatListActivity.intent(this));
            } else if (id == R.id.nav_settings) {
                startActivity(AccountActivity.intent(this));
            } else if (id == R.id.nav_about) {
                startActivity(AboutActivity.intent(this));
            }
            return false; // Home stays the checked item
        });

        // Back closes the drawer first.
        OnBackPressedCallback closeDrawer = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                drawer.closeDrawer(GravityCompat.START);
            }
        };
        getOnBackPressedDispatcher().addCallback(this, closeDrawer);
        drawer.addDrawerListener(new DrawerLayout.SimpleDrawerListener() {
            @Override
            public void onDrawerOpened(View drawerView) {
                closeDrawer.setEnabled(true);
            }

            @Override
            public void onDrawerClosed(View drawerView) {
                closeDrawer.setEnabled(false);
            }
        });
    }

    private void showCounter(int itemId, int count) {
        android.view.MenuItem item = b.navigationView.getMenu().findItem(itemId);
        View v = item != null ? item.getActionView() : null;
        if (v instanceof android.widget.TextView) {
            android.widget.TextView t = (android.widget.TextView) v;
            t.setVisibility(count > 0 ? View.VISIBLE : View.GONE);
            t.setText(count > 99 ? "99+" : String.valueOf(count));
            t.setContentDescription(getResources().getQuantityString(R.plurals.unread_count, count, count));
        }
    }

    private boolean fabExpanded = true;

    /** "+ New post" while at rest; just "+" while scrolling down through the feed. */
    private void expandFab(boolean expand) {
        if (expand == fabExpanded) {
            return;
        }
        fabExpanded = expand;
        android.transition.TransitionManager.beginDelayedTransition(b.coordinator,
                new android.transition.AutoTransition().setDuration(180));
        b.fabLabel.setVisibility(expand ? View.VISIBLE : View.GONE);
    }

    private android.animation.ObjectAnimator pulse;

    /** The placeholder cards gently pulse while the feed loads. */
    private void showSkeleton(boolean show) {
        if (show) {
            b.loading.setVisibility(View.VISIBLE);
            if (pulse == null) {
                pulse = android.animation.ObjectAnimator.ofFloat(b.loading, View.ALPHA, 1f, 0.55f);
                pulse.setDuration(750);
                pulse.setRepeatMode(android.animation.ValueAnimator.REVERSE);
                pulse.setRepeatCount(android.animation.ValueAnimator.INFINITE);
            }
            pulse.start();
        } else if (b.loading.getVisibility() == View.VISIBLE) {
            if (pulse != null) {
                pulse.cancel();
            }
            b.loading.animate().alpha(0f).setDuration(150)
                    .withEndAction(() -> b.loading.setVisibility(View.GONE)).start();
        }
    }

    private void setUpFeed() {
        FeedViewModel vm = new ViewModelProvider(this).get(FeedViewModel.class);
        PostAdapter adapter = new PostAdapter(new PostActions(this, me, null), false);
        b.list.setAdapter(adapter);
        b.fabNewPost.setOnClickListener(v -> startActivity(NewPostActivity.intent(this)));
        b.list.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(RecyclerView rv, int dx, int dy) {
                if (dy > 8) {
                    expandFab(false);
                } else if (dy < -8 || !rv.canScrollVertically(-1)) {
                    expandFab(true);
                }
                // Fetch the next page a few posts before the end, so scrolling never stalls.
                LinearLayoutManager lm = (LinearLayoutManager) rv.getLayoutManager();
                if (dy > 0 && lm != null && lm.findLastVisibleItemPosition() >= lm.getItemCount() - 5) {
                    vm.source.loadMore();
                }
            }
        });
        b.swipe.setColorSchemeResources(R.color.colorPrimaryDark);
        b.swipe.setOnRefreshListener(() -> {
            Motion.tick(b.swipe);
            vm.source.refresh().addOnCompleteListener(this, t -> {
                b.swipe.setRefreshing(false);
                if (!t.isSuccessful()) {
                    showError(t.getException());
                }
            });
        });

        showSkeleton(true);
        vm.feed.observe(this, r -> {
            showSkeleton(false);
            if (r.data == null) {
                StateView.error(b.state, r.error, null);
                return;
            }
            adapter.submitList(r.data);
            if (r.data.isEmpty()) {
                StateView.show(b.state, R.drawable.ic_home, getString(R.string.empty_feed_title),
                        getString(R.string.empty_feed_message), R.string.find_people,
                        () -> startActivity(SearchActivity.intent(this)));
            } else {
                StateView.hide(b.state);
            }
        });
    }

    @OptIn(markerClass = ExperimentalBadgeUtils.class)
    private void setUpToolbarActions() {
        b.toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.action_notifications) {
                startActivity(NotificationsActivity.intent(this));
            } else if (item.getItemId() == R.id.action_chats) {
                startActivity(ChatListActivity.intent(this));
            } else {
                return false;
            }
            return true;
        });
        BadgeDrawable notes = BadgeDrawable.create(this);
        BadgeDrawable chats = BadgeDrawable.create(this);
        for (BadgeDrawable badge : new BadgeDrawable[]{notes, chats}) {
            badge.setBackgroundColor(getColor(R.color.like_red));
            badge.setVisible(false);
        }
        BadgeUtils.attachBadgeDrawable(notes, b.toolbar, R.id.action_notifications);
        BadgeUtils.attachBadgeDrawable(chats, b.toolbar, R.id.action_chats);
        NotificationRepository.unreadCount(me).observe(this, n -> showBadge(notes, n));
        ChatRepository.unreadCount(me).observe(this, n -> showBadge(chats, n));
    }

    private static void showBadge(BadgeDrawable badge, @Nullable Integer n) {
        boolean show = n != null && n > 0;
        badge.setVisible(show);
        if (show) {
            badge.setNumber(n);
        }
    }

    private void signOut() {
        AccountRepository.signOut();
        startActivity(new Intent(this, LoginActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        finish();
    }
}
