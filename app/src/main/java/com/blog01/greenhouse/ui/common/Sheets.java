package com.blog01.greenhouse.ui.common;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.widget.TextViewCompat;

import com.blog01.greenhouse.R;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import java.util.Set;

/** Shows a menu's visible items as a bottom sheet with icons: easier to reach than a popup. */
public final class Sheets {
    public interface OnItem {
        void on(@NonNull MenuItem item);
    }

    private Sheets() {
    }

    public static void menu(@NonNull Context context, @NonNull Menu menu, @NonNull Set<Integer> destructive,
                            @NonNull OnItem onItem) {
        BottomSheetDialog sheet = new BottomSheetDialog(context);
        float d = context.getResources().getDisplayMetrics().density;
        LinearLayout list = new LinearLayout(context);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, (int) (8 * d), 0, (int) (16 * d));

        View handle = new View(context);
        handle.setBackgroundResource(R.drawable.bg_sheet_handle);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams((int) (32 * d), (int) (4 * d));
        hp.gravity = android.view.Gravity.CENTER_HORIZONTAL;
        hp.bottomMargin = (int) (8 * d);
        list.addView(handle, hp);

        for (int i = 0; i < menu.size(); i++) {
            MenuItem item = menu.getItem(i);
            if (!item.isVisible()) {
                continue;
            }
            TextView row = new TextView(context, null, 0, R.style.Widget_GreenHouse_SettingsRow);
            row.setText(item.getTitle());
            boolean danger = destructive.contains(item.getItemId());
            int color = ContextCompat.getColor(context, danger ? R.color.danger : R.color.text_dark);
            row.setTextColor(color);
            Drawable icon = item.getIcon();
            if (icon != null) {
                row.setCompoundDrawablesRelativeWithIntrinsicBounds(icon.mutate(), null, null, null);
                TextViewCompat.setCompoundDrawableTintList(row, ColorStateList.valueOf(color));
            }
            row.setOnClickListener(v -> {
                sheet.dismiss();
                onItem.on(item);
            });
            list.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        sheet.setContentView(list);
        sheet.show();
    }
}
