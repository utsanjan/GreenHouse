package com.blog01.greenhouse.ui.profile;

import android.app.Application;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;

import com.blog01.greenhouse.data.CloudinaryUploader;
import com.blog01.greenhouse.data.Db;
import com.blog01.greenhouse.data.Tasks2;
import com.blog01.greenhouse.data.UserRepository;
import com.blog01.greenhouse.model.User;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;

import java.util.Map;

/** Keeps the new photo and the save in progress across rotation. */
public class EditProfileViewModel extends AndroidViewModel {
    public enum Status { IDLE, SAVING, SAVED, FAILED }

    private static final String KEY_AVATAR = "avatar";
    private static final String KEY_LOADED = "loaded";

    private final SavedStateHandle saved;
    /** The form's values as loaded, so Save knows when something has changed. Kept across rotation. */
    @Nullable public java.util.List<String> baseline;
    private final MutableLiveData<Status> status = new MutableLiveData<>(Status.IDLE);
    @Nullable private Exception error;

    public EditProfileViewModel(@NonNull Application app, @NonNull SavedStateHandle saved) {
        super(app);
        this.saved = saved;
    }

    public LiveData<Uri> avatar() {
        return saved.getLiveData(KEY_AVATAR);
    }

    public void setAvatar(@Nullable Uri uri) {
        saved.set(KEY_AVATAR, uri);
    }

    /** True once the form was filled from the stored profile (so edits aren't overwritten). */
    public boolean formLoaded() {
        return Boolean.TRUE.equals(saved.get(KEY_LOADED));
    }

    public void markFormLoaded() {
        saved.set(KEY_LOADED, true);
    }

    public LiveData<Status> status() {
        return status;
    }

    @Nullable
    public Exception error() {
        return error;
    }

    public void save(@NonNull String uid, @NonNull Map<String, Object> fields, @Nullable User original) {
        if (status.getValue() == Status.SAVING) {
            return;
        }
        status.setValue(Status.SAVING);
        Uri avatar = saved.get(KEY_AVATAR);
        Task<String> upload = avatar != null
                ? CloudinaryUploader.upload(getApplication(), avatar, CloudinaryUploader.FOLDER_PROFILES)
                : Tasks.forResult(null);
        upload.continueWithTask(t -> {
            String url = Tasks2.result(t);
            if (url != null) {
                fields.put(Db.PROFILE_IMAGE, url);
            }
            return UserRepository.saveProfile(uid, fields, original);
        }).addOnSuccessListener(v -> {
            saved.set(KEY_AVATAR, null);
            status.setValue(Status.SAVED);
        }).addOnFailureListener(e -> {
            error = e;
            status.setValue(Status.FAILED);
        });
    }

    public void errorShown() {
        status.setValue(Status.IDLE);
    }
}
