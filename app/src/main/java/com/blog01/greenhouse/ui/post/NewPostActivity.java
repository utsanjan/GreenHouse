package com.blog01.greenhouse.ui.post;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import android.content.SharedPreferences;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.blog01.greenhouse.R;
import com.blog01.greenhouse.data.PostRepository;
import com.blog01.greenhouse.databinding.ActivityNewPostBinding;
import com.blog01.greenhouse.ui.common.BaseActivity;
import com.blog01.greenhouse.ui.common.Dialogs;
import com.blog01.greenhouse.ui.common.SimpleTextWatcher;
import com.blog01.greenhouse.ui.common.Ui;
import com.blog01.greenhouse.util.Validators;

/** Write a post with text, up to four photos, or both. */
public class NewPostActivity extends BaseActivity {
    private ActivityNewPostBinding b;
    private NewPostViewModel vm;
    private ActivityResultLauncher<PickVisualMediaRequest> pickMany;
    private ActivityResultLauncher<PickVisualMediaRequest> pickOne;

    private static final String PREFS_DRAFTS = "drafts";
    private static final String KEY_DRAFT = "new_post";

    public static Intent intent(@NonNull Context context) {
        return new Intent(context, NewPostActivity.class);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String me = requireUid();
        if (me == null) {
            return;
        }
        b = ActivityNewPostBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        setUpToolbar(b.toolbar);
        vm = new ViewModelProvider(this).get(NewPostViewModel.class);

        pickMany = registerForActivityResult(
                new ActivityResultContracts.PickMultipleVisualMedia(PostRepository.MAX_IMAGES), vm::addImages);
        pickOne = registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
            if (uri != null) {
                vm.addImages(java.util.Collections.singletonList(uri));
            }
        });
        b.btnAddPhotos.setOnClickListener(v -> pickPhotos());
        b.photoHint.setOnClickListener(v -> {
            if (vm.imageCount() > 0 && vm.imageCount() < PostRepository.MAX_IMAGES) {
                pickPhotos();
            }
        });

        SelectedImageAdapter adapter = new SelectedImageAdapter(vm::removeImage);
        b.images.setAdapter(adapter);
        vm.images().observe(this, list -> {
            adapter.submitList(list);
            // The original big image picker until photos are chosen, then their thumbnails.
            Ui.visible(b.btnAddPhotos, list.isEmpty());
            Ui.visible(b.images, !list.isEmpty());
            int left = PostRepository.MAX_IMAGES - list.size();
            if (list.isEmpty()) {
                b.photoHint.setText(R.string.photo_hint);
            } else if (left > 0) {
                b.photoHint.setText(R.string.add_more_photos);
            } else {
                b.photoHint.setText(getResources().getQuantityString(R.plurals.max_photos,
                        PostRepository.MAX_IMAGES, PostRepository.MAX_IMAGES));
            }
            updatePublish();
        });

        b.btnPublish.setOnClickListener(v -> {
            Ui.hideKeyboard(b.getRoot());
            vm.publish(Ui.text(b.etText));
        });
        b.etText.addTextChangedListener(new SimpleTextWatcher(this::updatePublish));
        updatePublish();

        vm.state().observe(this, s -> {
            Ui.visible(b.progress, s.busy);
            b.progress.setProgress(Math.round(s.progress * 100));
            Ui.visible(b.progressText, s.busy);
            if (s.busy) {
                b.progressText.setText(vm.imageCount() > 0
                        ? getString(R.string.uploading_percent, Math.round(s.progress * 100))
                        : getString(R.string.posting));
            }
            b.etText.setEnabled(!s.busy);
            b.btnAddPhotos.setEnabled(!s.busy);
            adapter.setEnabled(!s.busy);
            updatePublish();
            if (s.done) {
                drafts().edit().remove(KEY_DRAFT).apply();
                setResult(RESULT_OK);
                finish();
            } else if (s.error != null) {
                showError(s.error);
                vm.errorShown();
            }
        });

        // Pick up text saved as a draft last time.
        if (savedInstanceState == null) {
            String draft = drafts().getString(KEY_DRAFT, null);
            if (draft != null && !draft.isEmpty()) {
                b.etText.setText(draft);
                b.etText.setSelection(b.etText.length());
                showMessage(R.string.draft_restored);
            }
        }

        // Ask before throwing away what's written: keep it as a draft, discard it, or stay.
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                NewPostViewModel.State s = vm.state().getValue();
                boolean busy = s != null && s.busy;
                String text = Ui.text(b.etText);
                if (busy) {
                    Dialogs.confirm(NewPostActivity.this, R.string.cancel_upload_title, null, R.string.discard,
                            NewPostActivity.this::finish);
                } else if (!text.isEmpty()) {
                    new MaterialAlertDialogBuilder(NewPostActivity.this)
                            .setTitle(R.string.save_draft_title)
                            .setMessage(vm.imageCount() > 0 ? getString(R.string.draft_no_photos) : null)
                            .setPositiveButton(R.string.save_draft, (d, w) -> {
                                drafts().edit().putString(KEY_DRAFT, text).apply();
                                finish();
                            })
                            .setNegativeButton(R.string.discard, (d, w) -> {
                                drafts().edit().remove(KEY_DRAFT).apply();
                                finish();
                            })
                            .setNeutralButton(R.string.keep_editing, null)
                            .show();
                } else if (vm.imageCount() > 0) {
                    Dialogs.confirm(NewPostActivity.this, R.string.discard_title, null, R.string.discard,
                            NewPostActivity.this::finish);
                } else {
                    drafts().edit().remove(KEY_DRAFT).apply();
                    finish();
                }
            }
        });
    }

    private SharedPreferences drafts() {
        return getSharedPreferences(PREFS_DRAFTS, MODE_PRIVATE);
    }

    private void pickPhotos() {
        PickVisualMediaRequest request = new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                .build();
        // The multi-picker needs room for at least two more photos.
        if (PostRepository.MAX_IMAGES - vm.imageCount() >= 2) {
            pickMany.launch(request);
        } else {
            pickOne.launch(request);
        }
    }

    private void updatePublish() {
        if (vm == null) {
            return;
        }
        String text = Ui.text(b.etText);
        b.charCount.setText(getString(R.string.char_count, text.length(), Validators.MAX_POST_LENGTH));
        NewPostViewModel.State s = vm.state().getValue();
        boolean busy = s != null && s.busy;
        boolean ok = !busy && (!text.isEmpty() || vm.imageCount() > 0) && text.length() <= Validators.MAX_POST_LENGTH;
        b.btnPublish.setEnabled(ok);
        b.btnPublish.setAlpha(ok ? 1f : 0.5f);
    }
}
