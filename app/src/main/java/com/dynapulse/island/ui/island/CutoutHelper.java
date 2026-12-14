package com.dynapulse.island.ui.island;

import android.app.Activity;
import android.content.Context;
import android.content.res.Resources;
import android.graphics.Rect;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.DisplayCutout;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.WindowMetrics;

import com.dynapulse.island.prefs.DynaPrefs;

import java.util.List;

/**
 * Detects front camera cutout geometry (such as Redmi K50i centered punch-hole)
 * and computes responsive Dynamic Island placement without activating camera hardware.
 */
public final class CutoutHelper {

    public static final class CutoutInfo {
        public final boolean hasCutout;
        public final boolean isCenteredPunchHole;
        public final int screenWidthPx;
        public final int screenHeightPx;
        public final int statusBarHeightPx;
        public final int cutoutLeftPx;
        public final int cutoutTopPx;
        public final int cutoutRightPx;
        public final int cutoutBottomPx;
        public final int safeInsetTopPx;

        public CutoutInfo(
                boolean hasCutout,
                boolean isCenteredPunchHole,
                int screenWidthPx,
                int statusBarHeightPx,
                int cutoutLeftPx,
                int cutoutTopPx,
                int cutoutRightPx,
                int cutoutBottomPx,
                int safeInsetTopPx
        ) {
            this(hasCutout, isCenteredPunchHole, screenWidthPx, screenWidthPx * 2,
                    statusBarHeightPx, cutoutLeftPx, cutoutTopPx, cutoutRightPx, cutoutBottomPx, safeInsetTopPx);
        }

        public CutoutInfo(
                boolean hasCutout,
                boolean isCenteredPunchHole,
                int screenWidthPx,
                int screenHeightPx,
                int statusBarHeightPx,
                int cutoutLeftPx,
                int cutoutTopPx,
                int cutoutRightPx,
                int cutoutBottomPx,
                int safeInsetTopPx
        ) {
            this.hasCutout = hasCutout;
            this.isCenteredPunchHole = isCenteredPunchHole;
            this.screenWidthPx = screenWidthPx;
            this.screenHeightPx = Math.max(1, screenHeightPx);
            this.statusBarHeightPx = statusBarHeightPx;
            this.cutoutLeftPx = cutoutLeftPx;
            this.cutoutTopPx = cutoutTopPx;
            this.cutoutRightPx = cutoutRightPx;
            this.cutoutBottomPx = cutoutBottomPx;
            this.safeInsetTopPx = safeInsetTopPx;
        }

        public int getCutoutWidthPx() {
            return Math.max(0, cutoutRightPx - cutoutLeftPx);
        }

        public int getCutoutHeightPx() {
            return Math.max(0, cutoutBottomPx - cutoutTopPx);
        }
    }

    public static final class Placement {
        public final int xOffsetPx;
        public final int compactActiveXOffsetPx;
        public final int yOffsetPx;
        public final int expandedYOffsetPx;
        public final int compactWidthPx;
        public final int compactActiveWidthPx;
        public final int expandedWidthPx;
        public final int maxExpandedHeightPx;
        public final int compactHeightPx;
        public final int touchBottomPadPx;
        public final int cornerRadiusPx;
        public final int cutoutSpacerWidthPx;
        public final int statusBarGuardPx;
        public final int expandedTopCutoutClearancePx;

        public Placement(
                int xOffsetPx,
                int compactActiveXOffsetPx,
                int yOffsetPx,
                int expandedYOffsetPx,
                int compactWidthPx,
                int compactActiveWidthPx,
                int expandedWidthPx,
                int maxExpandedHeightPx,
                int compactHeightPx,
                int touchBottomPadPx,
                int cornerRadiusPx,
                int cutoutSpacerWidthPx,
                int statusBarGuardPx
        ) {
            this(
                    xOffsetPx, compactActiveXOffsetPx, yOffsetPx, expandedYOffsetPx,
                    compactWidthPx, compactActiveWidthPx, expandedWidthPx, maxExpandedHeightPx,
                    compactHeightPx, touchBottomPadPx, cornerRadiusPx, cutoutSpacerWidthPx,
                    statusBarGuardPx, Math.round(cutoutSpacerWidthPx > 0 ? 32 : 14)
            );
        }

