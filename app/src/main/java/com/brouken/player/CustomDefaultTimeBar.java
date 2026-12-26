package com.brouken.player;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.media3.common.C;
import androidx.media3.ui.DefaultTimeBar;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

class CustomDefaultTimeBar extends DefaultTimeBar {

    private static final float STROKE_WIDTH_DP = 4f;
    private static final float WAVE_AMPLITUDE_DP = 3f;
    private static final float WAVE_WAVELENGTH_DP = 44f;
    private static final float WAVE_SPEED_DP_PER_SEC = 30f;
    private static final float THUMB_WIDTH_DP = 4f;
    private static final float THUMB_HEIGHT_DP = 16f;
    private static final float THUMB_DRAGGED_HEIGHT_DP = 22f;
    private static final float WAVE_SAMPLE_STEP_DP = 2f;
    private static final long AMPLITUDE_ANIM_DURATION_MS = 250L;

    Rect scrubberBar;
    private Rect progressBar;
    private Rect bufferedBar;
    private Paint playedPaint;
    private Paint bufferedPaint;
    private Paint unplayedPaint;
    private Paint scrubberPaint;
    private Paint adMarkerPaint;
    private Paint playedAdMarkerPaint;
    private Field scrubberScaleField;
    private Field exoScrubbingField;
    private Field durationField;
    private Field adGroupTimesMsField;
    private Field playedAdGroupsField;
    private boolean reflectionReady;

    private boolean scrubbing;
    private int scrubbingStartX;

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint markerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path wavePath = new Path();
    private final RectF thumbRect = new RectF();

    private final float strokeWidthPx;
    private final float waveAmplitudePx;
    private final float waveWavelengthPx;
    private final float waveSpeedPxPerSec;
    private final float thumbWidthPx;
    private final float thumbHeightPx;
    private final float thumbDraggedHeightPx;
    private final float waveSampleStepPx;
    private final float adMarkerWidthPx;

    private boolean isPlaying;
    private boolean visibleAggregated = true;
    private boolean attached;
    private boolean lastShouldWave;
    private float amplitudeFactor;
    private float phaseRad;
    private long lastFrameTimeMs;
    private ValueAnimator amplitudeAnimator;

    public CustomDefaultTimeBar(Context context) {
        this(context, null);
    }

    public CustomDefaultTimeBar(Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public CustomDefaultTimeBar(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, attrs);
    }

    public CustomDefaultTimeBar(Context context, @Nullable AttributeSet attrs, int defStyleAttr, @Nullable AttributeSet timebarAttrs) {
        this(context, attrs, defStyleAttr, timebarAttrs, 0);
    }

    public CustomDefaultTimeBar(Context context, @Nullable AttributeSet attrs, int defStyleAttr, @Nullable AttributeSet timebarAttrs, int defStyleRes) {
        super(context, attrs, defStyleAttr, timebarAttrs, defStyleRes);
        final float density = context.getResources().getDisplayMetrics().density;
        strokeWidthPx = STROKE_WIDTH_DP * density;
        waveAmplitudePx = WAVE_AMPLITUDE_DP * density;
        waveWavelengthPx = WAVE_WAVELENGTH_DP * density;
        waveSpeedPxPerSec = WAVE_SPEED_DP_PER_SEC * density;
        thumbWidthPx = THUMB_WIDTH_DP * density;
        thumbHeightPx = THUMB_HEIGHT_DP * density;
        thumbDraggedHeightPx = THUMB_DRAGGED_HEIGHT_DP * density;
        waveSampleStepPx = Math.max(1f, WAVE_SAMPLE_STEP_DP * density);
        adMarkerWidthPx = context.getResources().getDimensionPixelSize(R.dimen.marker_width);

        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeWidth(strokeWidthPx);
        trackPaint.setStrokeCap(Paint.Cap.ROUND);
        trackPaint.setStrokeJoin(Paint.Join.ROUND);

        thumbPaint.setStyle(Paint.Style.FILL);
        markerPaint.setStyle(Paint.Style.STROKE);
        markerPaint.setStrokeWidth(adMarkerWidthPx);
        markerPaint.setStrokeCap(Paint.Cap.ROUND);

        initReflection();
    }

    private void initReflection() {
        try {
            progressBar = getReflectiveField("progressBar", Rect.class);
            bufferedBar = getReflectiveField("bufferedBar", Rect.class);
            scrubberBar = getReflectiveField("scrubberBar", Rect.class);
            playedPaint = getReflectiveField("playedPaint", Paint.class);
            bufferedPaint = getReflectiveField("bufferedPaint", Paint.class);
            unplayedPaint = getReflectiveField("unplayedPaint", Paint.class);
            scrubberPaint = getReflectiveField("scrubberPaint", Paint.class);
            adMarkerPaint = getReflectiveField("adMarkerPaint", Paint.class);
            playedAdMarkerPaint = getReflectiveField("playedAdMarkerPaint", Paint.class);

            scrubberScaleField = DefaultTimeBar.class.getDeclaredField("scrubberScale");
            scrubberScaleField.setAccessible(true);
            exoScrubbingField = DefaultTimeBar.class.getDeclaredField("scrubbing");
            exoScrubbingField.setAccessible(true);
            durationField = DefaultTimeBar.class.getDeclaredField("duration");
            durationField.setAccessible(true);
            adGroupTimesMsField = DefaultTimeBar.class.getDeclaredField("adGroupTimesMs");
            adGroupTimesMsField.setAccessible(true);
            playedAdGroupsField = DefaultTimeBar.class.getDeclaredField("playedAdGroups");
            playedAdGroupsField.setAccessible(true);
            reflectionReady = true;
        } catch (NoSuchFieldException | IllegalAccessException e) {
            e.printStackTrace();
            reflectionReady = false;
        }
    }

