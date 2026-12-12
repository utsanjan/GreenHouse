package com.blog01.greenhouse.ui.common;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.blog01.greenhouse.databinding.ItemSectionHeaderBinding;

/** A single section title inside a list, e.g. "Comments". Hidden while its text is empty. */
public class HeaderAdapter extends RecyclerView.Adapter<HeaderAdapter.VH> {
    private CharSequence title = "";

    public void setTitle(@NonNull CharSequence title) {
        boolean wasShown = getItemCount() > 0;
        this.title = title;
        boolean shown = getItemCount() > 0;
        if (wasShown && shown) {
            notifyItemChanged(0);
        } else if (shown) {
            notifyItemInserted(0);
        } else if (wasShown) {
            notifyItemRemoved(0);
        }
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(ItemSectionHeaderBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        holder.b.title.setText(title);
    }

    @Override
    public int getItemCount() {
        return title.length() > 0 ? 1 : 0;
    }

    public static final class VH extends RecyclerView.ViewHolder {
        final ItemSectionHeaderBinding b;

        VH(ItemSectionHeaderBinding b) {
            super(b.getRoot());
            this.b = b;
        }
    }
}
