package com.blog01.greenhouse.ui.photo;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;
import androidx.core.util.Consumer;

import com.bumptech.glide.Glide;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Saves a photo to the gallery or prepares it for sharing, off the main thread. */
final class PhotoFiles {
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final String ALBUM = "GreenHouse";

    private PhotoFiles() {
    }

    static void saveToGallery(@NonNull Activity activity, @NonNull String url, @NonNull Consumer<Boolean> done) {
        android.content.Context app = activity.getApplicationContext();
        IO.execute(() -> {
            boolean ok = false;
            try {
                File source = Glide.with(app).asFile().load(url).submit().get();
                ContentResolver resolver = app.getContentResolver();
                ContentValues values = new ContentValues();
                values.put(MediaStore.Images.Media.DISPLAY_NAME, "GreenHouse_" + System.currentTimeMillis() + ".jpg");
                values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
                Uri collection;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/" + ALBUM);
                    values.put(MediaStore.Images.Media.IS_PENDING, 1);
                    collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
                } else {
                    collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
                }
                Uri item = resolver.insert(collection, values);
                if (item != null) {
                    try (InputStream in = new FileInputStream(source); OutputStream out = resolver.openOutputStream(item)) {
                        copy(in, out);
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        ContentValues done2 = new ContentValues();
                        done2.put(MediaStore.Images.Media.IS_PENDING, 0);
                        resolver.update(item, done2, null, null);
                    }
                    ok = true;
                }
            } catch (Exception e) {
                ok = false;
            }
            boolean result = ok;
            activity.runOnUiThread(() -> done.accept(result));
        });
    }

    /** A content:// link other apps may read, or null if the photo couldn't be loaded. */
    static void shareable(@NonNull Activity activity, @NonNull String url, @NonNull Consumer<Uri> done) {
        android.content.Context app = activity.getApplicationContext();
        IO.execute(() -> {
            Uri uri = null;
            try {
                File source = Glide.with(app).asFile().load(url).submit().get();
                File dir = new File(app.getCacheDir(), "shared");
                if (dir.isDirectory() || dir.mkdirs()) {
                    File out = new File(dir, "photo.jpg");
                    try (InputStream in = new FileInputStream(source); OutputStream os = new FileOutputStream(out)) {
                        copy(in, os);
                    }
                    uri = FileProvider.getUriForFile(app, app.getPackageName() + ".fileprovider", out);
                }
            } catch (Exception e) {
                uri = null;
            }
            Uri result = uri;
            activity.runOnUiThread(() -> done.accept(result));
        });
    }

    private static void copy(InputStream in, @Nullable OutputStream out) throws IOException {
        if (out == null) {
            throw new IOException("no output");
        }
        byte[] buf = new byte[16 * 1024];
        int n;
        while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
        }
    }
}
