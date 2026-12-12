package com.blog01.greenhouse.data;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.blog01.greenhouse.BuildConfig;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.TaskCompletionSource;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okio.BufferedSink;

/**
 * Uploads images to Cloudinary with an unsigned upload preset and returns the
 * HTTPS URL to store in the database. Configure CLOUDINARY_CLOUD_NAME and
 * CLOUDINARY_UPLOAD_PRESET in local.properties.
 */
public final class CloudinaryUploader {

    public static final String FOLDER_POSTS = "greenhouse/posts";
    public static final String FOLDER_PROFILES = "greenhouse/profiles";
    public static final String FOLDER_CHATS = "greenhouse/chats";

    /** Longest side of uploaded photos; larger pictures are scaled down first. */
    private static final int MAX_SIDE = 2048;

    /** Receives upload progress from 0 to 1, on a background thread. */
    public interface ProgressListener {
        void onProgress(float fraction);
    }

    private static final OkHttpClient CLIENT = new OkHttpClient();
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final MediaType JPEG = MediaType.get("image/jpeg");
    private static final MediaType IMAGE = MediaType.get("image/*");

    private CloudinaryUploader() {
    }

    @NonNull
    public static Task<String> upload(@NonNull Context context, @NonNull Uri image, @NonNull String folder) {
        return upload(context, image, folder, null);
    }

    /** Uploads {@code image} into {@code folder}; the task's result is the image's secure URL. */
    @NonNull
    public static Task<String> upload(@NonNull Context context, @NonNull Uri image, @NonNull String folder,
                                      @Nullable ProgressListener progress) {
        TaskCompletionSource<String> result = new TaskCompletionSource<>();
        ContentResolver resolver = context.getApplicationContext().getContentResolver();
        EXECUTOR.execute(() -> {
            try {
                result.setResult(uploadBlocking(resolver, image, folder, progress));
            } catch (Exception e) {
                result.setException(e);
            }
        });
        return result.getTask();
    }

    private static String uploadBlocking(ContentResolver resolver, Uri image, String folder,
                                         @Nullable ProgressListener progress) throws Exception {
        if (BuildConfig.CLOUDINARY_CLOUD_NAME.isEmpty() || BuildConfig.CLOUDINARY_UPLOAD_PRESET.isEmpty()) {
            throw new IllegalStateException("Cloudinary is not configured (see local.properties).");
        }
        byte[] bytes = shrink(resolver, image);
        MediaType type = JPEG;
        if (bytes == null) {
            bytes = readAll(resolver, image);
            type = IMAGE;
        }
        RequestBody file = new ProgressBody(RequestBody.create(bytes, type), progress);
        RequestBody body = new MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("upload_preset", BuildConfig.CLOUDINARY_UPLOAD_PRESET)
                .addFormDataPart("folder", folder)
                .addFormDataPart("file", "image.jpg", file)
                .build();
        Request request = new Request.Builder()
                .url("https://api.cloudinary.com/v1_1/" + BuildConfig.CLOUDINARY_CLOUD_NAME + "/image/upload")
                .post(body)
                .build();
        try (Response response = CLIENT.newCall(request).execute()) {
            String text = response.body().string();
            JSONObject json = new JSONObject(text);
            if (!response.isSuccessful()) {
                JSONObject error = json.optJSONObject("error");
                throw new IOException(error != null ? error.optString("message") : "Upload failed (" + response.code() + ")");
            }
            return json.getString("secure_url");
        }
    }

    /** Decodes, rotates and scales the photo down to a JPEG; null if the platform can't. */
    @Nullable
    private static byte[] shrink(ContentResolver resolver, Uri image) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return null;
        }
        try {
            Bitmap bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, image), (decoder, info, src) -> {
                int w = info.getSize().getWidth();
                int h = info.getSize().getHeight();
                int longest = Math.max(w, h);
                if (longest > MAX_SIDE) {
                    float scale = MAX_SIDE / (float) longest;
                    decoder.setTargetSize(Math.round(w * scale), Math.round(h * scale));
                }
                decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            });
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out);
            bitmap.recycle();
            return out.toByteArray();
        } catch (Exception | OutOfMemoryError e) {
            return null;
        }
    }

    private static byte[] readAll(ContentResolver resolver, Uri image) throws IOException {
        try (InputStream in = resolver.openInputStream(image)) {
            if (in == null) {
                throw new IOException("Cannot read the selected image.");
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[16 * 1024];
            for (int n; (n = in.read(buffer)) != -1; ) {
                out.write(buffer, 0, n);
            }
            return out.toByteArray();
        }
    }

    /** Reports how much of the body has been written to the network. */
    private static final class ProgressBody extends RequestBody {
        private final RequestBody delegate;
        @Nullable private final ProgressListener listener;

        ProgressBody(RequestBody delegate, @Nullable ProgressListener listener) {
            this.delegate = delegate;
            this.listener = listener;
        }

        @Nullable
        @Override
        public MediaType contentType() {
            return delegate.contentType();
        }

        @Override
        public long contentLength() throws IOException {
            return delegate.contentLength();
        }

        @Override
        public void writeTo(@NonNull BufferedSink sink) throws IOException {
            if (listener == null) {
                delegate.writeTo(sink);
                return;
            }
            long total = contentLength();
            okio.Buffer buffer = new okio.Buffer();
            delegate.writeTo(buffer);
            long written = 0;
            while (!buffer.exhausted()) {
                long n = Math.min(16 * 1024, buffer.size());
                sink.write(buffer, n);
                sink.flush();
                written += n;
                listener.onProgress(total > 0 ? written / (float) total : 0f);
            }
        }
    }
}
