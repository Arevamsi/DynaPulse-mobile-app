package com.dynapulse.island.animation;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

import androidx.interpolator.view.animation.FastOutSlowInInterpolator;

/**
 * Coordinates iPhone-style spring expansion, smooth contraction, corner morphing,
 * 6-bar audio waveform animation, charging pulse, and alert flash transitions.
 */
public class IslandAnimatorController {

    private ValueAnimator sizeAnimator;
    private AnimatorSet fadeAnimator;
    private ValueAnimator eqAnimator;
    private ObjectAnimator pulseAnimator;
    private ValueAnimator alertFlashAnimator;

    private float speedMultiplier = 1.0f;

    public void setSpeedMultiplier(float speedMultiplier) {
        this.speedMultiplier = Math.max(0.4f, Math.min(1.6f, speedMultiplier));
    }

    public void animateDimensions(
            WindowManager windowManager,
            View rootView,
            WindowManager.LayoutParams params,
            GradientDrawable pillBackground,
            int targetWidth,
            int targetHeight,
            float startRadius,
            float targetRadius,
            boolean springFeel,
            Runnable onEnd
    ) {
        animateDimensions(
                windowManager, rootView, params, pillBackground,
                targetWidth, targetHeight, params.x, params.y,
                startRadius, targetRadius, springFeel, onEnd
        );
    }

    public void animateDimensions(
            WindowManager windowManager,
            View rootView,
            WindowManager.LayoutParams params,
            GradientDrawable pillBackground,
            int targetWidth,
            int targetHeight,
            int targetY,
            float startRadius,
            float targetRadius,
            boolean springFeel,
            Runnable onEnd
    ) {
        animateDimensions(
                windowManager, rootView, params, pillBackground,
                targetWidth, targetHeight, params.x, targetY,
                startRadius, targetRadius, springFeel, onEnd
        );
    }

