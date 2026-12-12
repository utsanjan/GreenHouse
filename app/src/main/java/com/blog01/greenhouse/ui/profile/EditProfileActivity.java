package com.blog01.greenhouse.ui.profile;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.blog01.greenhouse.R;
import com.blog01.greenhouse.data.AccountRepository;
import com.blog01.greenhouse.data.Db;
import com.blog01.greenhouse.data.UserRepository;
import com.blog01.greenhouse.databinding.ActivityEditProfileBinding;
import com.blog01.greenhouse.model.User;
import com.blog01.greenhouse.ui.MainActivity;
import com.blog01.greenhouse.ui.auth.LoginActivity;
import com.blog01.greenhouse.ui.common.Dialogs;
import com.blog01.greenhouse.ui.common.BaseActivity;
import com.blog01.greenhouse.ui.common.Images;
import com.blog01.greenhouse.ui.common.Ui;
import com.blog01.greenhouse.util.ProfileFields;
import com.blog01.greenhouse.util.Validators;
import com.bumptech.glide.Glide;
import com.google.android.material.datepicker.CalendarConstraints;
import com.google.android.material.datepicker.DateValidatorPointBackward;
import com.google.android.material.datepicker.MaterialDatePicker;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** First-time profile setup and later edits. */
public class EditProfileActivity extends BaseActivity {
    private static final String EXTRA_SETUP = "setup";

    private ActivityEditProfileBinding b;
    private EditProfileViewModel vm;
    private boolean setup;
    private String uid;
    @Nullable private User original;
    private List<String> countries;
    private boolean saving;
    private ActivityResultLauncher<PickVisualMediaRequest> pick;
    private ActivityResultLauncher<Intent> crop;

    public static Intent setup(@NonNull Context context) {
        return new Intent(context, EditProfileActivity.class).putExtra(EXTRA_SETUP, true);
    }

