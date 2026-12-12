package com.blog01.greenhouse.ui.post;

import android.annotation.SuppressLint;
import android.view.GestureDetector;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.ViewGroup;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;

import com.blog01.greenhouse.R;
import com.blog01.greenhouse.ui.common.Images;

import java.util.ArrayList;
import java.util.List;

/** Swipeable photos of one post; single tap opens, double tap likes. */
final class ImagePagerAdapter extends RecyclerView.Adapter<ImagePagerAdapter.VH> {

    interface Taps {
        void onTap(int position, @NonNull ImageView view);

        void onDoubleTap();
    }

    private final List<String> urls = new ArrayList<>();
    private final Taps taps;
    /** Crop photos to fill the frame (the post screen sizes its frame to the photo first). */
    private final boolean crop;

    @Nullable private Runnable onFirstShown;

    /** Runs once, when the first photo has loaded (or failed). */
    void setOnFirstShown(@Nullable Runnable r) {
        onFirstShown = r;
    }

    ImagePagerAdapter(Taps taps, boolean crop) {
        this.taps = taps;
        this.crop = crop;
    }

    @SuppressLint("NotifyDataSetChanged")
    void submit(List<String> next) {
        if (next.equals(urls)) {
            return;
        }
        urls.clear();
        urls.addAll(next);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ImageView view = (ImageView) LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_post_image, parent, false);
        return new VH(view, taps);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        Runnable shown = null;
        if (position == 0 && onFirstShown != null) {
            Runnable r = onFirstShown;
            onFirstShown = null;
            shown = r;
        }
        Images.photo(holder.image, urls.get(position), crop, shown);
        holder.image.setContentDescription(holder.image.getContext()
                .getString(R.string.photo_n_of_m, position + 1, urls.size()));
    }

    @Override
    public int getItemCount() {
        return urls.size();
    }

    static final class VH extends RecyclerView.ViewHolder {
        final ImageView image;

        @SuppressLint("ClickableViewAccessibility")
        VH(ImageView image, Taps taps) {
            super(image);
            this.image = image;
            GestureDetector detector = new GestureDetector(image.getContext(),
                    new GestureDetector.SimpleOnGestureListener() {
                        @Override
                        public boolean onDown(@NonNull MotionEvent e) {
                            return true;
                        }

                        @Override
                        public boolean onSingleTapConfirmed(@NonNull MotionEvent e) {
                            taps.onTap(getBindingAdapterPosition(), image);
                            return true;
                        }

                        @Override
                        public boolean onDoubleTap(@NonNull MotionEvent e) {
                            taps.onDoubleTap();
                            return true;
                        }
                    });
            image.setOnTouchListener((v, e) -> detector.onTouchEvent(e));
            // Accessibility services and keyboards still get a normal click.
            image.setOnClickListener(v -> taps.onTap(getBindingAdapterPosition(), image));
        }
    }
}
