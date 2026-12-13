package com.dynapulse.island.receiver;

import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.ContentObserver;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.os.Handler;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

/**
 * Passive, zero-polling monitor for system status alerts:
 * Battery Saver, Airplane Mode, Do Not Disturb, Flashlight (TorchCallback),
 * Brightness, Rotation Lock, and App Install/Uninstall.
 */
public class SystemAlertsMonitor {

    public enum AlertType {
        BATTERY_SAVER,
        AIRPLANE_MODE,
        DND,
        FLASHLIGHT,
        BRIGHTNESS,
        ROTATION,
        APP_CHANGE
    }

    public interface Listener {
        void onSystemAlert(AlertType type, String badge, String title, String detail, boolean activeState, int percentValue);
    }

    private final Context context;
    private final Handler handler;
    private final Listener listener;

    private BroadcastReceiver systemReceiver;
    private BroadcastReceiver packageReceiver;
    private CameraManager cameraManager;
    private CameraManager.TorchCallback torchCallback;
    private ContentObserver settingsObserver;

    private String backTorchCameraId = null;
    private boolean torchOn = false;
    private boolean torchInitialized = false;
    private int lastBrightnessPct = -1;
    private int lastAccelRotation = -1;
    private boolean started = false;

    public SystemAlertsMonitor(Context context, Handler handler, Listener listener) {
        this.context = context.getApplicationContext();
        this.handler = handler;
        this.listener = listener;
    }

    public void start() {
        if (started) return;
        started = true;
        registerBroadcasts();
        registerTorchCallback();
        registerSettingsObserver();
    }

    public boolean isTorchOn() {
        return torchOn;
    }

    public void toggleFlashlight() {
        if (cameraManager == null || TextUtils.isEmpty(backTorchCameraId)) {
            return;
        }
        try {
            cameraManager.setTorchMode(backTorchCameraId, !torchOn);
        } catch (Throwable ignored) {
        }
    }