    private <T> T getReflectiveField(String name, Class<T> type) throws NoSuchFieldException, IllegalAccessException {
        Field field = DefaultTimeBar.class.getDeclaredField(name);
        field.setAccessible(true);
        return type.cast(field.get(this));
    }

    public void setPlaying(boolean playing) {
        if (this.isPlaying == playing) {
            return;
        }
        this.isPlaying = playing;
        updateAnimationState();
    }

    private boolean isExoScrubbing() {
        if (!reflectionReady) {
            return scrubbing;
        }
        try {
            return exoScrubbingField.getBoolean(this);
        } catch (IllegalAccessException e) {
            return scrubbing;
        }
    }

    private void updateAnimationState() {
        final boolean shouldWave = isPlaying && !isExoScrubbing() && attached && visibleAggregated && isEnabled();
        final float target = shouldWave ? 1f : 0f;

        if (!attached || !visibleAggregated) {
            if (amplitudeAnimator != null) {
                amplitudeAnimator.cancel();
                amplitudeAnimator = null;
            }
            lastShouldWave = false;
            amplitudeFactor = 0f;
            lastFrameTimeMs = 0L;
            return;
        }

        if (shouldWave == lastShouldWave && (amplitudeAnimator != null || Math.abs(amplitudeFactor - target) < 0.001f)) {
            return;
        }
        lastShouldWave = shouldWave;

        if (amplitudeAnimator != null) {
            amplitudeAnimator.cancel();
            amplitudeAnimator = null;
        }

        if (Math.abs(amplitudeFactor - target) < 0.001f) {
            amplitudeFactor = target;
            if (shouldWave) {
                lastFrameTimeMs = SystemClock.uptimeMillis();
                postInvalidateOnAnimation();
            } else {
                lastFrameTimeMs = 0L;
                invalidate();
            }
            return;
        }

        amplitudeAnimator = ValueAnimator.ofFloat(amplitudeFactor, target);
        amplitudeAnimator.setDuration(AMPLITUDE_ANIM_DURATION_MS);
        amplitudeAnimator.setInterpolator(new DecelerateInterpolator());
        amplitudeAnimator.addUpdateListener(anim -> {
            amplitudeFactor = (float) anim.getAnimatedValue();
            invalidate();
        });
        lastFrameTimeMs = SystemClock.uptimeMillis();
        amplitudeAnimator.start();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        attached = true;
        updateAnimationState();
    }

    @Override
    protected void onDetachedFromWindow() {
        attached = false;
        if (amplitudeAnimator != null) {
            amplitudeAnimator.cancel();
            amplitudeAnimator = null;
        }
        lastFrameTimeMs = 0L;
        super.onDetachedFromWindow();
    }

    @Override
    public void onVisibilityAggregated(boolean isVisible) {
        super.onVisibilityAggregated(isVisible);
        if (visibleAggregated != isVisible) {
            visibleAggregated = isVisible;
            updateAnimationState();
        }
    }

