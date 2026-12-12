package com.blog01.greenhouse.ui.profile;

import android.content.Context;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.AbsoluteSizeSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.TypefaceSpan;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.blog01.greenhouse.R;
import com.blog01.greenhouse.data.SocialRepository.Relation;
import com.blog01.greenhouse.databinding.ItemProfileHeaderBinding;
import com.blog01.greenhouse.model.User;
import com.blog01.greenhouse.ui.common.Images;
import com.blog01.greenhouse.ui.common.Motion;
import com.blog01.greenhouse.ui.common.Ui;


/** The top of a profile: picture, name, bio, counts and the friend / message buttons. */
final class ProfileHeaderAdapter extends RecyclerView.Adapter<ProfileHeaderAdapter.VH> {

    interface Listener {
        void onPrimary(@NonNull Relation relation);

        void onSecondary(@NonNull Relation relation);

        void onMessage();

        void onFriends();

        void onPosts();

        void onAvatar();
    }

    private final Listener listener;
    @Nullable private User user;
    @Nullable private Relation relation;
    private int postCount = -1;
    private int friendCount = -1;

    ProfileHeaderAdapter(Listener listener) {
        this.listener = listener;
    }

    void setUser(@Nullable User user) {
        this.user = user;
        notifyItemChanged(0);
    }

    void setRelation(@Nullable Relation relation) {
        this.relation = relation;
        notifyItemChanged(0);
    }

    void setCounts(int posts, int friends) {
        if (posts >= 0) {
            postCount = posts;
        }
        if (friends >= 0) {
            friendCount = friends;
        }
        notifyItemChanged(0);
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(ItemProfileHeaderBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public int getItemCount() {
        return 1;
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        ItemProfileHeaderBinding b = h.b;
        Context c = b.getRoot().getContext();
        User u = user;
        if (u != null && u.uid != null) {
            // Morph target for the avatar tapped on the previous screen.
            b.avatar.setTransitionName(Motion.avatarName(u.uid));
            Images.avatar(b.avatar, u, () -> {
                android.app.Activity a = Motion.activityOf(b.avatar);
                if (a != null) {
                    Motion.ready(a);
                }
            });
        } else {
            Images.avatar(b.avatar, u);
        }
        b.name.setText(u != null ? u.displayName() : "");
        String handle = u != null ? User.clean(u.username) : null;
        show(b.username, handle != null ? "@" + handle : null);
        show(b.status, u != null ? User.clean(u.status) : null);
        show(b.country, u != null ? User.clean(u.country) : null);
        String dob = u != null ? User.clean(u.dob) : null;
        show(b.dob, dob != null ? c.getString(R.string.born_on, dob) : null);
        show(b.gender, u != null ? User.clean(u.gender) : null);
        show(b.relationship, u != null ? User.clean(u.relationshipstatus) : null);
        b.avatar.setOnClickListener(v -> listener.onAvatar());

        boolean blocked = relation == Relation.BLOCKED;
        // Number over label, e.g. "2 / Posts".
        b.postCount.setText(stat(c, postCount, R.plurals.post_label));
        b.friendCount.setText(stat(c, friendCount, R.plurals.friend_label));
        b.postCount.setOnClickListener(v -> listener.onPosts());
        b.friendCount.setOnClickListener(v -> listener.onFriends());
        String header = blocked ? c.getString(R.string.posts_hidden_blocked)
                : postCount == 0 ? c.getString(R.string.no_posts_yet) : c.getString(R.string.posts);
        b.postsHeader.setText(header);

        Relation r = relation;
        Ui.visible(b.btnPrimary, r != null);
        Ui.visible(b.btnSecondary, r == Relation.REQUEST_RECEIVED);
        Ui.visible(b.btnMessage, r == Relation.NONE || r == Relation.FRIENDS || r == Relation.REQUEST_SENT);
        if (r != null) {
            int label;
            switch (r) {
                case SELF:
                    label = R.string.edit_profile;
                    break;
                case FRIENDS:
                    label = R.string.friends_check;
                    break;
                case REQUEST_SENT:
                    label = R.string.cancel_request;
                    break;
                case REQUEST_RECEIVED:
                    label = R.string.accept;
                    break;
                case BLOCKED:
                    label = R.string.unblock_user;
                    break;
                default:
                    label = R.string.add_friend;
            }
            b.btnPrimary.setText(label);
            // One filled button: the action that moves things forward. Undo-style actions are tonal.
            boolean forward = r == Relation.SELF || r == Relation.NONE || r == Relation.REQUEST_RECEIVED;
            Ui.buttonStyle(b.btnPrimary, forward);
            Ui.buttonStyle(b.btnMessage, r == Relation.FRIENDS);
            b.btnPrimary.setOnClickListener(v -> listener.onPrimary(r));
            b.btnSecondary.setText(R.string.decline);
            b.btnSecondary.setOnClickListener(v -> listener.onSecondary(r));
        }
        b.btnMessage.setOnClickListener(v -> listener.onMessage());
    }

    private static CharSequence stat(Context c, int count, int labelPlural) {
        String number = count < 0 ? "–" : String.valueOf(count);
        SpannableStringBuilder sb = new SpannableStringBuilder(number);
        int end = sb.length();
        sb.setSpan(new AbsoluteSizeSpan(20, true), 0, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new TypefaceSpan("sans-serif-medium"), 0, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new ForegroundColorSpan(ContextCompat.getColor(c, R.color.text_dark)), 0, end,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.append('\n').append(c.getResources().getQuantityString(labelPlural, Math.max(count, 0)));
        return sb;
    }

    private static void show(TextView view, @Nullable String text) {
        view.setText(text);
        Ui.visible(view, text != null);
    }

    static final class VH extends RecyclerView.ViewHolder {
        final ItemProfileHeaderBinding b;

        VH(ItemProfileHeaderBinding b) {
            super(b.getRoot());
            this.b = b;
        }
    }
}
