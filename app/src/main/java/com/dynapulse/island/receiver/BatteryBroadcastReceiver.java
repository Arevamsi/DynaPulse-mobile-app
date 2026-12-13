package com.dynapulse.island.receiver;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.BatteryManager;

/**
 * Monitors battery percentage, charging start/stop, source type, charging completion,
 * and low-battery alerts via Android battery broadcasts and BatteryManager.
 */
public class BatteryBroadcastReceiver extends BroadcastReceiver {

    public static final int LOW_BATTERY_THRESHOLD_PERCENT = 15;

    public interface BatteryListener {
        void onBatteryUpdated(
                int percent,
                boolean isCharging,
                boolean isFull,
                boolean justPluggedIn,
                boolean justCompletedCharging,
                boolean justLowBattery,
                String sourceLabel,
                boolean isFastCharging,
                float tempCelsius
        );
    }

    private final BatteryListener listener;
    private boolean wasCharging = false;
    private boolean fullAlertEmittedForSession = false;
    private boolean lowBatteryEmittedForCycle = false;

    public BatteryBroadcastReceiver(BatteryListener listener) {
        this.listener = listener;
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || listener == null) {
            return;
        }
        String action = intent.getAction();
        if (Intent.ACTION_POWER_DISCONNECTED.equals(action)) {
            wasCharging = false;
            fullAlertEmittedForSession = false;
            listener.onBatteryUpdated(-1, false, false, false, false, false, "Battery", false, 0f);
            return;
        }

        int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        int percent = (level >= 0 && scale > 0) ? Math.round((level * 100f) / scale) : -1;

        int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN);
        int plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
        int tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0);
        float tempC = tempTenths / 10f;

        boolean isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING
                || status == BatteryManager.BATTERY_STATUS_FULL
                || plugged != 0
                || Intent.ACTION_POWER_CONNECTED.equals(action);

        boolean isFull = status == BatteryManager.BATTERY_STATUS_FULL || (isCharging && percent >= 100);
        boolean justPlugged = (isCharging && !wasCharging) || Intent.ACTION_POWER_CONNECTED.equals(action);
        boolean justCompleted = isFull && !fullAlertEmittedForSession;

        if (!isCharging) {
            fullAlertEmittedForSession = false;
        } else if (isFull) {
            fullAlertEmittedForSession = true;
        }

        boolean isLow = !isCharging && percent > 0 && percent <= LOW_BATTERY_THRESHOLD_PERCENT;
        boolean justLow = (isLow && !lowBatteryEmittedForCycle) || Intent.ACTION_BATTERY_LOW.equals(action);
        if (isCharging || percent > LOW_BATTERY_THRESHOLD_PERCENT + 5) {
            lowBatteryEmittedForCycle = false;
        } else if (isLow) {
            lowBatteryEmittedForCycle = true;
        }

        wasCharging = isCharging;

        String sourceLabel = "USB";
        boolean isFast = false;
        if ((plugged & BatteryManager.BATTERY_PLUGGED_AC) != 0) {
            sourceLabel = "AC Fast";
            isFast = true;
        } else if ((plugged & BatteryManager.BATTERY_PLUGGED_WIRELESS) != 0) {
            sourceLabel = "Wireless";
        } else if ((plugged & BatteryManager.BATTERY_PLUGGED_USB) != 0) {
            sourceLabel = "USB";
        }

        listener.onBatteryUpdated(
                percent,
                isCharging,
                isFull,
                justPlugged,
                justCompleted,
                justLow,
                sourceLabel,
                isFast,
                tempC
        );
    }
}
