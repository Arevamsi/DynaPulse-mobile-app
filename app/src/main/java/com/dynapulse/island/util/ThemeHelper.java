package com.dynapulse.island.util;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;

import androidx.appcompat.app.AppCompatDelegate;

import com.dynapulse.island.R;
import com.dynapulse.island.prefs.DynaPrefs;
import com.google.android.material.color.DynamicColors;
import com.google.android.material.slider.Slider;

/**
 * Applies Light, Dark, AMOLED, or System theme, selected Shima palette swatch overlay,
 * and optional Android 12+ wallpaper Dynamic Colors.
 */
public final class ThemeHelper {

    public static final String PALETTE_PLUM = "plum";
    public static final String PALETTE_TEAL = "teal";
    public static final String PALETTE_ROSE = "rose";
    public static final String PALETTE_GOLD = "gold";
    public static final String PALETTE_BLUE = "blue";
    public static final String PALETTE_SAGE = "sage";
    public static final String PALETTE_MONO = "mono";

    private ThemeHelper() {
    }

    public static void applyNightMode(Context context) {
        String theme = new DynaPrefs(context).getAppTheme();
        if (DynaPrefs.THEME_LIGHT.equals(theme)) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        } else if (DynaPrefs.THEME_SYSTEM.equals(theme)) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        }
    }

    public static void applyActivityTheme(Activity activity) {
        DynaPrefs prefs = new DynaPrefs(activity);
        String theme = prefs.getAppTheme();
        boolean isLight = DynaPrefs.THEME_LIGHT.equals(theme)
                || (DynaPrefs.THEME_SYSTEM.equals(theme) && isSystemLight(activity));

        if (isLight) {
            activity.setTheme(R.style.Theme_DynaPulse_Light);
        } else if (DynaPrefs.THEME_AMOLED.equals(theme)) {
            activity.setTheme(R.style.Theme_DynaPulse_Amoled);
        } else {
            activity.setTheme(R.style.Theme_DynaPulse_Dark);
        }

        if (prefs.isDynamicThemeEnabled()) {
            DynamicColors.applyToActivityIfAvailable(activity);
        } else if (!isLight && !DynaPrefs.THEME_AMOLED.equals(theme)) {
            int overlay = resolvePaletteOverlay(prefs.getAccentPalette());
            if (overlay != 0) {
                activity.getTheme().applyStyle(overlay, true);
            }
        }
    }

    private static boolean isSystemLight(Context context) {
        int nightMode = context.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;
        return nightMode == Configuration.UI_MODE_NIGHT_NO;
    }

    private static int resolvePaletteOverlay(String palette) {
        if (PALETTE_TEAL.equals(palette)) return R.style.ThemeOverlay_DynaPulse_Teal;
        if (PALETTE_ROSE.equals(palette)) return R.style.ThemeOverlay_DynaPulse_Rose;
        if (PALETTE_GOLD.equals(palette)) return R.style.ThemeOverlay_DynaPulse_Gold;
        if (PALETTE_BLUE.equals(palette)) return R.style.ThemeOverlay_DynaPulse_Blue;
        if (PALETTE_SAGE.equals(palette)) return R.style.ThemeOverlay_DynaPulse_Sage;
        if (PALETTE_MONO.equals(palette)) return R.style.ThemeOverlay_DynaPulse_Mono;
        return 0; // "plum" is built into Theme.DynaPulse.Dark
    }

    /**
     * Clamps and snaps slider values to valid bounds and step multiples so Material
     * Slider never throws.
     */
    public static void setSliderValueSafe(Slider slider, float rawValue) {
        if (slider == null)
            return;
        float from = slider.getValueFrom();
        float to = slider.getValueTo();
        float step = slider.getStepSize();
        float clamped = Math.max(from, Math.min(to, rawValue));
        if (step > 0f) {
            int steps = Math.round((clamped - from) / step);
            clamped = Math.max(from, Math.min(to, from + steps * step));
        }
        slider.setValue(clamped);
    }
}
