package com.blog01.greenhouse.ui.common;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Bundle;
import android.content.res.Configuration;
import android.view.Gravity;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.blog01.greenhouse.R;
import com.blog01.greenhouse.data.AccountRepository;
import com.blog01.greenhouse.ui.auth.LoginActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.snackbar.Snackbar;

/** Edge-to-edge layout, toolbar wiring, snackbars and the signed-in check shared by all screens. */
public abstract class BaseActivity extends AppCompatActivity {

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        // A new screen picks up a changed Appearance setting before it is drawn.
        ThemeMode.applyIfChanged(this);
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
    }

    @Override
    public void setContentView(View view) {
        super.setContentView(view);
        applyInsets();
        // On tablets and in landscape, keep reading content to a comfortable, centred width.
        for (int id : new int[]{R.id.list, R.id.form, R.id.composer}) {
            View v = view.findViewById(id);
            if (v != null) {
                Ui.capWidth(v);
            }
        }
        View card = view.findViewById(R.id.content_card);
        if (card != null) {
            Ui.capWidthByMargins(card);
        }
    }

    /** Screens that return true get {@link #onNavigationBarInset} instead of bottom padding. */
    protected boolean drawsBehindNavigationBar() {
        return false;
    }

    /** Height of the navigation bar to keep clear, in px; called again whenever it changes. */
    protected void onNavigationBarInset(int bottom) {
    }

    /**
     * Screens with the green toolbar get a green status bar above it, like the original
     * app; the others (login, register) show the leaf photo behind it.
     */
    protected boolean hasGreenStatusBar() {
        return true;
    }

    /**
     * Pads the content for the status, navigation and keyboard bars, and paints the
     * leaf background (plus the green status-bar strip) behind the padding.
     */
    private void applyInsets() {
        View content = findViewById(android.R.id.content);
        Drawable leaves = ContextCompat.getDrawable(this, R.drawable.screen_background);
        Drawable strip = hasGreenStatusBar()
                ? ContextCompat.getDrawable(this, R.drawable.bg_bar) : new ColorDrawable(Color.TRANSPARENT);
        LayerDrawable background = new LayerDrawable(new Drawable[]{leaves, strip});
        background.setLayerGravity(1, Gravity.TOP | Gravity.FILL_HORIZONTAL);
        content.setBackground(background);
        ViewCompat.setOnApplyWindowInsetsListener(content, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            if (drawsBehindNavigationBar()) {
                // The screen pads its own scrolling content, so its surfaces reach the bottom edge.
                v.setPadding(bars.left, bars.top, bars.right, ime.bottom);
                onNavigationBarInset(ime.bottom > 0 ? 0 : bars.bottom);
            } else {
                v.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, ime.bottom));
            }
            background.setLayerHeight(1, bars.top);
            return WindowInsetsCompat.CONSUMED;
        });
        // Light icons on the green status bar, dark ones on the photo.
        // Dark icons only on the light photo by day; light icons on green and in dark mode.
        boolean night = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        WindowInsetsControllerCompat bars = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        bars.setAppearanceLightStatusBars(!hasGreenStatusBar() && !night);
        bars.setAppearanceLightNavigationBars(!night);
    }

    /** The signed-in user's id; if signed out, opens the login screen and returns null. */
    @Nullable
    protected String requireUid() {
        String uid = AccountRepository.uid();
        if (uid == null) {
            startActivity(new Intent(this, LoginActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            finish();
        }
        return uid;
    }

    protected void setUpToolbar(@NonNull MaterialToolbar toolbar) {
        toolbar.setNavigationIcon(R.drawable.ic_arrow_back);
        // ic_arrow_back is tinted by the toolbar's dark overlay, so it shows white.
        toolbar.setNavigationContentDescription(R.string.navigate_up);
        toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
    }

    public void showMessage(@NonNull CharSequence text) {
        Snackbar.make(findViewById(android.R.id.content), text, Snackbar.LENGTH_LONG).show();
    }

    public void showMessage(@StringRes int text) {
        showMessage(getString(text));
    }

    public void showError(@Nullable Exception e) {
        showMessage(Ui.errorText(this, e));
    }
}