        public Placement(
                int xOffsetPx,
                int compactActiveXOffsetPx,
                int yOffsetPx,
                int expandedYOffsetPx,
                int compactWidthPx,
                int compactActiveWidthPx,
                int expandedWidthPx,
                int maxExpandedHeightPx,
                int compactHeightPx,
                int touchBottomPadPx,
                int cornerRadiusPx,
                int cutoutSpacerWidthPx,
                int statusBarGuardPx,
                int expandedTopCutoutClearancePx
        ) {
            this.xOffsetPx = xOffsetPx;
            this.compactActiveXOffsetPx = compactActiveXOffsetPx;
            this.yOffsetPx = yOffsetPx;
            this.expandedYOffsetPx = expandedYOffsetPx;
            this.compactWidthPx = compactWidthPx;
            this.compactActiveWidthPx = compactActiveWidthPx;
            this.expandedWidthPx = expandedWidthPx;
            this.maxExpandedHeightPx = maxExpandedHeightPx;
            this.compactHeightPx = compactHeightPx;
            this.touchBottomPadPx = touchBottomPadPx;
            this.cornerRadiusPx = cornerRadiusPx;
            this.cutoutSpacerWidthPx = cutoutSpacerWidthPx;
            this.statusBarGuardPx = statusBarGuardPx;
            this.expandedTopCutoutClearancePx = expandedTopCutoutClearancePx;
        }
    }

    private CutoutHelper() {}

