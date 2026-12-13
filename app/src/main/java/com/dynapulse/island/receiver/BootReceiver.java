package com.dynapulse.island.receiver;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.dynapulse.island.permission.PermissionManager;
import com.dynapulse.island.prefs.DynaPrefs;
import com.dynapulse.island.service.DynamicIslandService;

/**
 * Optionally restores the Dynamic Island service after reboot or app update
 * when explicitly enabled by the user and overlay permission is granted.
 */
public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) {
            return;
        }
        String action = intent.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(action)
                && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            return;
        }
        DynaPrefs prefs = new DynaPrefs(context);
        if (prefs.isIslandEnabled()
                && prefs.isAutoStartOnBoot()
                && PermissionManager.canDrawOverlays(context)) {
            DynamicIslandService.startSafely(context);
        }
    }
}
