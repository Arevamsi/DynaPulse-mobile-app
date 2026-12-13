package com.dynapulse.island.animation;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.WindowManager;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;

import androidx.interpolator.view.animation.FastOutSlowInInterpolator;

/**
 * Coordinates liquid-smooth Dynamic Island animations on high-refresh displays:
 * - Zero mid-animation WindowManager IPC during morphing (resizes WM window once before grow / once after shrink)
 * - Analytical damped harmonic spring curve (supports spring, emphasized, and fluid motion styles)
 * - Micro-scaled spring content crossfades
 * - Secondary pill teardrop / pop / slide entrance animations
 * - Smooth audio waveform & alert flash animations
 */
public class IslandAnimatorController {

    public static final String STYLE_SPRING = "spring";
    public static final String STYLE_EMPHASIZED = "emphasized";
    public static final String STYLE_FLUID = "fluid";

    private ValueAnimator sizeAnimator;
    private AnimatorSet fadeAnimator;
    private AnimatorSet secondaryAnimator;
    private ValueAnimator eqAnimator;
    private ObjectAnimator pulseAnimator;
    private ValueAnimator alertFlashAnimator;

    private float speedMultiplier = 1.0f;
    private String motionStyle = STYLE_SPRING;
    private float activeCornerRadiusPx = 0f;

    public void setSpeedMultiplier(float speedMultiplier) {
        this.speedMultiplier = Math.max(0.4f, Math.min(1.6f, speedMultiplier));
    }

    public void setMotionStyle(String motionStyle) {
        this.motionStyle = motionStyle != null ? motionStyle : STYLE_SPRING;
    }

