package com.blog01.greenhouse.ui.photo;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.GestureDetector;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.VelocityTracker;
import android.view.ViewParent;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatImageView;

/**
 * A photo you can pinch or double-tap to zoom and drag around. At normal size, dragging it
 * up or down moves it off to close the viewer.
 */
public class ZoomImageView extends AppCompatImageView {

    public interface Listener {
        void onTap();

        /** 0 at rest, 1 when dragged a full screen height away. */
        void onDismissProgress(float progress);

        void onDismiss();

        /** Held without moving: offer to save or share the photo. */
        default void onLongPress() {
        }
    }

    private static final float MAX_SCALE = 5f;
    private static final float DOUBLE_TAP_SCALE = 2.5f;

    private final Matrix base = new Matrix();
    private final Matrix matrix = new Matrix();
    private final float[] values = new float[9];
    private final RectF rect = new RectF();
    private final ScaleGestureDetector scaleDetector;
    private final GestureDetector gestureDetector;
    private final float touchSlop;
    @Nullable private Listener listener;
    @Nullable private ValueAnimator animator;
    @Nullable private VelocityTracker velocity;

    // Swipe-to-close state.
    private boolean dismissing;
    private float downX;
    private float downY;

    public ZoomImageView(@NonNull Context context) {
        this(context, null);
    }

