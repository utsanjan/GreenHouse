package com.blog01.greenhouse.ui.common;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.blog01.greenhouse.R;

/** Small page dots under a photo carousel; the current page is a wider green pill. */
public class DotsIndicator extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dot;
    private final float gap;
    private final float active;
    private final int onColor;
    private final int offColor;
    private int count;
    private int selected;

    public DotsIndicator(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        float d = getResources().getDisplayMetrics().density;
        dot = 6 * d;
        gap = 5 * d;
        active = 16 * d;
        onColor = ContextCompat.getColor(context, R.color.colorPrimaryDark);
        offColor = ContextCompat.getColor(context, R.color.dot_off);
    }

    public void set(int count, int selected) {
        if (count == this.count && selected == this.selected) {
            return;
        }
        boolean resize = count != this.count;
        this.count = count;
        this.selected = selected;
        if (resize) {
            requestLayout();
        }
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = count <= 0 ? 0 : (int) Math.ceil(active + (count - 1) * (dot + gap));
        setMeasuredDimension(resolveSize(w, widthMeasureSpec), resolveSize((int) Math.ceil(dot), heightMeasureSpec));
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        float x = (getWidth() - (active + (count - 1) * (dot + gap))) / 2f;
        float r = dot / 2f;
        float cy = getHeight() / 2f;
        for (int i = 0; i < count; i++) {
            float w = i == selected ? active : dot;
            paint.setColor(i == selected ? onColor : offColor);
            canvas.drawRoundRect(x, cy - r, x + w, cy + r, r, r, paint);
            x += w + gap;
        }
    }
}
