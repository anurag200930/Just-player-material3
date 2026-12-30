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
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    IndicatorSliderDrawable(float density, float fraction, int activeColor, Drawable icon) {
        this.density = density;
        this.fraction = Math.max(0f, Math.min(1f, fraction));
        this.activeColor = activeColor;
        this.icon = icon;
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
        return dp(8 + 200 + 12 + 24);
    }

    @Override
    public void draw(Canvas canvas) {
        final float left = getBounds().left;
        final float top = getBounds().top + dp(8);
        final float center = left + dp(20);
        final float bottom = top + dp(200);
        final float handle = top + dp(200) * (1f - fraction);

        // Inactive track
        if (handle - dp(8) > top) {
            paint.setColor((activeColor & 0x00FFFFFF) | 0x4D000000);
            rect.set(center - dp(8), top, center + dp(8), handle - dp(8));
            canvas.drawRoundRect(rect, dp(8), dp(8), paint);
        }
        // Active track
        paint.setColor(activeColor);
        if (bottom > handle + dp(8)) {
            rect.set(center - dp(8), handle + dp(8), center + dp(8), bottom);
            canvas.drawRoundRect(rect, dp(8), dp(8), paint);
        }
        // Handle
        rect.set(left, handle - dp(2), left + dp(40), handle + dp(2));
        canvas.drawRoundRect(rect, dp(2), dp(2), paint);

        if (icon != null) {
            icon.setBounds(Math.round(center) - dp(12), Math.round(bottom) + dp(12),
                    Math.round(center) + dp(12), Math.round(bottom) + dp(36));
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
