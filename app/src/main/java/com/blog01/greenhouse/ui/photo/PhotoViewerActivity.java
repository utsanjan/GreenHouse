package com.blog01.greenhouse.ui.photo;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import androidx.core.content.ContextCompat;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.activity.result.ActivityResultLauncher;
import android.widget.Toast;
import android.os.Build;
import android.content.pm.PackageManager;
import android.Manifest;
import android.app.Activity;
import android.content.ClipData;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.OneShotPreDrawListener;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;

import com.blog01.greenhouse.R;
import com.blog01.greenhouse.databinding.ActivityPhotoViewerBinding;
import com.blog01.greenhouse.ui.common.Motion;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.load.resource.bitmap.DownsampleStrategy;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;

import java.util.ArrayList;
import java.util.List;

/** A post's photos, full screen: swipe between them, pinch or double-tap to zoom, swipe down to close. */
public class PhotoViewerActivity extends AppCompatActivity implements ZoomImageView.Listener {
    private static final String EXTRA_URLS = "urls";
    private static final String EXTRA_INDEX = "index";
    private static final String EXTRA_NAME = "name";
    /** Photos are shown up to this size, enough to zoom in on without using lots of memory. */
    private static final int MAX_SIZE = 2048;

    private ActivityPhotoViewerBinding b;
    private WindowInsetsControllerCompat bars;
    private ArrayList<String> urls;
    @Nullable private String pendingSave;
    private final ActivityResultLauncher<String> askStorage = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted && pendingSave != null) {
                    save(pendingSave);
                }
                pendingSave = null;
            });
    private int startIndex;
    @Nullable private String namePrefix;
    private boolean chromeShown = true;

    /** Transition name of photo {@code index} of a post, shared with the tapped thumbnail. */
    @NonNull
    public static String transitionName(@NonNull String prefix, int index) {
        return prefix + "_" + index;
    }

    public static void open(@NonNull Activity from, @NonNull List<String> urls, int index,
                            @Nullable View source, @NonNull String namePrefix) {
        Intent i = new Intent(from, PhotoViewerActivity.class)
                .putStringArrayListExtra(EXTRA_URLS, new ArrayList<>(urls))
                .putExtra(EXTRA_INDEX, index)
                .putExtra(EXTRA_NAME, namePrefix);
        Motion.start(from, i, source, transitionName(namePrefix, index));
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        urls = getIntent().getStringArrayListExtra(EXTRA_URLS);
        if (urls == null || urls.isEmpty()) {
            finish();
            return;
        }
        startIndex = Math.max(0, Math.min(urls.size() - 1, getIntent().getIntExtra(EXTRA_INDEX, 0)));
        namePrefix = getIntent().getStringExtra(EXTRA_NAME);
        b = ActivityPhotoViewerBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        Motion.postponeIfShared(this, savedInstanceState == null);

        bars = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        bars.setAppearanceLightStatusBars(false);
        bars.setAppearanceLightNavigationBars(false);
        bars.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        ViewCompat.setOnApplyWindowInsetsListener(b.chrome, (v, insets) -> {
            Insets i = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(i.left + dp(4), i.top, i.right + dp(4), dp(24));
            return insets;
        });

        b.btnClose.setOnClickListener(v -> close());
        b.pager.setAdapter(new Pages());
        b.pager.setCurrentItem(startIndex, false);
        b.pager.setOffscreenPageLimit(1);
        b.pager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                updateCounter(position);
                resetOtherPages(position);
            }
        });
        updateCounter(startIndex);
    }

    private void updateCounter(int position) {
        b.counter.setVisibility(urls.size() > 1 ? View.VISIBLE : View.INVISIBLE);
        b.counter.setText(getString(R.string.photo_counter, position + 1, urls.size()));
    }

    /** Pages scrolled away from go back to normal size. */
    private void resetOtherPages(int current) {
        RecyclerView rv = (RecyclerView) b.pager.getChildAt(0);
        for (int i = 0; i < rv.getChildCount(); i++) {
            RecyclerView.ViewHolder h = rv.getChildViewHolder(rv.getChildAt(i));
            if (h.getBindingAdapterPosition() != current && h.itemView instanceof ZoomImageView) {
                ((ZoomImageView) h.itemView).resetZoom();
            }
        }
    }

    private void close() {
        // Morph back only from the photo that was opened; otherwise just fade out.
        if (b.pager.getCurrentItem() != startIndex) {
            RecyclerView rv = (RecyclerView) b.pager.getChildAt(0);
            for (int i = 0; i < rv.getChildCount(); i++) {
                rv.getChildAt(i).setTransitionName(null);
            }
        }
        supportFinishAfterTransition();
    }

    @Override
    public void onTap() {
        chromeShown = !chromeShown;
        b.chrome.animate().alpha(chromeShown ? 1f : 0f).setDuration(150).start();
        if (chromeShown) {
            bars.show(WindowInsetsCompat.Type.systemBars());
        } else {
            bars.hide(WindowInsetsCompat.Type.systemBars());
        }
    }

    @Override
    public void onDismissProgress(float progress) {
        float a = 1f - Math.min(1f, progress * 2.2f);
        b.backdrop.setAlpha(a);
        b.chrome.setAlpha(chromeShown ? a : 0f);
    }

    @Override
    public void onDismiss() {
        close();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onLongPress() {
        String url = urls.get(b.pager.getCurrentItem());
        CharSequence[] options = {getString(R.string.save_photo), getString(R.string.share_photo)};
        new MaterialAlertDialogBuilder(this)
                .setItems(options, (d, which) -> {
                    if (which == 0) {
                        save(url);
                    } else {
                        share(url);
                    }
                })
                .show();
    }

    /** Android 9 and older need storage permission to add to the gallery; newer versions don't. */
    private void save(String url) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q && ContextCompat.checkSelfPermission(this,
                Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            pendingSave = url;
            askStorage.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE);
            return;
        }
        PhotoFiles.saveToGallery(this, url, ok -> Toast.makeText(this,
                ok ? R.string.photo_saved : R.string.photo_not_saved, Toast.LENGTH_SHORT).show());
    }

    private void share(String url) {
        PhotoFiles.shareable(this, url, uri -> {
            if (uri == null) {
                Toast.makeText(this, R.string.photo_not_saved, Toast.LENGTH_SHORT).show();
                return;
            }
            Intent send = new Intent(Intent.ACTION_SEND)
                    .setType("image/*")
                    .putExtra(Intent.EXTRA_STREAM, uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            // ClipData carries the read grant to the chooser too, so it can show a preview.
            send.setClipData(ClipData.newRawUri(null, uri));
            startActivity(Intent.createChooser(send, getString(R.string.share_photo)));
        });
    }

    private final class Pages extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            ZoomImageView v = new ZoomImageView(parent.getContext());
            v.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
            v.setListener(PhotoViewerActivity.this);
            return new RecyclerView.ViewHolder(v) {
            };
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            ZoomImageView v = (ZoomImageView) holder.itemView;
            v.setTranslationY(0);
            v.setContentDescription(getString(R.string.photo_n_of_m, position + 1, urls.size()));
            boolean opened = position == startIndex && namePrefix != null;
            v.setTransitionName(opened ? transitionName(namePrefix, position) : null);
            Glide.with(v).load(urls.get(position))
                    .downsample(DownsampleStrategy.CENTER_INSIDE)
                    .override(MAX_SIZE, MAX_SIZE)
                    .dontTransform()
                    .error(R.drawable.ic_broken_image)
                    .listener(opened ? startWhenShown(v) : null)
                    .into(v);
        }

        @Override
        public int getItemCount() {
            return urls.size();
        }
    }

    /** The opening morph waits for the opened photo to be on screen (or to fail). */
    private RequestListener<android.graphics.drawable.Drawable> startWhenShown(View v) {
        return new RequestListener<>() {
            @Override
            public boolean onLoadFailed(@Nullable GlideException e, Object model,
                                        @NonNull Target<android.graphics.drawable.Drawable> target, boolean first) {
                Motion.ready(PhotoViewerActivity.this);
                return false;
            }

            @Override
            public boolean onResourceReady(@NonNull android.graphics.drawable.Drawable resource, @NonNull Object model,
                                           Target<android.graphics.drawable.Drawable> target,
                                           @NonNull DataSource dataSource, boolean first) {
                OneShotPreDrawListener.add(v, () -> Motion.ready(PhotoViewerActivity.this));
                return false;
            }
        };
    }
}
