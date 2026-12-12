package com.blog01.greenhouse.ui.common;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.blog01.greenhouse.databinding.ItemUserBinding;

/** Shows {@link Row}s with an avatar, two lines of text and up to two buttons. */
public class RowAdapter extends ListAdapter<Row, RowAdapter.VH> {

    public interface OnRow {
        void on(@NonNull Row row);
    }

    private static final DiffUtil.ItemCallback<Row> DIFF = new DiffUtil.ItemCallback<>() {
        @Override
        public boolean areItemsTheSame(@NonNull Row a, @NonNull Row b) {
            return a.id.equals(b.id);
        }

        @Override
        public boolean areContentsTheSame(@NonNull Row a, @NonNull Row b) {
            return a.equals(b);
        }
    };

    private final OnRow onClick;
    @Nullable private final OnRow onAction;
    @Nullable private final OnRow onAction2;
    @Nullable private OnRow onLongClick;

    public RowAdapter(@NonNull OnRow onClick, @Nullable OnRow onAction, @Nullable OnRow onAction2) {
        super(DIFF);
        this.onClick = onClick;
        this.onAction = onAction;
        this.onAction2 = onAction2;
    }

    public void setOnLongClick(@Nullable OnRow onLongClick) {
        this.onLongClick = onLongClick;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(ItemUserBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Row row = getItem(position);
        ItemUserBinding b = h.b;
        Images.avatar(b.avatar, row.user != null ? row.user.profileimage : null, row.title.toString());
        b.title.setText(row.title);
        b.subtitle.setText(row.subtitle);
        Ui.visible(b.subtitle, row.subtitle != null && row.subtitle.length() > 0);
        b.meta.setText(row.meta);
        Ui.visible(b.meta, row.meta != null && row.meta.length() > 0);
        Ui.visible(b.unread, row.unread);
        b.action.setText(row.action);
        Ui.visible(b.action, row.action != null);
        b.action2.setText(row.action2);
        Ui.visible(b.action2, row.action2 != null);
        b.getRoot().setOnClickListener(v -> {
            Motion.offerAvatar(b.avatar);
            onClick.on(row);
        });
        b.getRoot().setOnLongClickListener(onLongClick == null ? null : v -> {
            onLongClick.on(row);
            return true;
        });
        b.action.setOnClickListener(v -> {
            if (onAction != null) {
                onAction.on(row);
            }
        });
        b.action2.setOnClickListener(v -> {
            if (onAction2 != null) {
                onAction2.on(row);
            }
        });
    }

    public static final class VH extends RecyclerView.ViewHolder {
        final ItemUserBinding b;

        VH(ItemUserBinding b) {
            super(b.getRoot());
            this.b = b;
        }
    }
}
