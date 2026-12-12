package com.blog01.greenhouse.ui.post;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.OneShotPreDrawListener;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.PagerSnapHelper;
import androidx.recyclerview.widget.RecyclerView;

import com.blog01.greenhouse.R;
import com.blog01.greenhouse.databinding.ItemPostBinding;
import com.blog01.greenhouse.model.Post;
import com.blog01.greenhouse.ui.common.Images;
import com.blog01.greenhouse.ui.common.Motion;
import com.blog01.greenhouse.ui.common.RichText;
import com.blog01.greenhouse.ui.common.Ui;
import com.blog01.greenhouse.util.TimeText;

import java.util.List;

/** Post cards: author, text, photo carousel, likes and comments. */
public class PostAdapter extends ListAdapter<FeedItem, PostAdapter.VH> {

    public interface Listener {
        /** {@code photo} is the photo carousel to morph into the post screen, when there is one. */
        void onOpen(@NonNull FeedItem item, @Nullable View photo);

        void onAuthor(@NonNull FeedItem item);

        void onLike(@NonNull FeedItem item, boolean like);

        void onLikes(@NonNull FeedItem item);

        /** A photo was tapped: show it full screen, morphing from {@code view}. */
        void onPhoto(@NonNull FeedItem item, int index, @NonNull View view);

        void onMore(@NonNull FeedItem item, @NonNull View anchor);
    }

    private static final DiffUtil.ItemCallback<FeedItem> DIFF = new DiffUtil.ItemCallback<>() {
        @Override
        public boolean areItemsTheSame(@NonNull FeedItem a, @NonNull FeedItem b) {
            return a.post.key != null && a.post.key.equals(b.post.key);
        }

        @Override
        public boolean areContentsTheSame(@NonNull FeedItem a, @NonNull FeedItem b) {
            return a.equals(b);
        }
    };

    private final Listener listener;
    /** In the feed long texts are clipped; on the post screen they're shown whole. */
    private final boolean fullText;
    /** Feed captions longer than this end in "…" with a Read more link. */
    private static final int COLLAPSED_LINES = 5;
    /** Posts whose caption the reader expanded, kept while the list is alive. */
    private final java.util.Set<String> expanded = new java.util.HashSet<>();
    private final RecyclerView.RecycledViewPool imagePool = new RecyclerView.RecycledViewPool();

    public PostAdapter(@NonNull Listener listener, boolean fullText) {
        super(DIFF);
        this.listener = listener;
        this.fullText = fullText;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemPostBinding b = ItemPostBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
        return new VH(b);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        holder.bind(getItem(position));
    }

    final class VH extends RecyclerView.ViewHolder {
        private final ItemPostBinding b;
        private final ImagePagerAdapter images;
        private FeedItem item;
        private String boundKey;

        /**
         * On the post screen the photo frame takes the first photo's shape, kept between
         * 4:5 (tall) and 1.91:1 (wide), so photos fill it without bands or heavy cropping.
         */
        private void fitFrameTo(String url) {
            com.bumptech.glide.Glide.with(b.images).load(url).fitCenter()
                    .into(new com.bumptech.glide.request.target.CustomTarget<android.graphics.drawable.Drawable>(240, 240) {
                        @Override
                        public void onResourceReady(@NonNull android.graphics.drawable.Drawable d,
                                                    com.bumptech.glide.request.transition.Transition<? super android.graphics.drawable.Drawable> t) {
                            if (d.getIntrinsicWidth() > 0 && d.getIntrinsicHeight() > 0) {
                                float ratio = (float) d.getIntrinsicWidth() / d.getIntrinsicHeight();
                                setImageRatio(Math.max(0.8f, Math.min(1.91f, ratio)));
                            }
                            photoStep();
                        }

                        @Override
                        public void onLoadFailed(@Nullable android.graphics.drawable.Drawable errorDrawable) {
                            photoStep();
                        }

                        @Override
                        public void onLoadCleared(android.graphics.drawable.Drawable placeholder) {
                        }
                    });
        }

        /**
         * Puts Read more on the side the caption starts from (right for Arabic or Hebrew).
         * This follows the caption's own direction, not the app's, hence LEFT/RIGHT.
         */
        @android.annotation.SuppressLint("RtlHardcoded")
        private void alignReadMore() {
            android.text.Layout layout = b.description.getLayout();
            if (layout == null
                    || !(b.readMore.getLayoutParams() instanceof android.widget.LinearLayout.LayoutParams)) {
                return;
            }
            boolean rtl = layout.getParagraphDirection(0) == android.text.Layout.DIR_RIGHT_TO_LEFT;
            android.widget.LinearLayout.LayoutParams lp =
                    (android.widget.LinearLayout.LayoutParams) b.readMore.getLayoutParams();
            lp.gravity = rtl ? android.view.Gravity.RIGHT : android.view.Gravity.LEFT;
            b.readMore.setLayoutParams(lp);
        }

