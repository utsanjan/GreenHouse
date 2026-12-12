package com.blog01.greenhouse.ui.post;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.blog01.greenhouse.ui.common.RichText;
import com.blog01.greenhouse.R;
import com.blog01.greenhouse.databinding.ItemCommentBinding;
import com.blog01.greenhouse.model.Comment;
import com.blog01.greenhouse.model.User;
import com.blog01.greenhouse.util.TimeText;

import java.util.Objects;

/** Comments with their authors' current names and pictures. */
public class CommentAdapter extends ListAdapter<CommentAdapter.Item, CommentAdapter.VH> {

    public static final class Item {
        @NonNull public final Comment comment;
        @Nullable public final User author;

        public Item(@NonNull Comment comment, @Nullable User author) {
            this.comment = comment;
            this.author = author;
        }

        /** The author's @username for a reply, or null if they don't have a valid one. */
        @Nullable
        public String handle() {
            String u = User.clean(author != null ? author.username : comment.username);
            return u != null && com.blog01.greenhouse.util.Validators.isValidUsername(u) ? u : null;
        }

        @NonNull
        String name() {
            if (author != null && !author.displayName().isEmpty()) {
                return author.displayName();
            }
            String n = User.clean(comment.username);
            return n != null ? n : "";
        }

        @Override
        public boolean equals(@Nullable Object o) {
            return o instanceof Item && comment.equals(((Item) o).comment)
                    && Objects.equals(author, ((Item) o).author);
        }

        @Override
        public int hashCode() {
            return comment.hashCode();
        }
    }

    public interface Listener {
        void onAuthor(@NonNull Item item);

        void onLongPress(@NonNull Item item, @NonNull View anchor);

        void onReply(@NonNull Item item);
    }

    private static final DiffUtil.ItemCallback<Item> DIFF = new DiffUtil.ItemCallback<>() {
        @Override
        public boolean areItemsTheSame(@NonNull Item a, @NonNull Item b) {
            return Objects.equals(a.comment.key, b.comment.key);
        }

        @Override
        public boolean areContentsTheSame(@NonNull Item a, @NonNull Item b) {
            return a.equals(b);
        }
    };

    private final Listener listener;

    public CommentAdapter(@NonNull Listener listener) {
        super(DIFF);
        this.listener = listener;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(ItemCommentBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Item item = getItem(position);
        Context c = h.b.getRoot().getContext();
        String name = item.name();
        h.b.name.setText(name.isEmpty() ? c.getString(R.string.unknown_user) : name);
        RichText.show(h.b.text, item.comment.comment);
        h.b.reply.setOnClickListener(v -> listener.onReply(item));
        CharSequence time = TimeText.relative(c, item.comment.createdAt());
        h.b.meta.setText(item.comment.edited ? c.getString(R.string.time_edited, time) : time);
        h.b.name.setOnClickListener(v -> listener.onAuthor(item));
        h.b.bubble.setOnLongClickListener(v -> {
            listener.onLongPress(item, v);
            return true;
        });
        h.b.text.setOnLongClickListener(v -> {
            listener.onLongPress(item, h.b.bubble);
            return true;
        });
    }

    static final class VH extends RecyclerView.ViewHolder {
        final ItemCommentBinding b;

        VH(ItemCommentBinding b) {
            super(b.getRoot());
            this.b = b;
        }
    }
}
