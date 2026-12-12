package com.blog01.greenhouse.ui.post;

import android.net.Uri;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.util.Consumer;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.blog01.greenhouse.databinding.ItemSelectedImageBinding;
import com.bumptech.glide.Glide;

/** Thumbnails of the photos picked for a new post, each with a remove button. */
final class SelectedImageAdapter extends ListAdapter<Uri, SelectedImageAdapter.VH> {
    private final Consumer<Uri> onRemove;
    private boolean enabled = true;

    SelectedImageAdapter(Consumer<Uri> onRemove) {
        super(new DiffUtil.ItemCallback<>() {
            @Override
            public boolean areItemsTheSame(@NonNull Uri a, @NonNull Uri b) {
                return a.equals(b);
            }

            @Override
            public boolean areContentsTheSame(@NonNull Uri a, @NonNull Uri b) {
                return a.equals(b);
            }
        });
        this.onRemove = onRemove;
    }

    @android.annotation.SuppressLint("NotifyDataSetChanged")
    void setEnabled(boolean enabled) {
        if (this.enabled != enabled) {
            this.enabled = enabled;
            notifyDataSetChanged();
        }
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(ItemSelectedImageBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Uri uri = getItem(position);
        Glide.with(h.b.image).load(uri).centerCrop().into(h.b.image);
        h.b.btnRemove.setEnabled(enabled);
        h.b.btnRemove.setOnClickListener(v -> onRemove.accept(uri));
    }

    static final class VH extends RecyclerView.ViewHolder {
        final ItemSelectedImageBinding b;

        VH(ItemSelectedImageBinding b) {
            super(b.getRoot());
            this.b = b;
        }
    }
}
