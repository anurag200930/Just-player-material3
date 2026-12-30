package com.brouken.player;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/** Material 3 vertical slider with an icon underneath, used for volume and brightness. */
class IndicatorSliderDrawable extends Drawable {

    private final float density;
    private final float fraction;
    private final int activeColor;
    private final Drawable icon;
    private final int track;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    IndicatorSliderDrawable(float density, float fraction, int activeColor, Drawable icon, int track) {
        this.density = density;
        this.fraction = Math.max(0f, Math.min(1f, fraction));
        this.activeColor = activeColor;
        this.icon = icon;
        this.track = track;
    }

    private int dp(float value) {
        return Math.round(value * density);
    }

    @Override
    public int getIntrinsicWidth() {
        return dp(40);
    }

    @Override
    public int getIntrinsicHeight() {
        return track + dp(8 + 10 + 20);
    }

    @Override
    public void draw(Canvas canvas) {
        final float left = getBounds().left;
        final float top = getBounds().top + dp(8);
        final float center = left + dp(20);
        final float bottom = top + track;
        final float handle = top + track * (1f - fraction);

        // Inactive track
        if (handle - dp(6) > top) {
            paint.setColor((activeColor & 0x00FFFFFF) | 0x4D000000);
            rect.set(center - dp(3), top, center + dp(3), handle - dp(6));
            canvas.drawRoundRect(rect, dp(3), dp(3), paint);
        }
        // Active track
        paint.setColor(activeColor);
        if (bottom > handle + dp(6)) {
            rect.set(center - dp(3), handle + dp(6), center + dp(3), bottom);
            canvas.drawRoundRect(rect, dp(3), dp(3), paint);
        }
        // Handle
        rect.set(center - dp(10), handle - dp(2), center + dp(10), handle + dp(2));
        canvas.drawRoundRect(rect, dp(2), dp(2), paint);

        if (icon != null) {
            icon.setBounds(Math.round(center) - dp(10), Math.round(bottom) + dp(10),
                    Math.round(center) + dp(10), Math.round(bottom) + dp(30));
            icon.draw(canvas);
        }
    }

    @Override
    public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        paint.setColorFilter(colorFilter);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
