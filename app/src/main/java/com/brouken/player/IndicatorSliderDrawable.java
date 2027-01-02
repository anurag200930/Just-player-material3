package com.brouken.player;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** Reusable, smoothly animated Material 3 vertical slider for volume and brightness. */
class IndicatorSliderDrawable extends Drawable {

    private static final long ANIM_DURATION_MS = 110L;

    private final float density;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private float targetFraction;
    private float currentFraction;
    private int activeColor = Color.WHITE;
    private int iconColor = Color.WHITE;
    @Nullable
    private Drawable icon;
    private int track;
    private int alpha = 255;
    @Nullable
    private ValueAnimator animator;

    IndicatorSliderDrawable(float density, int track) {
        this.density = density;
        this.track = track;
        shadowPaint.setColor(0x66000000);
    }

    private float dp(float value) {
        return value * density;
    }

    private int dpInt(float value) {
        return Math.round(value * density);
    }

    int getTrack() {
        return track;
    }

    void update(float fraction, int activeColor, @Nullable Drawable icon, int iconColor, int track, boolean animate) {
        final float clamped = Math.max(0f, Math.min(1f, fraction));
        final boolean sizeChanged = this.track != track;
        this.track = track;
        this.activeColor = activeColor;
        this.iconColor = iconColor;
        this.icon = icon;
        if (this.icon != null) {
            this.icon.setTint(iconColor);
            this.icon.setAlpha(alpha);
        }

        if (sizeChanged) {
            setBounds(0, 0, getIntrinsicWidth(), getIntrinsicHeight());
        }

        if (!animate || Math.abs(currentFraction - clamped) < 0.002f) {
            cancelAnimation();
            currentFraction = clamped;
            targetFraction = clamped;
            invalidateSelf();
            return;
        }

        if (Math.abs(targetFraction - clamped) < 0.002f && animator != null && animator.isRunning()) {
            return;
        }

        targetFraction = clamped;
        if (animator != null) {
            animator.cancel();
        }
        animator = ValueAnimator.ofFloat(currentFraction, targetFraction);
        animator.setDuration(ANIM_DURATION_MS);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(anim -> {
            currentFraction = (float) anim.getAnimatedValue();
            invalidateSelf();
        });
        animator.start();
    }

    void cancelAnimation() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
    }

    @Override
    public int getIntrinsicWidth() {
        return dpInt(40);
    }

    @Override
    public int getIntrinsicHeight() {
        return track + dpInt(8 + 10 + 22);
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        final float left = getBounds().left;
        final float top = getBounds().top + dp(8);
        final float center = left + dp(20);
        final float bottom = top + track;
        final float handleY = top + track * (1f - currentFraction);
        final float gap = dp(6);
        final float halfTrackW = dp(3);
        final float halfHandleW = dp(10);
        final float halfHandleH = dp(2);

        // Inactive track segment (above handle)
        final float inactiveBottom = handleY - gap;
        if (inactiveBottom > top + 0.5f) {
            final float segH = inactiveBottom - top;
            final float r = Math.min(halfTrackW, segH * 0.5f);
            final int inactiveAlpha = Math.round(0x4D * (alpha / 255f));
            paint.setColor((activeColor & 0x00FFFFFF) | (inactiveAlpha << 24));
            rect.set(center - halfTrackW, top, center + halfTrackW, inactiveBottom);
            canvas.drawRoundRect(rect, r, r, paint);
        }

        // Active track segment (below handle)
        final float activeTop = handleY + gap;
        if (bottom > activeTop + 0.5f) {
            final float segH = bottom - activeTop;
            final float r = Math.min(halfTrackW, segH * 0.5f);
            final int fullAlpha = Math.round(255 * (alpha / 255f));
            paint.setColor((activeColor & 0x00FFFFFF) | (fullAlpha << 24));
            rect.set(center - halfTrackW, activeTop, center + halfTrackW, bottom);
            canvas.drawRoundRect(rect, r, r, paint);
        }

        // Handle shadow + pill handle
        final float shadowOffset = dp(1);
        final int shadowAlpha = Math.round(0x55 * (alpha / 255f));
        shadowPaint.setAlpha(shadowAlpha);
        rect.set(center - halfHandleW, handleY - halfHandleH + shadowOffset,
                center + halfHandleW, handleY + halfHandleH + shadowOffset);
        canvas.drawRoundRect(rect, halfHandleH, halfHandleH, shadowPaint);

        final int handleAlpha = Math.round(255 * (alpha / 255f));
        paint.setColor((activeColor & 0x00FFFFFF) | (handleAlpha << 24));
        rect.set(center - halfHandleW, handleY - halfHandleH,
                center + halfHandleW, handleY + halfHandleH);
        canvas.drawRoundRect(rect, halfHandleH, halfHandleH, paint);

        if (icon != null) {
            final int iconSize = dpInt(22);
            final int iconLeft = Math.round(center) - iconSize / 2;
            final int iconTop = Math.round(bottom) + dpInt(10);
            icon.setBounds(iconLeft, iconTop, iconLeft + iconSize, iconTop + iconSize);
            icon.setTint(iconColor);
            icon.setAlpha(alpha);
            icon.draw(canvas);
        }
    }

    @Override
    public void setAlpha(int alpha) {
        this.alpha = Math.max(0, Math.min(255, alpha));
        paint.setAlpha(this.alpha);
        if (icon != null) {
            icon.setAlpha(this.alpha);
        }
        invalidateSelf();
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {
        paint.setColorFilter(colorFilter);
        if (icon != null) {
            icon.setColorFilter(colorFilter);
        }
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