    private void registerBroadcasts() {
        systemReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context ctx, Intent intent) {
                if (intent == null || listener == null) return;
                String action = intent.getAction();
                if (PowerManager.ACTION_POWER_SAVE_MODE_CHANGED.equals(action)) {
                    PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
                    boolean on = pm != null && pm.isPowerSaveMode();
                    listener.onSystemAlert(
                            AlertType.BATTERY_SAVER,
                            "Power",
                            on ? "Battery Saver On" : "Battery Saver Off",
                            on ? "Power saving active" : "Standard performance",
                            on,
                            -1
                    );
                } else if (Intent.ACTION_AIRPLANE_MODE_CHANGED.equals(action)) {
                    boolean on = intent.getBooleanExtra("state", false);
                    listener.onSystemAlert(
                            AlertType.AIRPLANE_MODE,
                            "Network",
                            on ? "Airplane Mode On" : "Airplane Mode Off",
                            on ? "Radios disabled" : "Radios restored",
                            on,
                            -1
                    );
                } else if (NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED.equals(action)) {
                    NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
                    if (nm != null) {
                        int filter = nm.getCurrentInterruptionFilter();
                        boolean dndOn = filter != NotificationManager.INTERRUPTION_FILTER_ALL;
                        listener.onSystemAlert(
                                AlertType.DND,
                                "DND",
                                dndOn ? "Do Not Disturb On" : "Do Not Disturb Off",
                                dndOn ? "Notifications silenced" : "Normal interruptions",
                                dndOn,
                                -1
                        );
                    }
                }
            }
        };
        IntentFilter sysFilter = new IntentFilter();
        sysFilter.addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED);
        sysFilter.addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED);
        sysFilter.addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED);
        ContextCompat.registerReceiver(context, systemReceiver, sysFilter, ContextCompat.RECEIVER_EXPORTED);

        packageReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context ctx, Intent intent) {
                if (intent == null || listener == null || intent.getData() == null) return;
                if (intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return;
                String pkg = intent.getData().getSchemeSpecificPart();
                if (TextUtils.isEmpty(pkg)) return;
                boolean added = Intent.ACTION_PACKAGE_ADDED.equals(intent.getAction());
                listener.onSystemAlert(
                        AlertType.APP_CHANGE,
                        "Apps",
                        added ? "App Installed" : "App Uninstalled",
                        pkg,
                        added,
                        -1
                );
            }
        };
        IntentFilter pkgFilter = new IntentFilter();
        pkgFilter.addAction(Intent.ACTION_PACKAGE_ADDED);
        pkgFilter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        pkgFilter.addDataScheme("package");
        ContextCompat.registerReceiver(context, packageReceiver, pkgFilter, ContextCompat.RECEIVER_EXPORTED);
    }

    private void registerTorchCallback() {
        try {
            cameraManager = (CameraManager) context.getSystemService(Context.CAMERA_SERVICE);
            if (cameraManager == null) return;
            for (String id : cameraManager.getCameraIdList()) {
                CameraCharacteristics chars = cameraManager.getCameraCharacteristics(id);
                Boolean hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                Integer lensFacing = chars.get(CameraCharacteristics.LENS_FACING);
                if (Boolean.TRUE.equals(hasFlash)
                        && lensFacing != null
                        && lensFacing == CameraCharacteristics.LENS_FACING_BACK) {
                    backTorchCameraId = id;
                    break;
                }
            }
            torchCallback = new CameraManager.TorchCallback() {
                @Override
                public void onTorchModeChanged(@NonNull String cameraId, boolean enabled) {
                    if (backTorchCameraId != null && !cameraId.equals(backTorchCameraId)) return;
                    boolean changed = torchOn != enabled;
                    torchOn = enabled;
                    if (!torchInitialized) {
                        torchInitialized = true;
                        return;
                    }
                    if (changed && listener != null) {
                        listener.onSystemAlert(
                                AlertType.FLASHLIGHT,
                                "Torch",
                                enabled ? "Flashlight On" : "Flashlight Off",
                                enabled ? "Tap to turn off" : "Torch disabled",
                                enabled,
                                -1
                        );
                    }
                }
            };
            cameraManager.registerTorchCallback(torchCallback, handler);
        } catch (Throwable ignored) {
        }
    }

    private void registerSettingsObserver() {
        try {
            lastBrightnessPct = readBrightnessPercent();
            lastAccelRotation = Settings.System.getInt(
                    context.getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, 0);
            settingsObserver = new ContentObserver(handler) {
                @Override
                public void onChange(boolean selfChange) {
                    int b = readBrightnessPercent();
                    if (b >= 0 && Math.abs(b - lastBrightnessPct) >= 3) {
                        lastBrightnessPct = b;
                        if (listener != null) {
                            listener.onSystemAlert(
                                    AlertType.BRIGHTNESS,
                                    "Display",
                                    "Brightness " + b + "%",
                                    "Screen brightness adjusted",
                                    true,
                                    b
                            );
                        }
                    }
                    int rot = Settings.System.getInt(
                            context.getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, 0);
                    if (rot != lastAccelRotation) {
                        lastAccelRotation = rot;
                        boolean autoRotate = (rot == 1);
                        if (listener != null) {
                            listener.onSystemAlert(
                                    AlertType.ROTATION,
                                    "Display",
                                    autoRotate ? "Auto-Rotate On" : "Rotation Locked",
                                    autoRotate ? "Screen rotates freely" : "Portrait orientation locked",
                                    autoRotate,
                                    -1
                            );
                        }
                    }
                }
            };
            context.getContentResolver().registerContentObserver(
                    Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS),
                    false,
                    settingsObserver
            );
            context.getContentResolver().registerContentObserver(
                    Settings.System.getUriFor(Settings.System.ACCELEROMETER_ROTATION),
                    false,
                    settingsObserver
            );
        } catch (Throwable ignored) {
        }
    }

    private int readBrightnessPercent() {
        try {
            int val = Settings.System.getInt(context.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, 128);
            return Math.max(0, Math.min(100, Math.round((val * 100f) / 255f)));
        } catch (Throwable ignored) {
            return -1;
        }
    }

    public void destroy() {
        if (!started) return;
        started = false;
        if (systemReceiver != null) {
            try {
                context.unregisterReceiver(systemReceiver);
            } catch (Throwable ignored) {
            }
        }
        if (packageReceiver != null) {
            try {
                context.unregisterReceiver(packageReceiver);
            } catch (Throwable ignored) {
            }
        }
        if (cameraManager != null && torchCallback != null) {
            try {
                cameraManager.unregisterTorchCallback(torchCallback);
            } catch (Throwable ignored) {
            }
        }
        if (settingsObserver != null) {
            try {
                context.getContentResolver().unregisterContentObserver(settingsObserver);
            } catch (Throwable ignored) {
            }
        }
    }
}