    public static CutoutInfo detectCutout(Context context, View attachedView) {
        Resources res = context.getResources();
        DisplayMetrics dm = res.getDisplayMetrics();
        int screenWidthPx = dm.widthPixels;
        int screenHeightPx = dm.heightPixels;
        int statusBarHeightPx = getStatusBarHeightPx(res);

        DisplayCutout cutout = null;

        // 1. Prefer full-display metrics on API 30+ (always in physical screen coordinates, even from Services)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                WindowManager wm = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
                if (wm != null) {
                    WindowMetrics metrics = (context instanceof Activity)
                            ? wm.getCurrentWindowMetrics()
                            : wm.getMaximumWindowMetrics();
                    screenWidthPx = metrics.getBounds().width();
                    screenHeightPx = metrics.getBounds().height();
                    WindowInsets insets = metrics.getWindowInsets();
                    cutout = insets.getDisplayCutout();
                    int topInset = insets.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()).top;
                    if (topInset > statusBarHeightPx) {
                        statusBarHeightPx = topInset;
                    }
                }
            } catch (Throwable ignored) {
            }
        }

        // 2. Display.getCutout() on Android 10+ (API 29+) returns true physical screen cutout coordinates
        if (cutout == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                DisplayManager displayManager =
                        (DisplayManager) context.getSystemService(Context.DISPLAY_SERVICE);
                if (displayManager != null) {
                    Display defaultDisplay = displayManager.getDisplay(Display.DEFAULT_DISPLAY);
                    if (defaultDisplay != null) {
                        cutout = defaultDisplay.getCutout();
                        DisplayMetrics realMetrics = new DisplayMetrics();
                        defaultDisplay.getRealMetrics(realMetrics);
                        if (realMetrics.widthPixels > 0) {
                            screenWidthPx = realMetrics.widthPixels;
                        }
                        if (realMetrics.heightPixels > 0) {
                            screenHeightPx = realMetrics.heightPixels;
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
        }

        // 3. Fallback to attached View WindowInsets; translate window-local rects to screen coordinates
        int attachedWindowOffsetX = 0;
        int attachedWindowOffsetY = 0;
        boolean translatedFromSmallWindow = false;
        if (cutout == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && attachedView != null) {
            try {
                WindowInsets rootInsets = attachedView.getRootWindowInsets();
                if (rootInsets != null) {
                    cutout = rootInsets.getDisplayCutout();
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        int topInset = rootInsets.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()).top;
                        if (topInset > statusBarHeightPx) {
                            statusBarHeightPx = topInset;
                        }
                    }
                    if (attachedView.getWidth() > 0 && attachedView.getWidth() < screenWidthPx - 8) {
                        int[] loc = new int[2];
                        attachedView.getLocationOnScreen(loc);
                        attachedWindowOffsetX = loc[0];
                        attachedWindowOffsetY = loc[1];
                        translatedFromSmallWindow = true;
                    }
                }
            } catch (Throwable ignored) {
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && cutout != null) {
            int safeTop = cutout.getSafeInsetTop() + attachedWindowOffsetY;
            List<Rect> rects = cutout.getBoundingRects();
            Rect rawTopCutout = pickTopCutoutRect(rects);
            if (rawTopCutout != null) {
                Rect topCutout = new Rect(rawTopCutout);
                if (translatedFromSmallWindow) {
                    topCutout.offset(attachedWindowOffsetX, attachedWindowOffsetY);
                }
                int center = screenWidthPx / 2;
                int cutoutCenter = topCutout.centerX();
                boolean centered = Math.abs(cutoutCenter - center) <= Math.max(24, screenWidthPx / 12);
                return new CutoutInfo(
                        true,
                        centered,
                        screenWidthPx,
                        screenHeightPx,
                        statusBarHeightPx,
                        topCutout.left,
                        topCutout.top,
                        topCutout.right,
                        topCutout.bottom,
                        safeTop
                );
            }
            if (safeTop > 0) {
                return new CutoutInfo(true, false, screenWidthPx, screenHeightPx, statusBarHeightPx, 0, 0, 0, safeTop, safeTop);
            }
        }

        return new CutoutInfo(false, false, screenWidthPx, screenHeightPx, statusBarHeightPx, 0, 0, 0, 0, statusBarHeightPx);
    }

    private static Rect pickTopCutoutRect(List<Rect> rects) {
        if (rects == null || rects.isEmpty()) {
            return null;
        }
        Rect best = null;
        for (Rect r : rects) {
            if (r != null && r.height() > 0 && r.width() > 0) {
                if (best == null || r.top < best.top) {
                    best = r;
                }
            }
        }
        return best;
    }

    public static Placement computePlacement(Context context, CutoutInfo info, DynaPrefs prefs) {
        float density = context.getResources().getDisplayMetrics().density;
        return computePlacement(
                density,
                info,
                prefs.getPillWidthDp(),
                prefs.getPillHeightDp(),
                prefs.getExpandedWidthDp(),
                prefs.getCornerRadiusDp(),
                prefs.getOffsetXDp(),
                prefs.getOffsetYDp(),
                prefs.getCutoutAlignMode(),
                prefs.getExpandedRenderMode()
        );
    }

    /**
     * Pure placement calculation (unit-testable without WindowManager).
     */
    public static Placement computePlacement(
            float density,
            CutoutInfo info,
            int pillWidthDp,
            int pillHeightDp,
            int cornerRadiusDp,
            int offsetXDp,
            int offsetYDp,
            String alignMode
    ) {
        return computePlacement(
                density,
                info,
                pillWidthDp,
                pillHeightDp,
                DynaPrefs.DEFAULT_EXPANDED_WIDTH_DP,
                cornerRadiusDp,
                offsetXDp,
                offsetYDp,
                alignMode,
                DynaPrefs.EXPAND_SEPARATE_CARD
        );
    }

    public static Placement computePlacement(
            float density,
            CutoutInfo info,
            int pillWidthDp,
            int pillHeightDp,
            int expandedWidthDp,
            int cornerRadiusDp,
            int offsetXDp,
            int offsetYDp,
            String alignMode,
            String expandedRenderMode
    ) {
        int widthPx = Math.round(pillWidthDp * density);
        int heightPx = Math.round(pillHeightDp * density);
        int radiusPx = Math.round(cornerRadiusDp * density);
        int xOffsetPx = Math.round(offsetXDp * density);
        int userYAdjustPx = Math.round(offsetYDp * density);

        int screenMargin = DynaPrefs.EXPAND_WRAP_CAMERA.equals(expandedRenderMode)
                ? Math.round(8 * density)
                : Math.round(24 * density);
        int maxAllowedWidth = Math.max(widthPx, info.screenWidthPx - screenMargin);
        widthPx = Math.min(widthPx, maxAllowedWidth);

        int expandedWidthPx = Math.min(Math.round(expandedWidthDp * density), maxAllowedWidth);
        int statusBarGuardPx = Math.max(info.statusBarHeightPx, info.safeInsetTopPx);

        int yOffsetPx;
        int cutoutSpacerWidthPx = 0;

        if (DynaPrefs.ALIGN_BELOW_CUTOUT.equals(alignMode)) {
            yOffsetPx = statusBarGuardPx + Math.round(4 * density) + userYAdjustPx;
        } else {
            if (info.hasCutout && info.isCenteredPunchHole && info.getCutoutHeightPx() > 0) {
                // Account for bezel-top margin inside DisplayCutout bounding rect (top == 0) so the pill aligns with the physical lens
                int effectiveTop = info.cutoutTopPx == 0
                        ? Math.round(info.getCutoutHeightPx() * 0.22f)
                        : info.cutoutTopPx;
                int cutoutMidY = (effectiveTop + info.cutoutBottomPx) / 2;
                int centeredTop = Math.max(Math.round(3 * density), cutoutMidY - (heightPx / 2));
                int fineDelta = userYAdjustPx - Math.round(DynaPrefs.DEFAULT_OFFSET_Y_DP * density);
                yOffsetPx = Math.max(0, centeredTop + fineDelta);
                cutoutSpacerWidthPx = Math.min(widthPx / 2, info.getCutoutWidthPx() + Math.round(8 * density));
                int minWrapWidth = info.getCutoutWidthPx() + Math.round(28 * density);
                widthPx = Math.max(widthPx, minWrapWidth);
            } else {
                yOffsetPx = userYAdjustPx;
            }
        }

        // Keep active compact pill concise and balanced around the centered camera while still preventing right status icon overlap
        int desiredActivePx = Math.max(widthPx + Math.round(32 * density), Math.round(116 * density));
        int activeMaxPx = Math.round(info.screenWidthPx * 0.32f);
        int activeCompactWidthPx = Math.min(maxAllowedWidth, Math.min(desiredActivePx, Math.max(widthPx, activeMaxPx)));
        int compactActiveXOffsetPx = xOffsetPx;
        if (!DynaPrefs.ALIGN_BELOW_CUTOUT.equals(alignMode) && info.screenWidthPx > 0) {
            int halfActive = activeCompactWidthPx / 2;
            int rightAllowanceFromCenter = Math.round(info.screenWidthPx * 0.098f);
            if (info.hasCutout && info.isCenteredPunchHole) {
                int cutoutRightFromCenter = Math.max(0, info.cutoutRightPx - (info.screenWidthPx / 2));
                rightAllowanceFromCenter = Math.max(rightAllowanceFromCenter, cutoutRightFromCenter + Math.round(20 * density));
            }
            if (halfActive > rightAllowanceFromCenter) {
                compactActiveXOffsetPx = xOffsetPx - (halfActive - rightAllowanceFromCenter);
            }
        }

        // Transparent bottom touch cushion ensures lower-rim taps on the camera pill clear TYPE_STATUS_BAR
        int visualBottom = yOffsetPx + heightPx;
        int minTouchableBottom = statusBarGuardPx + Math.round(20 * density);
        int touchBottomPadPx = DynaPrefs.ALIGN_BELOW_CUTOUT.equals(alignMode)
                ? 0
                : Math.max(Math.round(8 * density), Math.min(Math.round(24 * density), minTouchableBottom - visualBottom));

        int expandedYOffsetPx = DynaPrefs.EXPAND_WRAP_CAMERA.equals(expandedRenderMode)
                ? yOffsetPx
                : statusBarGuardPx + Math.round(6 * density);
        int expandedTopClearancePx = (DynaPrefs.EXPAND_WRAP_CAMERA.equals(expandedRenderMode)
                && info.hasCutout && info.isCenteredPunchHole && info.cutoutBottomPx > expandedYOffsetPx)
                ? (info.cutoutBottomPx - expandedYOffsetPx) + Math.round(6 * density)
                : Math.round(14 * density);
        int bottomSafeMargin = Math.round(24 * density);
        int maxExpandedHeightPx = Math.max(
                Math.round(120 * density),
                info.screenHeightPx - expandedYOffsetPx - bottomSafeMargin
        );

        return new Placement(
                xOffsetPx,
                compactActiveXOffsetPx,
                yOffsetPx,
                expandedYOffsetPx,
                widthPx,
                activeCompactWidthPx,
                expandedWidthPx,
                maxExpandedHeightPx,
                heightPx,
                touchBottomPadPx,
                radiusPx,
                cutoutSpacerWidthPx,
                statusBarGuardPx,
                expandedTopClearancePx
        );
    }

    public static int getRecommendedDefaultYDp(Context context, CutoutInfo info) {
        float density = context.getResources().getDisplayMetrics().density;
        if (info.hasCutout && info.isCenteredPunchHole) {
            return DynaPrefs.DEFAULT_OFFSET_Y_DP;
        }
        return Math.max(6, Math.round(info.statusBarHeightPx / Math.max(1f, density)) + 4);
    }

    public static int dpToPx(Context context, int dp) {
        return Math.round(dp * context.getResources().getDisplayMetrics().density);
    }

    private static int getStatusBarHeightPx(Resources res) {
        int id = res.getIdentifier("status_bar_height", "dimen", "android");
        if (id > 0) {
            return res.getDimensionPixelSize(id);
        }
        return Math.round(28 * res.getDisplayMetrics().density);
    }
}
