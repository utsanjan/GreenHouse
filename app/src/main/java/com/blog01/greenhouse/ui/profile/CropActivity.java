package com.blog01.greenhouse.ui.profile;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;
import androidx.core.content.IntentCompat;

import com.blog01.greenhouse.R;
import com.blog01.greenhouse.databinding.ActivityCropBinding;
import com.blog01.greenhouse.ui.common.BaseActivity;
import com.canhub.cropper.CropImageView;

import java.io.File;

/** Square crop for profile pictures. Returns the cropped image's content:// URI. */
public class CropActivity extends BaseActivity {
    private static final String EXTRA_SOURCE = "source";
    private static final int MAX_SIZE_PX = 1024;

    private ActivityCropBinding b;

    public static Intent intent(@NonNull Context context, @NonNull Uri source) {
        return new Intent(context, CropActivity.class).putExtra(EXTRA_SOURCE, source);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Uri source = IntentCompat.getParcelableExtra(getIntent(), EXTRA_SOURCE, Uri.class);
        if (source == null) {
            finish();
            return;
        }
        b = ActivityCropBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        setUpToolbar(b.toolbar);

        CropImageView crop = b.cropView;
        crop.setGuidelines(CropImageView.Guidelines.ON);
        crop.setFixedAspectRatio(true);
        crop.setAspectRatio(1, 1);
        crop.setOnSetImageUriCompleteListener((view, uri, error) -> {
            if (error != null) {
                finishWith(null);
            }
        });
        crop.setOnCropImageCompleteListener((view, result) ->
                finishWith(result.isSuccessful() ? result.getUriContent() : null));
        if (savedInstanceState == null) {
            crop.setImageUriAsync(source);
        }

        b.toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.action_rotate) {
                crop.rotateImage(90);
                return true;
            }
            if (item.getItemId() == R.id.action_done) {
                item.setEnabled(false);
                crop.croppedImageAsync(Bitmap.CompressFormat.JPEG, 90, MAX_SIZE_PX, MAX_SIZE_PX,
                        CropImageView.RequestSizeOptions.RESIZE_INSIDE, outputUri());
                return true;
            }
            return false;
        });
    }

    /** The cropper only writes to content:// URIs, so share a cache file through our FileProvider. */
    private Uri outputUri() {
        File dir = new File(getCacheDir(), "crops");
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        File file = new File(dir, "avatar_" + System.currentTimeMillis() + ".jpg");
        return FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", file);
    }

    private void finishWith(@Nullable Uri cropped) {
        if (cropped != null) {
            setResult(RESULT_OK, new Intent().setData(cropped));
        } else {
            setResult(RESULT_FIRST_USER);
        }
        finish();
    }
}