    public void animateDimensions(
            WindowManager windowManager,
            View rootView,
            WindowManager.LayoutParams params,
            GradientDrawable pillBackground,
            int targetWidth,
            int targetHeight,
            int targetX,
            int targetY,
            float startRadius,
            float targetRadius,
            boolean springFeel,
            Runnable onEnd
    ) {
        if (sizeAnimator != null) {
            sizeAnimator.cancel();
        }

        final int startWidth = params.width > 0 ? params.width : rootView.getWidth();
        final int startHeight = params.height > 0 ? params.height : rootView.getHeight();
        final int startX = params.x;
        final int startY = params.y;
        final float safeStartRadius = startRadius > 0 ? startRadius : targetRadius;

        if (startWidth == targetWidth
                && startHeight == targetHeight
                && startX == targetX
                && startY == targetY
                && Math.abs(safeStartRadius - targetRadius) < 0.5f) {
            if (onEnd != null) onEnd.run();
            return;
        }

        sizeAnimator = ValueAnimator.ofFloat(0f, 1f);
        long baseDuration = springFeel ? 350L : 250L;
        sizeAnimator.setDuration(Math.round(baseDuration * speedMultiplier));
        sizeAnimator.setInterpolator(springFeel
                ? new OvershootInterpolator(0.95f)
                : new FastOutSlowInInterpolator());

        sizeAnimator.addUpdateListener(anim -> {
            if (!rootView.isAttachedToWindow()) {
                return;
            }
            float f = (float) anim.getAnimatedValue();
            int w = Math.max(1, Math.round(startWidth + (targetWidth - startWidth) * f));
            int h = Math.max(1, Math.round(startHeight + (targetHeight - startHeight) * f));
            int x = Math.round(startX + (targetX - startX) * f);
            int y = Math.round(startY + (targetY - startY) * f);
            float r = Math.max(4f, safeStartRadius + (targetRadius - safeStartRadius) * f);

            params.width = w;
            params.height = h;
            params.x = x;
            params.y = y;
            pillBackground.setCornerRadius(r);
            try {
                windowManager.updateViewLayout(rootView, params);
            } catch (IllegalArgumentException ignored) {
            }
        });

        sizeAnimator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (onEnd != null) {
                    onEnd.run();
                }
            }
        });

        sizeAnimator.start();
    }

    public void crossFadeContent(View outgoing, View incoming, boolean expanding) {
        if (fadeAnimator != null) {
            fadeAnimator.cancel();
        }

        incoming.setVisibility(View.VISIBLE);
        incoming.setAlpha(0f);
        outgoing.setVisibility(View.VISIBLE);

        ObjectAnimator fadeOut = ObjectAnimator.ofFloat(outgoing, View.ALPHA, outgoing.getAlpha(), 0f);
        ObjectAnimator fadeIn = ObjectAnimator.ofFloat(incoming, View.ALPHA, 0f, 1f);
        fadeOut.setDuration(Math.round(100L * speedMultiplier));
        fadeIn.setDuration(Math.round((expanding ? 200L : 160L) * speedMultiplier));
        fadeIn.setStartDelay(Math.round(40L * speedMultiplier));

        fadeAnimator = new AnimatorSet();
        fadeAnimator.playTogether(fadeOut, fadeIn);
        fadeAnimator.addListener(new AnimatorListenerAdapter() {
            private boolean cancelled = false;

            @Override
            public void onAnimationCancel(Animator animation) {
                cancelled = true;
            }

            @Override
            public void onAnimationEnd(Animator animation) {
                if (!cancelled) {
                    outgoing.setVisibility(View.GONE);
                    outgoing.setAlpha(1f);
                    incoming.setAlpha(1f);
                }
            }
        });
        fadeAnimator.start();
    }

    public void playSubtleSwitchTransition(View container) {
        if (container == null) return;
        container.setAlpha(0.6f);
        container.animate()
                .alpha(1f)
                .setDuration(Math.round(180L * speedMultiplier))
                .start();
    }

    public void startWaveformAnimation(View[] bars) {
        if (bars == null || bars.length == 0) return;
        if (eqAnimator != null && eqAnimator.isRunning()) {
            return;
        }
        eqAnimator = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2));
        eqAnimator.setDuration(880L);
        eqAnimator.setRepeatCount(ValueAnimator.INFINITE);
        eqAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
        eqAnimator.addUpdateListener(anim -> {
            float phase = (float) anim.getAnimatedValue();
            for (int i = 0; i < bars.length; i++) {
                View b = bars[i];
                if (b == null) continue;
                float s = 0.28f + 0.72f * (float) Math.abs(Math.sin(phase + i * 0.75f));
                b.setScaleY(s);
            }
        });
        eqAnimator.start();
    }

    public void stopWaveformAnimation(View[] bars) {
        if (eqAnimator != null) {
            eqAnimator.cancel();
            eqAnimator = null;
        }
        if (bars == null) return;
        for (int i = 0; i < bars.length; i++) {
            if (bars[i] != null) {
                bars[i].setScaleY(i % 2 == 0 ? 0.38f : 0.62f);
            }
        }
    }

    public void startPulseAnimation(View target) {
        if (target == null) return;
        if (pulseAnimator != null && pulseAnimator.isRunning()) {
            return;
        }
        pulseAnimator = ObjectAnimator.ofFloat(target, View.ALPHA, 1f, 0.45f, 1f);
        pulseAnimator.setDuration(1300L);
        pulseAnimator.setRepeatCount(ValueAnimator.INFINITE);
        pulseAnimator.start();
    }

    public void stopPulseAnimation(View target) {
        if (pulseAnimator != null) {
            pulseAnimator.cancel();
            pulseAnimator = null;
        }
        if (target != null) {
            target.setAlpha(1f);
        }
    }

    public void playAlertBorderFlash(GradientDrawable pillBackground, int strokePx, int alertColor) {
        if (alertFlashAnimator != null) {
            alertFlashAnimator.cancel();
        }
        alertFlashAnimator = ValueAnimator.ofInt(0, 5);
        alertFlashAnimator.setDuration(1500L);
        alertFlashAnimator.addUpdateListener(anim -> {
            int step = (int) anim.getAnimatedValue();
            boolean lit = (step % 2 == 0);
            pillBackground.setStroke(lit ? strokePx : 0, lit ? alertColor : Color.TRANSPARENT);
        });
        alertFlashAnimator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                pillBackground.setStroke(0, Color.TRANSPARENT);
            }
        });
        alertFlashAnimator.start();
    }

    public void cancelAll() {
        if (sizeAnimator != null) {
            sizeAnimator.cancel();
            sizeAnimator = null;
        }
        if (fadeAnimator != null) {
            fadeAnimator.cancel();
            fadeAnimator = null;
        }
        if (eqAnimator != null) {
            eqAnimator.cancel();
            eqAnimator = null;
        }
        if (pulseAnimator != null) {
            pulseAnimator.cancel();
            pulseAnimator = null;
        }
        if (alertFlashAnimator != null) {
            alertFlashAnimator.cancel();
            alertFlashAnimator = null;
        }
    }
}