        /** After collapsing a long caption, scroll back up if the post's top went off screen. */
        private void keepTopInView() {
            View root = b.getRoot();
            root.post(() -> {
                if (root.getParent() instanceof RecyclerView && root.getTop() < 0) {
                    ((RecyclerView) root.getParent()).smoothScrollBy(0,
                            root.getTop() - Ui.dp(root.getContext(), 8));
                }
            });
        }

        private void showFullDescription(boolean full) {
            b.description.setMaxLines(full ? Integer.MAX_VALUE : COLLAPSED_LINES);
            b.description.setEllipsize(full ? null : android.text.TextUtils.TruncateAt.END);
        }

        private void setImageRatio(float ratio) {
            androidx.constraintlayout.widget.ConstraintLayout.LayoutParams lp =
                    (androidx.constraintlayout.widget.ConstraintLayout.LayoutParams) b.images.getLayoutParams();
            String value = ratio + ":1";
            if (lp.height == 0 && value.equals(lp.dimensionRatio)) {
                return;
            }
            boolean reshaped = lp.height == 0 && lp.dimensionRatio != null;
            lp.height = 0;
            lp.dimensionRatio = value;
            b.images.setLayoutParams(lp);
            if (reshaped) {
                // Glide crops each photo to the frame size it saw when loading, so once the
                // frame has its new shape, load them again or they'd be cropped twice.
                b.images.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
                    @Override
                    public void onLayoutChange(View v, int l, int t, int r, int bottom,
                                               int ol, int ot, int or, int ob) {
                        v.removeOnLayoutChangeListener(this);
                        images.notifyItemRangeChanged(0, images.getItemCount());
                    }
                });
            }
            // The photo can arrive while the list is mid-layout, when RecyclerView drops this
            // request; ask again afterwards so the rows below move down instead of overlapping.
            b.getRoot().post(() -> {
                if (b.getRoot().getParent() instanceof RecyclerView) {
                    ((RecyclerView) b.getRoot().getParent()).requestLayout();
                }
            });
        }

        VH(ItemPostBinding b) {
            super(b.getRoot());
            this.b = b;
            Ui.roundCorners(b.images,
                    b.getRoot().getResources().getDimension(R.dimen.corner_small));
            images = new ImagePagerAdapter(new ImagePagerAdapter.Taps() {
                @Override
                public void onTap(int position, @NonNull android.widget.ImageView view) {
                    if (item != null && position != RecyclerView.NO_POSITION) {
                        listener.onPhoto(item, position, view);
                    }
                }

                @Override
                public void onDoubleTap() {
                    if (item == null) {
                        return;
                    }
                    animateHeart();
                    Motion.tick(b.heart);
                    if (!item.liked) {
                        Motion.pop(b.btnLike);
                        listener.onLike(item, true);
                    }
                }
            }, true);
            if (fullText) {
                setImageRatio(4f / 3f);
                images.setOnFirstShown(this::photoStep);
            }
            b.images.setAdapter(images);
            b.images.setRecycledViewPool(imagePool);
            new PagerSnapHelper().attachToRecyclerView(b.images);
            b.images.addOnScrollListener(new RecyclerView.OnScrollListener() {
                @Override
                public void onScrollStateChanged(@NonNull RecyclerView rv, int state) {
                    if (state == RecyclerView.SCROLL_STATE_IDLE) {
                        updateIndex();
                    }
                }
            });
            View.OnClickListener open = v -> {
                if (!fullText && item != null) {
                    listener.onOpen(item, b.imageFrame.getVisibility() == View.VISIBLE ? b.images : null);
                }
            };
            b.getRoot().setOnClickListener(open);
            b.description.setOnClickListener(open);
            b.readMore.setOnClickListener(v -> {
                if (item == null || item.post.key == null) {
                    return;
                }
                if (expanded.remove(item.post.key)) {
                    showFullDescription(false);
                    b.readMore.setText(R.string.read_more);
                    keepTopInView();
                } else {
                    expanded.add(item.post.key);
                    showFullDescription(true);
                    b.readMore.setText(R.string.read_less);
                }
            });
            View.OnClickListener comment = v -> {
                if (item != null) {
                    listener.onOpen(item, null);
                }
            };
            b.btnComment.setOnClickListener(comment);
            b.commentCount.setOnClickListener(comment);
            b.authorRow.setOnClickListener(v -> {
                if (item != null) {
                    Motion.offerAvatar(b.avatar);
                    listener.onAuthor(item);
                }
            });
            b.btnLike.setOnClickListener(v -> {
                if (item != null) {
                    if (!item.liked) {
                        // Show the red heart straight away; the data catches up a moment later.
                        b.btnLike.setImageResource(R.drawable.like);
                        Motion.pop(b.btnLike);
                        Motion.tick(b.btnLike);
                    }
                    listener.onLike(item, !item.liked);
                }
            });
            b.likeCount.setOnClickListener(v -> {
                if (item != null) {
                    listener.onLikes(item);
                }
            });
            b.btnMore.setOnClickListener(v -> {
                if (item != null) {
                    listener.onMore(item, v);
                }
            });
        }

        void bind(FeedItem item) {
            this.item = item;
            Context c = b.getRoot().getContext();
            Post p = item.post;
            String name = item.authorName();
            b.name.setText(name.isEmpty() ? c.getString(R.string.unknown_user) : name);
            Images.avatar(b.avatar, item.authorImage(), name);
            CharSequence time = TimeText.relative(c, p.createdAt());
            b.meta.setText(p.edited ? c.getString(R.string.time_edited, time) : time);

            String text = p.description == null ? "" : p.description.trim();
            Ui.visible(b.description, !text.isEmpty());
            b.description.setTextIsSelectable(fullText);
            RichText.show(b.description, text);
            boolean expandedHere = !fullText && p.key != null && expanded.contains(p.key);
            boolean open = fullText || expandedHere;
            showFullDescription(open);
            b.readMore.setText(expandedHere ? R.string.read_less : R.string.read_more);
            b.readMore.setVisibility(expandedHere ? View.VISIBLE : View.GONE);
            if (expandedHere) {
                b.description.post(this::alignReadMore);
            } else if (!open && !text.isEmpty()) {
                String key = p.key;
                b.description.post(() -> {
                    // Only if this row still shows the same post once the text is laid out.
                    if (this.item != null && key != null && key.equals(this.item.post.key)) {
                        boolean cut = isCut(b.description);
                        Ui.visible(b.readMore, cut);
                        if (cut) {
                            alignReadMore();
                        }
                    }
                });
            }

            List<String> urls = p.images();
            Ui.visible(b.imageFrame, !urls.isEmpty());
            // Only the post screen's carousel carries a name; feed cards get one when tapped.
            b.images.setTransitionName(fullText && p.key != null ? Motion.photoName(p.key) : null);
            images.submit(urls);
            if (fullText && !urls.isEmpty()) {
                fitFrameTo(urls.get(0));
            } else if (fullText) {
                photoReady();
            }
            if (p.key != null && !p.key.equals(boundKey)) {
                b.images.scrollToPosition(0);
                boundKey = p.key;
            }
            updateIndex();

            b.btnLike.setImageResource(item.liked ? R.drawable.like : R.drawable.dislike);
            b.btnLike.setContentDescription(c.getString(item.liked ? R.string.unlike : R.string.like));
            b.likeCount.setText(c.getResources().getQuantityString(R.plurals.likes, item.likeCount, item.likeCount));
            int comments = (int) p.commentCount;
            b.commentCount.setText(c.getResources().getQuantityString(R.plurals.comments, comments, comments));
        }

        private void updateIndex() {
            int count = images.getItemCount();
            Ui.visible(b.imageDots, count > 1);
            if (count > 1) {
                LinearLayoutManager lm = (LinearLayoutManager) b.images.getLayoutManager();
                int pos = lm != null ? Math.max(0, lm.findFirstCompletelyVisibleItemPosition()) : 0;
                b.imageDots.set(count, pos);
                b.images.setContentDescription(b.getRoot().getContext()
                        .getString(R.string.photo_n_of_m, pos + 1, count));
            }
        }

        /** Post screen: the frame has its final shape and first photo, so the opening morph can run. */
        private int pendingPhotoSteps = 2;

        private void photoStep() {
            if (--pendingPhotoSteps == 0) {
                photoReady();
            }
        }

        private void photoReady() {
            OneShotPreDrawListener.add(b.images, () -> {
                android.app.Activity a = Motion.activityOf(b.images);
                if (a != null) {
                    Motion.ready(a);
                }
            });
        }

        private void animateHeart() {
            b.heart.animate().cancel();
            b.heart.setScaleX(0.6f);
            b.heart.setScaleY(0.6f);
            b.heart.setAlpha(0.95f);
            b.heart.animate().scaleX(1.1f).scaleY(1.1f).setDuration(180).withEndAction(() ->
                    b.heart.animate().alpha(0f).setStartDelay(250).setDuration(250).start()).start();
        }
    }

    /** Whether the text view's layout hides part of its text. */
    static boolean isCut(@NonNull android.widget.TextView view) {
        android.text.Layout layout = view.getLayout();
        if (layout == null || layout.getLineCount() == 0) {
            return false;
        }
        int last = layout.getLineCount() - 1;
        return layout.getEllipsisCount(last) > 0 || layout.getLineEnd(last) < view.getText().length();
    }
}
