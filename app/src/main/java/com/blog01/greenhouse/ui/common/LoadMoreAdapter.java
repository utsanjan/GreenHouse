package com.blog01.greenhouse.ui.common;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.blog01.greenhouse.databinding.ItemLoadMoreBinding;

/** One "Show earlier …" row in a list, shown only while there is more to load. */
public class LoadMoreAdapter extends RecyclerView.Adapter<LoadMoreAdapter.VH> {
    private final CharSequence label;
    private final Runnable onClick;
    private boolean shown;

    public LoadMoreAdapter(@NonNull CharSequence label, @NonNull Runnable onClick) {
        this.label = label;
        this.onClick = onClick;
    }

    public void setShown(boolean shown) {
        if (shown != this.shown) {
            this.shown = shown;
            if (shown) {
                notifyItemInserted(0);
            } else {
                notifyItemRemoved(0);
            }
        }
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(ItemLoadMoreBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        holder.b.button.setText(label);
        holder.b.button.setOnClickListener(v -> onClick.run());
    }

    @Override
    public int getItemCount() {
        return shown ? 1 : 0;
    }

    public static final class VH extends RecyclerView.ViewHolder {
        final ItemLoadMoreBinding b;

        VH(ItemLoadMoreBinding b) {
            super(b.getRoot());
            this.b = b;
        }
    }
}