    @Override
    public void onDraw(@NonNull Canvas canvas) {
        if (!reflectionReady || progressBar == null || progressBar.width() <= 0) {
            super.onDraw(canvas);
            return;
        }

        final long now = SystemClock.uptimeMillis();
        final boolean animatingPhase = isPlaying && !isExoScrubbing() && attached && visibleAggregated && amplitudeFactor > 0.001f;
        if (animatingPhase) {
            if (lastFrameTimeMs > 0L) {
                final float dtSec = Math.min(0.05f, (now - lastFrameTimeMs) / 1000f);
                final float twoPi = (float) (2.0 * Math.PI);
                phaseRad = (phaseRad + (dtSec * waveSpeedPxPerSec / waveWavelengthPx) * twoPi) % twoPi;
            }
            lastFrameTimeMs = now;
        } else {
            lastFrameTimeMs = 0L;
        }

        final float barLeft = progressBar.left;
        final float barRight = progressBar.right;
        final float centerY = progressBar.exactCenterY();
        final float playheadX = Math.max(barLeft, Math.min(barRight, scrubberBar != null ? scrubberBar.right : barLeft));
        final float bufferedRight = Math.max(barLeft, Math.min(barRight, bufferedBar != null ? bufferedBar.right : barLeft));

        // Unplayed background track
        trackPaint.setColor(unplayedPaint.getColor());
        canvas.drawLine(barLeft, centerY, barRight, centerY, trackPaint);

        // Buffered track segment with rounded cap
        if (bufferedRight > barLeft) {
            trackPaint.setColor(bufferedPaint.getColor());
            canvas.drawLine(barLeft, centerY, bufferedRight, centerY, trackPaint);
        }

        // Played squiggly wave (flattens smoothly when paused or scrubbing)
        if (playheadX > barLeft) {
            trackPaint.setColor(playedPaint.getColor());
            final float playedWidth = playheadX - barLeft;
            final float edgeScale = Math.min(1f, playedWidth / (waveWavelengthPx * 0.35f));
            final float effectiveAmp = waveAmplitudePx * amplitudeFactor * edgeScale;
            if (effectiveAmp < 0.35f) {
                canvas.drawLine(barLeft, centerY, playheadX, centerY, trackPaint);
            } else {
                wavePath.rewind();
                final float k = (float) (2.0 * Math.PI / waveWavelengthPx);
                float x = barLeft;
                float y = centerY + (float) Math.sin((x - barLeft) * k - phaseRad) * effectiveAmp;
                wavePath.moveTo(x, y);
                while (x + waveSampleStepPx < playheadX) {
                    x += waveSampleStepPx;
                    y = centerY + (float) Math.sin((x - barLeft) * k - phaseRad) * effectiveAmp;
                    wavePath.lineTo(x, y);
                }
                y = centerY + (float) Math.sin((playheadX - barLeft) * k - phaseRad) * effectiveAmp;
                wavePath.lineTo(playheadX, y);
                canvas.drawPath(wavePath, trackPaint);
            }
        }

        // Preserve chapter / ad markers
        drawMarkers(canvas, barLeft, barRight, centerY);

        // Vertical rounded pill thumb
        float scrubberScale = 1f;
        try {
            scrubberScale = scrubberScaleField.getFloat(this);
        } catch (IllegalAccessException ignored) {
        }
        if (scrubberScale > 0f && isEnabled()) {
            final float dragProgress = Math.max(0f, Math.min(1f, (scrubberScale - 1f) / 0.43f));
            final float thumbH = scrubberScale < 1f
                    ? thumbHeightPx * scrubberScale
                    : thumbHeightPx + (thumbDraggedHeightPx - thumbHeightPx) * dragProgress;
            final float halfW = thumbWidthPx * 0.5f;
            final float halfH = thumbH * 0.5f;
            thumbRect.set(playheadX - halfW, centerY - halfH, playheadX + halfW, centerY + halfH);
            thumbPaint.setColor(scrubberPaint.getColor());
            canvas.drawRoundRect(thumbRect, halfW, halfW, thumbPaint);
        }

        if (animatingPhase) {
            postInvalidateOnAnimation();
        }
    }

    private void drawMarkers(Canvas canvas, float barLeft, float barRight, float centerY) {
        if (!reflectionReady) {
            return;
        }
        try {
            final long duration = durationField.getLong(this);
            final long[] adGroupTimesMs = (long[]) adGroupTimesMsField.get(this);
            final boolean[] playedAdGroups = (boolean[]) playedAdGroupsField.get(this);
            if (duration <= 0 || duration == C.TIME_UNSET || adGroupTimesMs == null) {
                return;
            }
            final float barWidth = barRight - barLeft;
            final float markerHalfH = strokeWidthPx * 0.5f;
            for (int i = 0; i < adGroupTimesMs.length; i++) {
                final long timeMs = Math.max(0L, Math.min(duration, adGroupTimesMs[i]));
                final float x = barLeft + (barWidth * timeMs) / duration;
                final boolean played = playedAdGroups != null && i < playedAdGroups.length && playedAdGroups[i];
                final int color = played ? playedAdMarkerPaint.getColor() : adMarkerPaint.getColor();
                if ((color >>> 24) == 0) {
                    continue;
                }
                markerPaint.setColor(color);
                canvas.drawLine(x, centerY - markerHalfH, x, centerY + markerHalfH, markerPaint);
            }
        } catch (IllegalAccessException ignored) {
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_DOWN && scrubberBar != null) {
            scrubbing = false;
            scrubbingStartX = (int) event.getX();
            final int distanceFromScrubber = Math.abs(scrubberBar.right - scrubbingStartX);
            if (distanceFromScrubber > Utils.dpToPx(24)) {
                return true;
            } else {
                scrubbing = true;
            }
        }
        if (!scrubbing && event.getAction() == MotionEvent.ACTION_MOVE && scrubberBar != null) {
            final int distanceFromStart = Math.abs(((int) event.getX()) - scrubbingStartX);
            if (distanceFromStart > Utils.dpToPx(6)) {
                scrubbing = true;
                try {
                    final Method method = DefaultTimeBar.class.getDeclaredMethod("startScrubbing", long.class);
                    method.setAccessible(true);
                    method.invoke(this, 0L);
                } catch (NoSuchMethodException | SecurityException | IllegalAccessException | IllegalArgumentException | InvocationTargetException e) {
                    e.printStackTrace();
                }
            } else {
                return true;
            }
        }
        final boolean handled = super.onTouchEvent(event);
        final int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE
                || action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                scrubbing = false;
            }
            updateAnimationState();
        }
        return handled;
    }
}
