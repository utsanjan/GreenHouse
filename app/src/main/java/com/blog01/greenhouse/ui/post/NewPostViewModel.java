package com.blog01.greenhouse.ui.post;

import android.app.Application;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;

import com.blog01.greenhouse.data.AccountRepository;
import com.blog01.greenhouse.data.PostRepository;
import com.blog01.greenhouse.data.UserRepository;

import java.util.ArrayList;
import java.util.List;

/** Holds the chosen photos and runs the upload, so rotating the screen doesn't lose either. */
public class NewPostViewModel extends AndroidViewModel {
    public static final class State {
        public final boolean busy;
        public final float progress;
        public final boolean done;
        public final Exception error;

        State(boolean busy, float progress, boolean done, Exception error) {
            this.busy = busy;
            this.progress = progress;
            this.done = done;
            this.error = error;
        }
    }

    private static final String KEY_IMAGES = "images";
    private final SavedStateHandle saved;
    private final MutableLiveData<State> state = new MutableLiveData<>(new State(false, 0, false, null));

    public NewPostViewModel(@NonNull Application app, @NonNull SavedStateHandle saved) {
        super(app);
        this.saved = saved;
    }

    public LiveData<ArrayList<Uri>> images() {
        return saved.getLiveData(KEY_IMAGES, new ArrayList<>());
    }

    public LiveData<State> state() {
        return state;
    }

    @NonNull
    private ArrayList<Uri> current() {
        ArrayList<Uri> list = saved.get(KEY_IMAGES);
        return list != null ? list : new ArrayList<>();
    }

    public void addImages(@NonNull List<Uri> uris) {
        ArrayList<Uri> list = new ArrayList<>(current());
        for (Uri u : uris) {
            if (list.size() < PostRepository.MAX_IMAGES && !list.contains(u)) {
                list.add(u);
            }
        }
        saved.set(KEY_IMAGES, list);
    }

    public void removeImage(@NonNull Uri uri) {
        ArrayList<Uri> list = new ArrayList<>(current());
        list.remove(uri);
        saved.set(KEY_IMAGES, list);
    }

    public int imageCount() {
        return current().size();
    }

    public void publish(@NonNull String text) {
        String uid = AccountRepository.uid();
        State s = state.getValue();
        if (uid == null || (s != null && s.busy)) {
            return;
        }
        state.setValue(new State(true, 0, false, null));
        PostRepository.create(getApplication(), uid, UserRepository.cached(uid), text, current(),
                        f -> state.postValue(new State(true, f, false, null)))
                .addOnSuccessListener(key -> state.setValue(new State(false, 1, true, null)))
                .addOnFailureListener(e -> state.setValue(new State(false, 0, false, e)));
    }

    /** Called once the error has been shown. */
    public void errorShown() {
        state.setValue(new State(false, 0, false, null));
    }
}
