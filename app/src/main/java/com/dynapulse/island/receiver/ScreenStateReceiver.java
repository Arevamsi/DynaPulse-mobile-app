package com.dynapulse.island.receiver;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Tracks screen on/off and device unlock transitions so animations pause when screen is off
 * and sensitive notification previews respect lock-screen state.
 */
public class ScreenStateReceiver extends BroadcastReceiver {

    public interface ScreenStateListener {
        void onScreenOff();
        void onScreenOn();
        void onDeviceUnlocked();
    }

    private final ScreenStateListener listener;

    public ScreenStateReceiver(ScreenStateListener listener) {
        this.listener = listener;
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || listener == null) {
            return;
        }
        String action = intent.getAction();
        if (Intent.ACTION_SCREEN_OFF.equals(action)) {
            listener.onScreenOff();
        } else if (Intent.ACTION_SCREEN_ON.equals(action)) {
            listener.onScreenOn();
        } else if (Intent.ACTION_USER_PRESENT.equals(action)) {
            listener.onDeviceUnlocked();
        }
    }
}