    public ZoomImageView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setScaleType(ScaleType.MATRIX);
        touchSlop = android.view.ViewConfiguration.get(context).getScaledTouchSlop();
        scaleDetector = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(@NonNull ScaleGestureDetector d) {
                float target = clamp(scale() * d.getScaleFactor(), 1f, MAX_SCALE);
                float factor = target / scale();
                matrix.postScale(factor, factor, d.getFocusX(), d.getFocusY());
                fixTranslation();
                return true;
            }
        });
        gestureDetector = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(@NonNull MotionEvent e) {
                return true;
            }

            @Override
            public boolean onSingleTapConfirmed(@NonNull MotionEvent e) {
                if (listener != null) {
                    listener.onTap();
                }
                return true;
            }

            @Override
            public void onLongPress(@NonNull MotionEvent e) {
                if (listener != null && !isZoomed() && !scaleDetector.isInProgress()) {
                    performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                    listener.onLongPress();
                }
            }

            @Override
            public boolean onDoubleTap(@NonNull MotionEvent e) {
                animateScale(scale() > 1.05f ? 1f : DOUBLE_TAP_SCALE, e.getX(), e.getY());
                return true;
            }

            @Override
            public boolean onScroll(@Nullable MotionEvent e1, @NonNull MotionEvent e2, float dx, float dy) {
                if (isZoomed() && !scaleDetector.isInProgress()) {
                    matrix.postTranslate(-dx, -dy);
                    fixTranslation();
                }
                return true;
            }
        });
    }

    public void setListener(@Nullable Listener listener) {
        this.listener = listener;
    }

    public boolean isZoomed() {
        return scale() > 1.01f;
    }

    /** Back to the whole photo, e.g. when paging away. */
    public void resetZoom() {
        cancelAnimation();
        matrix.set(base);
        setImageMatrix(matrix);
    }

    @Override
    public void setImageDrawable(@Nullable Drawable drawable) {
        super.setImageDrawable(drawable);
        fitToView();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        fitToView();
    }

    /** The base matrix shows the whole photo, centred (like fitCenter). */
    private void fitToView() {
        Drawable d = getDrawable();
        int vw = getWidth() - getPaddingLeft() - getPaddingRight();
        int vh = getHeight() - getPaddingTop() - getPaddingBottom();
        if (d == null || vw <= 0 || vh <= 0 || d.getIntrinsicWidth() <= 0 || d.getIntrinsicHeight() <= 0) {
            return;
        }
        base.setRectToRect(new RectF(0, 0, d.getIntrinsicWidth(), d.getIntrinsicHeight()),
                new RectF(0, 0, vw, vh), Matrix.ScaleToFit.CENTER);
        matrix.set(base);
        setImageMatrix(matrix);
    }

    /** Zoom relative to the fitted size. */
    private float scale() {
        base.getValues(values);
        float b = values[Matrix.MSCALE_X];
        matrix.getValues(values);
        return b == 0 ? 1f : values[Matrix.MSCALE_X] / b;
    }

    /** Keeps the photo filling the screen when bigger than it, and centred when smaller. */
    private void fixTranslation() {
        Drawable d = getDrawable();
        if (d == null) {
            return;
        }
        rect.set(0, 0, d.getIntrinsicWidth(), d.getIntrinsicHeight());
        matrix.mapRect(rect);
        float w = getWidth();
        float h = getHeight();
        float dx = 0;
        float dy = 0;
        if (rect.width() <= w) {
            dx = (w - rect.width()) / 2f - rect.left;
        } else if (rect.left > 0) {
            dx = -rect.left;
        } else if (rect.right < w) {
            dx = w - rect.right;
        }
        if (rect.height() <= h) {
            dy = (h - rect.height()) / 2f - rect.top;
        } else if (rect.top > 0) {
            dy = -rect.top;
        } else if (rect.bottom < h) {
            dy = h - rect.bottom;
        }
        matrix.postTranslate(dx, dy);
        setImageMatrix(matrix);
    }

    /** Whether a horizontal drag of {@code dx} can still pan the zoomed photo. */
    private boolean canPan(float dx) {
        Drawable d = getDrawable();
        if (d == null || !isZoomed()) {
            return false;
        }
        rect.set(0, 0, d.getIntrinsicWidth(), d.getIntrinsicHeight());
        matrix.mapRect(rect);
        return dx > 0 ? rect.left < -1 : rect.right > getWidth() + 1;
    }

    private void animateScale(float target, float fx, float fy) {
        cancelAnimation();
        float start = scale();
        animator = ValueAnimator.ofFloat(start, target);
        animator.setDuration(220);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(a -> {
            float s = (float) a.getAnimatedValue();
            float factor = s / scale();
            matrix.postScale(factor, factor, fx, fy);
            fixTranslation();
        });
        animator.start();
    }

    private void cancelAnimation() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(@NonNull MotionEvent e) {
        if (velocity == null) {
            velocity = VelocityTracker.obtain();
        }
        velocity.addMovement(e);
        ViewParent parent = getParent();

        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                cancelAnimation();
                downX = e.getX();
                downY = e.getRawY();
                dismissing = false;
                // While zoomed the pager must not steal the drag.
                if (parent != null) {
                    parent.requestDisallowInterceptTouchEvent(isZoomed());
                }
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                if (parent != null) {
                    parent.requestDisallowInterceptTouchEvent(true);
                }
                break;
            case MotionEvent.ACTION_MOVE:
                float dx = e.getX() - downX;
                float dy = e.getRawY() - downY;
                if (isZoomed()) {
                    // At the photo's edge, let the pager move to the next photo.
                    if (parent != null && Math.abs(dx) > Math.abs(dy) && !canPan(dx)) {
                        parent.requestDisallowInterceptTouchEvent(false);
                    }
                } else if (!scaleDetector.isInProgress() && e.getPointerCount() == 1) {
                    if (!dismissing && Math.abs(dy) > touchSlop && Math.abs(dy) > Math.abs(dx)) {
                        dismissing = true;
                        if (parent != null) {
                            parent.requestDisallowInterceptTouchEvent(true);
                        }
                    }
                    if (dismissing) {
                        setTranslationY(dy);
                        if (listener != null) {
                            listener.onDismissProgress(Math.min(1f, Math.abs(dy) / getHeight()));
                        }
                        return true;
                    }
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (dismissing) {
                    dismissing = false;
                    velocity.computeCurrentVelocity(1000);
                    float vy = velocity.getYVelocity();
                    boolean flung = Math.abs(vy) > 2500 && Math.signum(vy) == Math.signum(getTranslationY());
                    if (e.getActionMasked() == MotionEvent.ACTION_UP
                            && (Math.abs(getTranslationY()) > getHeight() * 0.18f || flung)) {
                        if (listener != null) {
                            listener.onDismiss();
                        }
                    } else {
                        animate().translationY(0).setDuration(180)
                                .setUpdateListener(a -> {
                                    if (listener != null) {
                                        listener.onDismissProgress(Math.min(1f,
                                                Math.abs(getTranslationY()) / getHeight()));
                                    }
                                }).start();
                    }
                }
                velocity.recycle();
                velocity = null;
                break;
            default:
                break;
        }
        scaleDetector.onTouchEvent(e);
        gestureDetector.onTouchEvent(e);
        return true;
    }

    private static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }
}