    public static Intent edit(@NonNull Context context) {
        return new Intent(context, EditProfileActivity.class);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        uid = requireUid();
        if (uid == null) {
            return;
        }
        setup = getIntent().getBooleanExtra(EXTRA_SETUP, false);
        b = ActivityEditProfileBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        vm = new ViewModelProvider(this).get(EditProfileViewModel.class);

        if (setup) {
            // The original setup screen: picture, username, full name and country.
            b.toolbar.setTitle(R.string.setup_title);
            b.btnSave.setText(R.string.save);
            for (View v : new View[]{b.etStatus, b.etDob, b.etGender, b.etRelationship,
                    b.labelStatus, b.labelDob, b.labelGender, b.labelRelationship}) {
                v.setVisibility(View.GONE);
            }
            // Signing out is the only way back from setup.
            b.toolbar.setNavigationIcon(R.drawable.ic_logout);
            b.toolbar.setNavigationContentDescription(R.string.logout);
            b.toolbar.setNavigationOnClickListener(v -> signOut());
        } else {
            setUpToolbar(b.toolbar);
            b.toolbar.setTitle(R.string.edit_profile);
        }

        b.etGender.setSimpleItems(R.array.genders);
        b.etRelationship.setSimpleItems(R.array.relationship_statuses);
        b.etDob.setOnClickListener(v -> pickDate());
        b.etGender.setOnClickListener(v -> b.etGender.showDropDown());
        b.etRelationship.setOnClickListener(v -> b.etRelationship.showDropDown());
        b.etDob.setOnLongClickListener(v -> {
            b.etDob.setText(null);
            return true;
        });
        countries = ProfileFields.countries();
        b.etCountry.setSimpleItems(countries.toArray(new String[0]));
        b.etCountry.setOnItemClickListener((parent, v, position, id) -> b.etCountry.setError(null));

        TextWatcher changes = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                updateSaveButton();
            }
        };
        for (TextView v : fields()) {
            v.addTextChangedListener(changes);
        }

        pick = registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
            if (uri != null) {
                crop.launch(CropActivity.intent(this, uri));
            }
        });
        crop = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), r -> {
            if (r.getResultCode() == RESULT_OK && r.getData() != null && r.getData().getData() != null) {
                vm.setAvatar(r.getData().getData());
            } else if (r.getResultCode() == RESULT_FIRST_USER) {
                showMessage(R.string.error_image);
            }
        });
        b.avatar.setOnClickListener(v -> pick.launch(new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE).build()));

        UserRepository.profile(uid).observe(this, u -> {
            original = u;
            if (!vm.formLoaded()) {
                fill(u);
                vm.markFormLoaded();
            }
            if (u != null && vm.baseline == null) {
                vm.baseline = snapshot();
            }
            showAvatar();
            updateSaveButton();
        });
        vm.avatar().observe(this, uri -> {
            showAvatar();
            updateSaveButton();
        });
        b.btnSave.setOnClickListener(v -> save());

        vm.status().observe(this, s -> {
            boolean saving = s == EditProfileViewModel.Status.SAVING;
            b.progress.setVisibility(saving ? View.VISIBLE : View.INVISIBLE);
            this.saving = saving;
            updateSaveButton();
            b.avatar.setEnabled(!saving);
            if (s == EditProfileViewModel.Status.SAVED) {
                if (setup) {
                    startActivity(new Intent(this, MainActivity.class)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
                } else {
                    setResult(RESULT_OK);
                }
                finish();
            } else if (s == EditProfileViewModel.Status.FAILED) {
                Exception e = vm.error();
                if (e instanceof UserRepository.UsernameTakenException) {
                    b.etUsername.setError(getString(R.string.error_username_taken));
                    b.etUsername.requestFocus();
                } else {
                    showError(e);
                }
                vm.errorShown();
            }
        });

        if (!setup) {
            // Ask before throwing away edits.
            getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
                @Override
                public void handleOnBackPressed() {
                    if (hasChanges() && !saving) {
                        Dialogs.confirm(EditProfileActivity.this, R.string.discard_changes_title, null,
                                R.string.discard, EditProfileActivity.this::finish);
                    } else {
                        finish();
                    }
                }
            });
        }
        if (setup) {
            getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
                @Override
                public void handleOnBackPressed() {
                    moveTaskToBack(true);
                }
            });
        }
    }

    private void fill(@Nullable User u) {
        if (u == null) {
            return;
        }
        b.etFullname.setText(User.clean(u.fullname));
        b.etUsername.setText(User.clean(u.username));
        b.etStatus.setText(User.clean(u.status));
        b.etCountry.setText(User.clean(u.country), false);
        b.etDob.setText(ProfileFields.displayDob(User.clean(u.dob)));
        b.etGender.setText(User.clean(u.gender), false);
        b.etRelationship.setText(User.clean(u.relationshipstatus), false);
    }

    private TextView[] fields() {
        return new TextView[]{b.etStatus, b.etUsername, b.etFullname, b.etCountry,
                b.etDob, b.etGender, b.etRelationship};
    }

    private List<String> snapshot() {
        List<String> values = new ArrayList<>();
        for (TextView v : fields()) {
            values.add(v.getText().toString().trim());
        }
        return values;
    }

    /** Save is available once something has changed (always during first-time setup). */
    private boolean hasChanges() {
        return vm.avatar().getValue() != null || (vm.baseline != null && !vm.baseline.equals(snapshot()));
    }

    private void updateSaveButton() {
        boolean changed = setup || hasChanges();
        boolean enabled = changed && !saving;
        b.btnSave.setEnabled(enabled);
        b.btnSave.setAlpha(enabled ? 1f : 0.45f);
    }

    private void showAvatar() {
        Uri pending = vm.avatar().getValue();
        if (pending != null) {
            Glide.with(b.avatar).load(pending).centerCrop().into(b.avatar);
        } else {
            Images.avatar(b.avatar, original != null ? original.profileimage : null, Ui.text(b.etFullname));
        }
    }

    private void pickDate() {
        LocalDate current = ProfileFields.parseDob(Ui.text(b.etDob));
        LocalDate start = current != null ? current : LocalDate.now().minusYears(18);
        long selection = start.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
        MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                .setTitleText(R.string.date_of_birth)
                .setSelection(selection)
                .setInputMode(MaterialDatePicker.INPUT_MODE_CALENDAR)
                .setCalendarConstraints(new CalendarConstraints.Builder()
                        .setEnd(System.currentTimeMillis())
                        .setValidator(DateValidatorPointBackward.now())
                        .build())
                .build();
        picker.addOnPositiveButtonClickListener(ms -> {
            LocalDate date = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate();
            b.etDob.setText(ProfileFields.DOB.format(date));
        });
        picker.show(getSupportFragmentManager(), "dob");
    }

    private void save() {
        String name = Ui.text(b.etFullname);
        String username = Validators.normalizeUsername(Ui.text(b.etUsername));
        boolean ok = true;
        if (name.isEmpty()) {
            b.etFullname.setError(getString(R.string.error_name_required));
            ok = false;
        } else if (name.length() > 50) {
            b.etFullname.setError(getString(R.string.error_too_long));
            ok = false;
        }
        if (!Validators.isValidUsername(username)) {
            b.etUsername.setError(getString(R.string.error_username_invalid));
            ok = false;
        }
        String status = Ui.text(b.etStatus);
        if (status.length() > 150) {
            b.etStatus.setError(getString(R.string.error_too_long));
            ok = false;
        }
        String country = Ui.text(b.etCountry);
        String knownCountry = ProfileFields.matchCountry(country, countries);
        String originalCountry = original != null ? User.clean(original.country) : "";
        if (knownCountry != null) {
            country = knownCountry;
        } else if (!country.isEmpty() && !country.equals(originalCountry)) {
            // Older profiles may hold a name outside the list; keep it unless it was edited.
            b.etCountry.setError(getString(R.string.error_country_unknown));
            ok = false;
        }
        if (!ok) {
            return;
        }
        Ui.hideKeyboard(b.getRoot());
        Map<String, Object> fields = new HashMap<>();
        fields.put(Db.FULLNAME, name);
        fields.put(Db.USERNAME, username);
        fields.put(Db.STATUS, emptyToNull(status));
        fields.put(Db.COUNTRY, emptyToNull(country));
        fields.put(Db.DOB, emptyToNull(Ui.text(b.etDob)));
        fields.put(Db.GENDER, emptyToNull(Ui.text(b.etGender)));
        fields.put(Db.RELATIONSHIP, emptyToNull(Ui.text(b.etRelationship)));
        vm.save(uid, fields, original);
    }

    @Nullable
    private static String emptyToNull(String s) {
        return s.isEmpty() ? null : s;
    }

    private void signOut() {
        AccountRepository.signOut();
        startActivity(new Intent(this, LoginActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        finish();
    }
}
