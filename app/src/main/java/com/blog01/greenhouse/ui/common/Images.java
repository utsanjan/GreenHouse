package com.blog01.greenhouse.ui.common;

import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.blog01.greenhouse.R;
import com.blog01.greenhouse.model.User;
import com.bumptech.glide.Glide;
import com.bumptech.glide.RequestBuilder;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;

/** Image loading with sensible placeholders. */
public final class Images {
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private Images() {
    }

    /** A profile picture, or the default avatar when there is none or it fails to load. */
    public static void avatar(@NonNull ImageView view, @Nullable String url, @Nullable String name) {
        avatar(view, url, name, null);
    }

    /** As above; {@code onShown} runs once the picture (or the placeholder) is on screen. */
    public static void avatar(@NonNull ImageView view, @Nullable String url, @Nullable String name,
                              @Nullable Runnable onShown) {
        String clean = User.clean(url);
        if (clean == null) {
            Glide.with(view).clear(view);
            view.setImageResource(R.drawable.profile);
            if (onShown != null) {
                onShown.run();
            }
            return;
        }
        Glide.with(view).load(clean).placeholder(R.drawable.profile).error(R.drawable.profile)
                .centerCrop().listener(done(onShown)).into(view);
    }

    public static void avatar(@NonNull ImageView view, @Nullable User user) {
        avatar(view, user, null);
    }

    public static void avatar(@NonNull ImageView view, @Nullable User user, @Nullable Runnable onShown) {
        avatar(view, user != null ? user.profileimage : null, user != null ? user.displayName() : null, onShown);
    }

    /** A post photo, cropped to fill its frame or shown whole. */
    public static void photo(@NonNull ImageView view, @Nullable String url, boolean crop) {
        photo(view, url, crop, null);
    }

    public static void photo(@NonNull ImageView view, @Nullable String url, boolean crop, @Nullable Runnable onShown) {
        view.setScaleType(crop ? ImageView.ScaleType.CENTER_CROP : ImageView.ScaleType.FIT_CENTER);
        RequestBuilder<Drawable> request = Glide.with(view).load(url)
                .placeholder(R.color.mainBackground)
                .error(R.drawable.ic_broken_image)
                .listener(done(onShown));
        (crop ? request.centerCrop() : request.fitCenter()).into(view);
    }

    @Nullable
    private static RequestListener<Drawable> done(@Nullable Runnable onShown) {
        if (onShown == null) {
            return null;
        }
        return new RequestListener<>() {
            @Override
            public boolean onLoadFailed(@Nullable GlideException e, Object model, @NonNull Target<Drawable> target,
                                        boolean isFirstResource) {
                onShown.run();
                return false;
            }

            @Override
            public boolean onResourceReady(@NonNull Drawable resource, @NonNull Object model, Target<Drawable> target,
                                           @NonNull DataSource dataSource, boolean isFirstResource) {
                // Posted so it runs after Glide has put the drawable into the view.
                MAIN.post(onShown);
                return false;
            }
        };
    }
}