    /**
     * Installs an outline provider synced to the pill background corner radius so clipped child views
     * never bleed past the morphing rounded corners.
     */
    public void installOutlineClip(View pillView, float initialRadiusPx) {
        if (pillView == null) return;
        this.activeCornerRadiusPx = initialRadiusPx;
        pillView.setClipToOutline(true);
        pillView.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                int w = view.getWidth();
                int h = view.getHeight();
                if (w > 0 && h > 0) {
                    float maxR = Math.min(w, h) * 0.5f;
                    outline.setRoundRect(0, 0, w, h, Math.min(activeCornerRadiusPx, maxR));
                }
            }
        });
    }

    /**
     * Liquid 120Hz+ pill morphing: keeps WindowManager relayouts out of the per-frame loop by
     * sizing the transparent host window once before growth (or once after collapse) while smoothly
     * animating the visible black pill's dimensions, corner radius, and camera-aligned translation on UI thread.
     */
    public void animatePillMorph(
            WindowManager windowManager,
            View windowRootView,
            View pillView,
            WindowManager.LayoutParams params,
            GradientDrawable pillBackground,
            int finalWindowWidth,
            int finalWindowHeight,
            int finalWindowX,
            int finalWindowY,
            int targetPillWidth,
            int targetPillHeight,
            float startRadius,
            float targetRadius,
            boolean expanding,
            boolean animateTransition,
            Runnable onEnd
    ) {
        if (sizeAnimator != null) {
            sizeAnimator.cancel();
            sizeAnimator = null;
        }

        if (pillView == null || windowRootView == null) {
            if (onEnd != null) onEnd.run();
            return;
        }

        ViewGroup.LayoutParams pillLp = pillView.getLayoutParams();
        int curWinW = params.width > 0 ? params.width : windowRootView.getWidth();
        int curWinH = params.height > 0 ? params.height : windowRootView.getHeight();
        int curWinX = params.x;
        int curWinY = params.y;

        int startPillW = pillView.getWidth() > 0 ? pillView.getWidth()
                : (pillLp != null && pillLp.width > 0 ? pillLp.width : targetPillWidth);
        int startPillH = pillView.getHeight() > 0 ? pillView.getHeight()
                : (pillLp != null && pillLp.height > 0 ? pillLp.height : targetPillHeight);
        float startTransX = pillView.getTranslationX();
        float startTransY = pillView.getTranslationY();
        float safeStartRadius = startRadius > 0 ? startRadius : targetRadius;

        if (!animateTransition
                || (startPillW == targetPillWidth
                && startPillH == targetPillHeight
                && curWinW == finalWindowWidth
                && curWinH == finalWindowHeight
                && curWinX == finalWindowX
                && curWinY == finalWindowY
                && Math.abs(startTransX) < 1f
                && Math.abs(startTransY) < 1f
                && Math.abs(safeStartRadius - targetRadius) < 0.5f)) {
            applyRestingGeometry(windowManager, windowRootView, pillView, params, pillBackground,
                    finalWindowWidth, finalWindowHeight, finalWindowX, finalWindowY,
                    targetPillWidth, targetPillHeight, targetRadius);
            if (onEnd != null) onEnd.run();
            return;
        }

        // Allocate single headroom window bounds cleanly BEFORE animation so 0 WMS IPCs occur per frame
        final int densityPadding = expanding && STYLE_SPRING.equals(motionStyle)
                ? Math.round(14 * windowRootView.getResources().getDisplayMetrics().density)
                : 0;
        final int animWinW = Math.max(curWinW, finalWindowWidth) + densityPadding;
        final int animWinH = Math.max(curWinH, finalWindowHeight) + densityPadding;
        final int animWinX = expanding ? finalWindowX : curWinX;
        final int animWinY = expanding ? finalWindowY : curWinY;

        if (curWinW != animWinW || curWinH != animWinH || curWinX != animWinX || curWinY != animWinY) {
            params.width = animWinW;
            params.height = animWinH;
            params.x = animWinX;
            params.y = animWinY;
            try {
                if (windowRootView.isAttachedToWindow()) {
                    windowManager.updateViewLayout(windowRootView, params);
                }
            } catch (IllegalArgumentException ignored) {
            }
        }

        final float originTransX = expanding ? ((curWinX - animWinX) + startTransX) : startTransX;
        final float originTransY = expanding ? ((curWinY - animWinY) + startTransY) : startTransY;
        final float destTransX = expanding ? 0f : (finalWindowX - animWinX);
        final float destTransY = expanding ? 0f : (finalWindowY - animWinY);

        sizeAnimator = ValueAnimator.ofFloat(0f, 1f);
        long baseDuration = computeDurationMs(expanding);
        sizeAnimator.setDuration(Math.round(baseDuration * speedMultiplier));
        sizeAnimator.setInterpolator(buildInterpolator(expanding));

        sizeAnimator.addUpdateListener(anim -> {
            if (!windowRootView.isAttachedToWindow()) {
                return;
            }
            float f = (float) anim.getAnimatedValue();
            int w = Math.max(1, Math.min(animWinW, Math.round(startPillW + (targetPillWidth - startPillW) * f)));
            int h = Math.max(1, Math.min(animWinH, Math.round(startPillH + (targetPillHeight - startPillH) * f)));
            float r = Math.max(4f, safeStartRadius + (targetRadius - safeStartRadius) * f);
            float tx = originTransX + (destTransX - originTransX) * f;
            float ty = originTransY + (destTransY - originTransY) * f;

            ViewGroup.LayoutParams lp = pillView.getLayoutParams();
            if (lp != null && (lp.width != w || lp.height != h)) {
                lp.width = w;
                lp.height = h;
                pillView.setLayoutParams(lp);
            }
            pillView.setTranslationX(tx);
            pillView.setTranslationY(ty);
            activeCornerRadiusPx = r;
            pillBackground.setCornerRadius(r);
            pillView.invalidateOutline();
        });

        sizeAnimator.addListener(new AnimatorListenerAdapter() {
            private boolean cancelled = false;

            @Override
            public void onAnimationCancel(Animator animation) {
                cancelled = true;
            }

            @Override
            public void onAnimationEnd(Animator animation) {
                sizeAnimator = null;
                if (!cancelled) {
                    applyRestingGeometry(windowManager, windowRootView, pillView, params, pillBackground,
                            finalWindowWidth, finalWindowHeight, finalWindowX, finalWindowY,
                            targetPillWidth, targetPillHeight, targetRadius);
                    if (onEnd != null) {
                        onEnd.run();
                    }
                }
            }
        });

        sizeAnimator.start();
    }

    private void applyRestingGeometry(
            WindowManager windowManager,
            View windowRootView,
            View pillView,
            WindowManager.LayoutParams params,
            GradientDrawable pillBackground,
            int finalWindowWidth,
            int finalWindowHeight,
            int finalWindowX,
            int finalWindowY,
            int targetPillWidth,
            int targetPillHeight,
            float targetRadius
    ) {
        pillView.setTranslationX(0f);
        pillView.setTranslationY(0f);
        ViewGroup.LayoutParams lp = pillView.getLayoutParams();
        if (lp != null && (lp.width != targetPillWidth || lp.height != targetPillHeight)) {
            lp.width = targetPillWidth;
            lp.height = targetPillHeight;
            pillView.setLayoutParams(lp);
        }
        activeCornerRadiusPx = targetRadius;
        pillBackground.setCornerRadius(targetRadius);
        pillView.invalidateOutline();

        if (params.width != finalWindowWidth
                || params.height != finalWindowHeight
                || params.x != finalWindowX
                || params.y != finalWindowY) {
            params.width = finalWindowWidth;
            params.height = finalWindowHeight;
            params.x = finalWindowX;
            params.y = finalWindowY;
            try {
                if (windowRootView.isAttachedToWindow()) {
                    windowManager.updateViewLayout(windowRootView, params);
                }
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    private long computeDurationMs(boolean expanding) {
        if (STYLE_EMPHASIZED.equals(motionStyle)) {
            return expanding ? 420L : 320L;
        }
        if (STYLE_FLUID.equals(motionStyle)) {
            return expanding ? 360L : 280L;
        }
        return expanding ? 440L : 330L;
    }

    private Interpolator buildInterpolator(boolean expanding) {
        if (STYLE_EMPHASIZED.equals(motionStyle)) {
            return new PathInterpolator(0.20f, 0.00f, 0.00f, 1.00f);
        }
        if (STYLE_FLUID.equals(motionStyle)) {
            return new DampedSpringInterpolator(0.95, 13.5);
        }
        // Apple Dynamic Island-like liquid spring with subtle bounce on expand and crisp settle on collapse
        return expanding
                ? new DampedSpringInterpolator(0.76, 12.2)
                : new DampedSpringInterpolator(0.90, 14.2);
    }

    /**
     * Exact analytical damped harmonic oscillator normalized to [0..1] at end of curve.
     */
    private static final class DampedSpringInterpolator implements Interpolator {
        private final double zeta;
        private final double omega;
        private final double endVal;

        DampedSpringInterpolator(double dampingRatio, double angularFreq) {
            this.zeta = Math.min(0.99, Math.max(0.55, dampingRatio));
            this.omega = angularFreq;
            this.endVal = rawValue(1.0);
        }

        @Override
        public float getInterpolation(float t) {
            if (t <= 0f) return 0f;
            if (t >= 1f) return 1f;
            return (float) (rawValue(t) / endVal);
        }

        private double rawValue(double t) {
            double wd = omega * Math.sqrt(1.0 - zeta * zeta);
            double envelope = Math.exp(-zeta * omega * t);
            double cos = Math.cos(wd * t);
            double sin = Math.sin(wd * t);
            return 1.0 - envelope * (cos + (zeta / Math.sqrt(1.0 - zeta * zeta)) * sin);
        }
    }

    /**
     * Micro-scaled spring transition between compact pill and expanded Dynamic Island card.
     */
    public void crossFadeContent(View outgoing, View incoming, boolean expanding) {
        if (fadeAnimator != null) {
            fadeAnimator.cancel();
        }

        float dp = incoming.getResources().getDisplayMetrics().density;
        incoming.setVisibility(View.VISIBLE);
        incoming.setAlpha(0f);
        incoming.setScaleX(expanding ? 0.93f : 1.03f);
        incoming.setScaleY(expanding ? 0.93f : 1.03f);
        incoming.setTranslationY(expanding ? (-6f * dp) : (3f * dp));
        outgoing.setVisibility(View.VISIBLE);

        ObjectAnimator fadeOut = ObjectAnimator.ofFloat(outgoing, View.ALPHA, outgoing.getAlpha(), 0f);
        fadeOut.setDuration(Math.round(110L * speedMultiplier));

        ObjectAnimator fadeIn = ObjectAnimator.ofFloat(incoming, View.ALPHA, 0f, 1f);
        ObjectAnimator sx = ObjectAnimator.ofFloat(incoming, View.SCALE_X, incoming.getScaleX(), 1f);
        ObjectAnimator sy = ObjectAnimator.ofFloat(incoming, View.SCALE_Y, incoming.getScaleY(), 1f);
        ObjectAnimator ty = ObjectAnimator.ofFloat(incoming, View.TRANSLATION_Y, incoming.getTranslationY(), 0f);

        long inDur = Math.round((expanding ? 260L : 200L) * speedMultiplier);
        Interpolator interp = new PathInterpolator(0.20f, 0f, 0f, 1f);
        fadeIn.setDuration(inDur);
        sx.setDuration(inDur);
        sy.setDuration(inDur);
        ty.setDuration(inDur);
        fadeIn.setInterpolator(interp);
        sx.setInterpolator(interp);
        sy.setInterpolator(interp);
        ty.setInterpolator(interp);
        fadeIn.setStartDelay(Math.round(35L * speedMultiplier));
        sx.setStartDelay(Math.round(35L * speedMultiplier));
        sy.setStartDelay(Math.round(35L * speedMultiplier));
        ty.setStartDelay(Math.round(35L * speedMultiplier));

        fadeAnimator = new AnimatorSet();
        fadeAnimator.playTogether(fadeOut, fadeIn, sx, sy, ty);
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
                    outgoing.setScaleX(1f);
                    outgoing.setScaleY(1f);
                    outgoing.setTranslationY(0f);
                    incoming.setAlpha(1f);
                    incoming.setScaleX(1f);
                    incoming.setScaleY(1f);
                    incoming.setTranslationY(0f);
                }
            }
        });
        fadeAnimator.start();
    }

    /**
     * Animates secondary circular badge emergence using user's separation mode:
     * "teardrop", "pop", or "slide".
     */
    public void animateSecondaryReveal(View secondaryView, String separationMode, boolean onLeft) {
        if (secondaryView == null) return;
        if (secondaryAnimator != null) {
            secondaryAnimator.cancel();
        }
        float dp = secondaryView.getResources().getDisplayMetrics().density;
        float dir = onLeft ? 1f : -1f; // emerge away from main pill

        secondaryView.setAlpha(0f);
        if ("pop".equals(separationMode)) {
            secondaryView.setScaleX(0.35f);
            secondaryView.setScaleY(0.35f);
            secondaryView.setTranslationX(0f);
        } else if ("slide".equals(separationMode)) {
            secondaryView.setScaleX(0.92f);
            secondaryView.setScaleY(0.92f);
            secondaryView.setTranslationX(dir * 24f * dp);
        } else {
            // "teardrop" default: pulls smoothly out from main pill with organic spring stretch
            secondaryView.setScaleX(0.55f);
            secondaryView.setScaleY(0.55f);
            secondaryView.setTranslationX(dir * 20f * dp);
        }

        Interpolator interp = new DampedSpringInterpolator(0.75, 13.0);
        long dur = Math.round(320L * speedMultiplier);

        ObjectAnimator a = ObjectAnimator.ofFloat(secondaryView, View.ALPHA, 0f, 1f);
        ObjectAnimator sx = ObjectAnimator.ofFloat(secondaryView, View.SCALE_X, secondaryView.getScaleX(), 1f);
        ObjectAnimator sy = ObjectAnimator.ofFloat(secondaryView, View.SCALE_Y, secondaryView.getScaleY(), 1f);
        ObjectAnimator tx = ObjectAnimator.ofFloat(secondaryView, View.TRANSLATION_X, secondaryView.getTranslationX(), 0f);

        a.setDuration(Math.round(180L * speedMultiplier));
        sx.setDuration(dur);
        sy.setDuration(dur);
        tx.setDuration(dur);
        sx.setInterpolator(interp);
        sy.setInterpolator(interp);
        tx.setInterpolator(interp);

        secondaryAnimator = new AnimatorSet();
        secondaryAnimator.playTogether(a, sx, sy, tx);
        secondaryAnimator.start();
    }

    public void playSubtleSwitchTransition(View container) {
        if (container == null) return;
        container.setAlpha(0.55f);
        container.setScaleX(0.96f);
        container.setScaleY(0.96f);
        container.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(Math.round(220L * speedMultiplier))
                .setInterpolator(new FastOutSlowInInterpolator())
                .start();
    }

    public void startWaveformAnimation(View[] bars) {
        if (bars == null || bars.length == 0) return;
        if (eqAnimator != null && eqAnimator.isRunning()) {
            return;
        }
        eqAnimator = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2));
        eqAnimator.setDuration(860L);
        eqAnimator.setRepeatCount(ValueAnimator.INFINITE);
        eqAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
        eqAnimator.addUpdateListener(anim -> {
            float phase = (float) anim.getAnimatedValue();
            for (int i = 0; i < bars.length; i++) {
                View b = bars[i];
                if (b == null) continue;
                float s = 0.26f + 0.74f * (float) Math.abs(Math.sin(phase + i * 0.78f));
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
                bars[i].setScaleY(i % 2 == 0 ? 0.36f : 0.62f);
            }
        }
    }

    public void startPulseAnimation(View target) {
        if (target == null) return;
        if (pulseAnimator != null && pulseAnimator.isRunning()) {
            return;
        }
        pulseAnimator = ObjectAnimator.ofFloat(target, View.ALPHA, 1f, 0.48f, 1f);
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
        alertFlashAnimator.setDuration(1400L);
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
        if (secondaryAnimator != null) {
            secondaryAnimator.cancel();
            secondaryAnimator = null;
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
