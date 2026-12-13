package com.dynapulse.island.ui.island;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.Nullable;

/**
 * Anti-aliased circular progress ring for compact badges, secondary pill circles,
 * and live-activity completion meters (matching Shima / M3 Expressive ring styles).
 */
public class CircularRingView extends View {

    public static final int STYLE_SOLID = 0;
    public static final int STYLE_GLOW = 1;
    public static final int STYLE_THIN = 2;
    public static final int STYLE_DASHED = 3;

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint progressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arcBounds = new RectF();

    private float progressFraction = 0.65f;
    private float animatedFraction = 0.65f;
    private int ringColor = Color.parseColor("#B59CFF");
    private int trackColor = Color.parseColor("#2A2235");
    private int ringStyle = STYLE_SOLID;
    private boolean indeterminate = false;
    private float indeterminateAngle = -90f;

    private ValueAnimator progressAnimator;
    private ValueAnimator indeterminateAnimator;

    public CircularRingView(Context context) {
        this(context, null);
    }

    public CircularRingView(Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public CircularRingView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeCap(Paint.Cap.ROUND);
        trackPaint.setColor(trackColor);

        progressPaint.setStyle(Paint.Style.STROKE);
        progressPaint.setStrokeCap(Paint.Cap.ROUND);
        progressPaint.setColor(ringColor);

        glowPaint.setStyle(Paint.Style.STROKE);
        glowPaint.setStrokeCap(Paint.Cap.ROUND);
        glowPaint.setColor(ringColor);
        glowPaint.setAlpha(72);

        applyStrokeMetrics();
    }

    private void applyStrokeMetrics() {
        float dp = getResources().getDisplayMetrics().density;
        float strokePx = (ringStyle == STYLE_THIN) ? (1.75f * dp) : (2.6f * dp);
        trackPaint.setStrokeWidth(strokePx);
        progressPaint.setStrokeWidth(strokePx);
        glowPaint.setStrokeWidth(strokePx * 2.1f);
        if (ringStyle == STYLE_DASHED) {
            progressPaint.setPathEffect(new DashPathEffect(new float[]{4f * dp, 3f * dp}, 0f));
        } else {
            progressPaint.setPathEffect(null);
        }
    }

    public void setRingStyle(int style) {
        this.ringStyle = Math.max(0, Math.min(3, style));
        applyStrokeMetrics();
        invalidate();
    }

    public void setRingColor(int color) {
        this.ringColor = color;
        progressPaint.setColor(color);
        glowPaint.setColor(color);
        glowPaint.setAlpha(ringStyle == STYLE_GLOW ? 96 : 48);
        invalidate();
    }

    public void setTrackColor(int color) {
        this.trackColor = color;
        trackPaint.setColor(color);
        invalidate();
    }

    public void setProgress(float fraction, boolean animate) {
        float clamped = Math.max(0.02f, Math.min(1f, fraction));
        if (Math.abs(clamped - progressFraction) < 0.005f && !animate) {
            return;
        }
        this.progressFraction = clamped;
        if (!animate) {
            if (progressAnimator != null) progressAnimator.cancel();
            animatedFraction = clamped;
            invalidate();
            return;
        }
        if (progressAnimator != null) progressAnimator.cancel();
        progressAnimator = ValueAnimator.ofFloat(animatedFraction, clamped);
        progressAnimator.setDuration(240L);
        progressAnimator.setInterpolator(new DecelerateInterpolator());
        progressAnimator.addUpdateListener(a -> {
            animatedFraction = (float) a.getAnimatedValue();
            invalidate();
        });
        progressAnimator.start();
    }

    public void setIndeterminate(boolean indeterminate) {
        if (this.indeterminate == indeterminate) return;
        this.indeterminate = indeterminate;
        if (indeterminate) {
            if (indeterminateAnimator != null) indeterminateAnimator.cancel();
            indeterminateAnimator = ValueAnimator.ofFloat(0f, 360f);
            indeterminateAnimator.setDuration(1100L);
            indeterminateAnimator.setRepeatCount(ValueAnimator.INFINITE);
            indeterminateAnimator.addUpdateListener(a -> {
                indeterminateAngle = -90f + (float) a.getAnimatedValue();
                invalidate();
            });
            indeterminateAnimator.start();
        } else {
            if (indeterminateAnimator != null) {
                indeterminateAnimator.cancel();
                indeterminateAnimator = null;
            }
            invalidate();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (progressAnimator != null) progressAnimator.cancel();
        if (indeterminateAnimator != null) indeterminateAnimator.cancel();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float inset = Math.max(progressPaint.getStrokeWidth(),
                ringStyle == STYLE_GLOW ? glowPaint.getStrokeWidth() * 0.55f : progressPaint.getStrokeWidth() * 0.65f);
        arcBounds.set(inset, inset, w - inset, h - inset);

        canvas.drawOval(arcBounds, trackPaint);

        if (indeterminate) {
            if (ringStyle == STYLE_GLOW) {
                canvas.drawArc(arcBounds, indeterminateAngle, 110f, false, glowPaint);
            }
            canvas.drawArc(arcBounds, indeterminateAngle, 110f, false, progressPaint);
        } else {
            float sweep = Math.max(8f, 360f * animatedFraction);
            if (ringStyle == STYLE_GLOW) {
                canvas.drawArc(arcBounds, -90f, sweep, false, glowPaint);
            }
            canvas.drawArc(arcBounds, -90f, sweep, false, progressPaint);
        }
    }
}
