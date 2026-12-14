package com.dynapulse.island.ui.island;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.LinearInterpolator;

import androidx.annotation.Nullable;

/**
 * Material 3 Expressive wavy squiggly progress bar & interactive scrubber for music playback
 * and live downloads/transfers inside the expanded Dynamic Island capsule.
 */
public class WavyProgressView extends View {

    public interface OnSeekListener {
        void onSeekStart();
        void onSeekChanged(float fraction, boolean fromUser);
        void onSeekStop(float finalFraction);
    }

    private final Paint wavePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path wavePath = new Path();

    private float progress = 0.45f;
    private int activeColor = Color.parseColor("#FF7A38");
    private int trackColor = Color.parseColor("#3D3744");
    private float phaseRad = 0f;
    private boolean waving = true;
    private boolean interactive = false;
    private OnSeekListener seekListener;
    private ValueAnimator waveAnimator;

    public WavyProgressView(Context context) {
        this(context, null);
    }

    public WavyProgressView(Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public WavyProgressView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        float dp = getResources().getDisplayMetrics().density;
        wavePaint.setStyle(Paint.Style.STROKE);
        wavePaint.setStrokeCap(Paint.Cap.ROUND);
        wavePaint.setStrokeJoin(Paint.Join.ROUND);
        wavePaint.setStrokeWidth(2.6f * dp);
        wavePaint.setColor(activeColor);

        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeCap(Paint.Cap.ROUND);
        trackPaint.setStrokeWidth(2.4f * dp);
        trackPaint.setColor(trackColor);

        thumbPaint.setStyle(Paint.Style.FILL);
        thumbPaint.setColor(activeColor);
    }

    public void setInteractive(boolean interactive, @Nullable OnSeekListener listener) {
        this.interactive = interactive;
        this.seekListener = listener;
    }

    public void setActiveColor(int color) {
        this.activeColor = color;
        wavePaint.setColor(color);
        thumbPaint.setColor(color);
        invalidate();
    }

    public void setTrackColor(int color) {
        this.trackColor = color;
        trackPaint.setColor(color);
        invalidate();
    }

    public void setProgress(float fraction) {
        float clamped = Math.max(0f, Math.min(1f, fraction));
        if (Math.abs(clamped - this.progress) > 0.002f) {
            this.progress = clamped;
            invalidate();
        }
    }

    public void setWaving(boolean waving) {
        if (this.waving == waving && waveAnimator != null) return;
        this.waving = waving;
        syncAnimator();
        invalidate();
    }

    private void syncAnimator() {
        if (waving && isAttachedToWindow() && getVisibility() == VISIBLE) {
            if (waveAnimator == null) {
                waveAnimator = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2));
                waveAnimator.setDuration(1450L);
                waveAnimator.setRepeatCount(ValueAnimator.INFINITE);
                waveAnimator.setInterpolator(new LinearInterpolator());
                waveAnimator.addUpdateListener(a -> {
                    phaseRad = (float) a.getAnimatedValue();
                    invalidate();
                });
                waveAnimator.start();
            } else if (!waveAnimator.isRunning()) {
                waveAnimator.start();
            }
        } else {
            if (waveAnimator != null) {
                waveAnimator.cancel();
                waveAnimator = null;
            }
        }
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        syncAnimator();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        syncAnimator();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (waveAnimator != null) {
            waveAnimator.cancel();
            waveAnimator = null;
        }
        super.onDetachedFromWindow();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!interactive || !isEnabled()) {
            return super.onTouchEvent(event);
        }
        int w = getWidth() - getPaddingLeft() - getPaddingRight();
        if (w <= 0) return super.onTouchEvent(event);

        float x = event.getX() - getPaddingLeft();
        float frac = Math.max(0f, Math.min(1f, x / w));
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                getParent().requestDisallowInterceptTouchEvent(true);
                setProgress(frac);
                if (seekListener != null) {
                    seekListener.onSeekStart();
                    seekListener.onSeekChanged(frac, true);
                }
                return true;
            case MotionEvent.ACTION_MOVE:
                setProgress(frac);
                if (seekListener != null) {
                    seekListener.onSeekChanged(frac, true);
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                setProgress(frac);
                if (seekListener != null) {
                    seekListener.onSeekStop(frac);
                }
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth() - getPaddingLeft() - getPaddingRight();
        int h = getHeight() - getPaddingTop() - getPaddingBottom();
        if (w <= 0 || h <= 0) return;

        float dp = getResources().getDisplayMetrics().density;
        float startX = getPaddingLeft() + 4f * dp;
        float endX = getPaddingLeft() + w - 4f * dp;
        float span = Math.max(1f, endX - startX);
        float centerY = getPaddingTop() + h * 0.5f;
        float activeEndX = startX + span * progress;

        // Inactive flat track ahead of the playhead
        if (activeEndX < endX - 2f * dp) {
            canvas.drawLine(activeEndX + 2f * dp, centerY, endX, centerY, trackPaint);
        }

        // Active wavy sine path behind the playhead
        float amp = waving ? Math.min(h * 0.28f, 3.6f * dp) : 0f;
        float wavelength = 18f * dp;
        wavePath.reset();
        wavePath.moveTo(startX, centerY + (float) Math.sin(-phaseRad) * amp);
        float step = Math.max(2f, 2f * dp);
        for (float x = startX + step; x <= activeEndX; x += step) {
            float d = x - startX;
            float env = Math.min(1f, Math.min(d / (6f * dp), (activeEndX - x + 1f) / (4f * dp)));
            float y = centerY + (float) Math.sin((d / wavelength) * Math.PI * 2.0 - phaseRad) * amp * env;
            wavePath.lineTo(x, y);
        }
        wavePath.lineTo(activeEndX, centerY);
        canvas.drawPath(wavePath, wavePaint);

        // Glowing playhead thumb dot
        canvas.drawCircle(activeEndX, centerY, interactive ? 4.5f * dp : 3.2f * dp, thumbPaint);
    }
}
