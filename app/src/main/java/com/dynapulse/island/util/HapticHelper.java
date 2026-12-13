package com.dynapulse.island.util;

import android.content.Context;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;

import com.dynapulse.island.prefs.DynaPrefs;

/**
 * Safe haptic feedback helper honoring user preference across API 26..35.
 */
public final class HapticHelper {

    private HapticHelper() {}

    public static void tap(Context context) {
        vibrate(context, 16L, 60);
    }

    public static void alert(Context context) {
        vibrate(context, 45L, 140);
    }

    private static void vibrate(Context context, long durationMs, int amplitude) {
        try {
            if (!new DynaPrefs(context).isHapticEnabled()) {
                return;
            }
            Vibrator vibrator = getVibrator(context);
            if (vibrator == null || !vibrator.hasVibrator()) {
                return;
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                int effAmplitude = vibrator.hasAmplitudeControl()
                        ? amplitude
                        : VibrationEffect.DEFAULT_AMPLITUDE;
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, effAmplitude));
            } else {
                vibrator.vibrate(durationMs);
            }
        } catch (Throwable ignored) {
            // Haptics are non-essential; ignore device-specific OEM errors.
        }
    }

    private static Vibrator getVibrator(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            VibratorManager vm = (VibratorManager) context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
            return vm != null ? vm.getDefaultVibrator() : null;
        }
        return (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
    }
}
