package com.dynapulse.island.util;

import android.app.Activity;
import android.content.Context;

import androidx.appcompat.app.AppCompatDelegate;

import com.dynapulse.island.R;
import com.dynapulse.island.prefs.DynaPrefs;
import com.google.android.material.color.DynamicColors;
import com.google.android.material.slider.Slider;

/**
 * Applies Light, Dark, AMOLED, or System theme plus optional Android 12+
 * Dynamic Colors.
 */
public final class ThemeHelper {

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
        if (DynaPrefs.THEME_LIGHT.equals(theme)) {
            activity.setTheme(R.style.Theme_DynaPulse_Light);
        } else if (DynaPrefs.THEME_AMOLED.equals(theme)) {
            activity.setTheme(R.style.Theme_DynaPulse_Amoled);
        } else {
            activity.setTheme(R.style.Theme_DynaPulse_Dark);
        }
        if (prefs.isDynamicThemeEnabled()) {
            DynamicColors.applyToActivityIfAvailable(activity);
        }
    }

    /**
     * Clamps and snaps slider values to valid bounds and step multiples so Material Slider never throws.
     */
    public static void setSliderValueSafe(Slider slider, float rawValue) {
        if (slider == null) return;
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
