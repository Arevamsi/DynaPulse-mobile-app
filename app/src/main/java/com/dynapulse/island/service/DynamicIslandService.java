package com.dynapulse.island.service;

import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;

import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.dynapulse.island.DynaPulseApplication;
import com.dynapulse.island.R;
import com.dynapulse.island.animation.IslandAnimatorController;
import com.dynapulse.island.connectivity.ConnectivityMonitor;
import com.dynapulse.island.media.MediaSessionController;
import com.dynapulse.island.notification.IslandNotificationData;
import com.dynapulse.island.notification.IslandNotificationData.Category;
import com.dynapulse.island.notification.IslandNotificationData.NavDirection;
import com.dynapulse.island.notification.NotificationBridge;
import com.dynapulse.island.permission.PermissionManager;
import com.dynapulse.island.prefs.DynaPrefs;
import com.dynapulse.island.prefs.GestureAction;
import com.dynapulse.island.receiver.BatteryBroadcastReceiver;
import com.dynapulse.island.receiver.ScreenStateReceiver;
import com.dynapulse.island.receiver.SystemAlertsMonitor;
import com.dynapulse.island.receiver.SystemAlertsMonitor.AlertType;
import com.dynapulse.island.receiver.VolumeBroadcastReceiver;
import com.dynapulse.island.shortcut.AppShortcutManager;
import com.dynapulse.island.shortcut.AppShortcutManager.AppEntry;
import com.dynapulse.island.timer.TimerStopwatchManager;
import com.dynapulse.island.ui.activities.MainActivity;
import com.dynapulse.island.ui.island.CutoutHelper;
import com.dynapulse.island.ui.island.DynamicIslandView;
import com.dynapulse.island.ui.island.IslandData;
import com.dynapulse.island.ui.island.IslandState.ExpandLevel;
import com.dynapulse.island.ui.island.IslandState.IslandMode;
import com.dynapulse.island.util.HapticHelper;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Foreground Service managing the floating Dynamic Island WindowManager overlay,
 * system alert monitors, configurable gestures, secondary pill, and lifecycle cleanup.
 */
public class DynamicIslandService extends Service implements
        DynamicIslandView.ActionCallback,
        BatteryBroadcastReceiver.BatteryListener,
        VolumeBroadcastReceiver.VolumeListener,
        ScreenStateReceiver.ScreenStateListener,
        MediaSessionController.MediaListener,
        NotificationBridge.Listener,
        TimerStopwatchManager.Listener,
        ConnectivityMonitor.Listener,
        SystemAlertsMonitor.Listener,
        SharedPreferences.OnSharedPreferenceChangeListener {

    public static final String ACTION_START = "com.dynapulse.island.action.START";
    public static final String ACTION_STOP = "com.dynapulse.island.action.STOP";
    public static final String ACTION_DEMO_EXPAND = "com.dynapulse.island.action.DEMO_EXPAND";
    public static final String ACTION_DEMO_CHARGING = "com.dynapulse.island.action.DEMO_CHARGING";
    public static final String ACTION_DEMO_VOLUME = "com.dynapulse.island.action.DEMO_VOLUME";
    public static final String ACTION_DEMO_NOTIF = "com.dynapulse.island.action.DEMO_NOTIF";
    public static final String ACTION_DEMO_CALL = "com.dynapulse.island.action.DEMO_CALL";
    public static final String ACTION_DEMO_NAV = "com.dynapulse.island.action.DEMO_NAV";
    public static final String ACTION_DEMO_CONNECTIVITY = "com.dynapulse.island.action.DEMO_CONNECTIVITY";

    private static final int NOTIF_ID_SERVICE = 1001;
    private static final int NOTIF_ID_CHARGING_FULL = 1002;
    private static final int NOTIF_ID_TIMER_DONE = 1003;

    private static volatile DynamicIslandService runningInstance = null;
    private static volatile boolean serviceRunning = false;
    private static volatile String lastStartupError = null;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final IslandData islandData = new IslandData();

    private DynaPrefs prefs;
    private WindowManager windowManager;
    private WindowManager.LayoutParams layoutParams;
    private DynamicIslandView islandView;
    private IslandAnimatorController animatorController;
    private CutoutHelper.CutoutInfo cutoutInfo;
    private CutoutHelper.Placement currentPlacement;

    private BatteryBroadcastReceiver batteryReceiver;
    private VolumeBroadcastReceiver volumeReceiver;
    private VolumeBroadcastReceiver.VolumeContentObserver volumeObserver;
    private ScreenStateReceiver screenReceiver;
    private MediaSessionController mediaController;
    private ConnectivityMonitor connectivityMonitor;
    private SystemAlertsMonitor systemAlertsMonitor;

    private boolean overlayAdded = false;
    private boolean usingAccessibilityOverlay = false;
    private boolean receiversRegistered = false;
    private boolean screenOn = true;
    private boolean isLandscape = false;
    private final Set<String> suppressedKeys = new HashSet<>();
    private List<AppEntry> cachedFavoriteApps = new ArrayList<>();
    private volatile List<AppEntry> cachedAllApps = null;
    private volatile boolean loadingAllApps = false;
    private String pendingAppSearchQuery = "";

    private final Runnable clearVolumeRunnable = () -> {
        islandData.transientVolumeActive = false;
        islandData.volumeStreamsDrawerOpen = false;
        collapseAndRefresh();
    };

    private final Runnable clearChargingTransientRunnable = () -> {
        islandData.transientChargingPlugActive = false;
        islandData.transientChargingCompleteActive = false;
        islandData.transientChargingStoppedActive = false;
        islandData.transientLowBatteryActive = false;
        collapseAndRefresh();
    };

    private final Runnable clearNotificationTransientRunnable = () -> {
        islandData.transientNotificationActive = false;
        collapseAndRefresh();
    };

    private final Runnable clearConnectivityRunnable = () -> {
        islandData.transientConnectivityActive = false;
        collapseAndRefresh();
    };

    private final Runnable clearSystemAlertRunnable = () -> {
        islandData.transientSystemAlertActive = false;
        collapseAndRefresh();
    };

    private final Runnable clearTimerDoneRunnable = () -> {
        islandData.transientTimerDoneActive = false;
        collapseAndRefresh();
    };

    private final Runnable autoCollapseRunnable = () -> {
        if (islandView != null && islandView.getExpandLevel() == ExpandLevel.EXPANDED) {
            setExpanded(false);
        }
    };

    private final Runnable callDurationRunnable = new Runnable() {
        @Override
        public void run() {
            if (!overlayAdded || !screenOn || islandData.activeCall == null || islandData.activeCall.isIncomingCall) {
                return;
            }
            refreshIslandUI();
            mainHandler.postDelayed(this, 1000L);
        }
    };

    private final Runnable chargingStatsRunnable = new Runnable() {
        @Override
        public void run() {
            if (!overlayAdded || !screenOn || islandView == null
                    || islandView.getExpandLevel() != ExpandLevel.EXPANDED
                    || !islandData.isCharging) {
                return;
            }
            float liveAmps = BatteryBroadcastReceiver.readCurrentAmps(DynamicIslandService.this);
            if (liveAmps > 0.01f) {
                islandData.batteryCurrentAmps = liveAmps;
                if (islandData.batteryVoltageVolts > 0f) {
                    islandData.batteryWatts = islandData.batteryVoltageVolts * liveAmps;
                }
            }
            refreshIslandUI();
            mainHandler.postDelayed(this, 1000L);
        }
    };

    public static boolean isRunning() {
        return serviceRunning;
    }

    public static String getLastStartupError() {
        return lastStartupError;
    }

    public static void clearLastStartupError() {
        lastStartupError = null;
    }

    public static boolean startSafely(Context context) {
        if (!PermissionManager.hasEssentialOverlayPermission(context)) {
            return false;
        }
        Intent intent = new Intent(context, DynamicIslandService.class);
        intent.setAction(ACTION_START);
        try {
            ContextCompat.startForegroundService(context, intent);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static void notifyAccessibilityOverlayStateChanged() {
        DynamicIslandService svc = runningInstance;
        if (svc == null) {
            return;
        }
        svc.mainHandler.post(svc::syncOverlayWindowTypeIfNeeded);
    }

    public static void stopSafely(Context context) {
        Intent intent = new Intent(context, DynamicIslandService.class);
        intent.setAction(ACTION_STOP);
        try {
            context.stopService(intent);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        runningInstance = this;
        serviceRunning = true;
        lastStartupError = null;
        prefs = new DynaPrefs(this);
        prefs.registerListener(this);
        prefs.setServiceStartTimeMs(System.currentTimeMillis());

        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        animatorController = new IslandAnimatorController();
        animatorController.setSpeedMultiplier(prefs.getAnimSpeedMultiplier());

        if (!startForegroundCompat()) {
            prefs.setIslandEnabled(false);
            stopSelf();
            return;
        }

        if (!PermissionManager.hasEssentialOverlayPermission(this)) {
            lastStartupError = "Overlay permission is not granted.";
            prefs.setIslandEnabled(false);
            stopSelf();
            return;
        }

        try {
            setupOverlayWindow();
            if (!overlayAdded) {
                prefs.setIslandEnabled(false);
                stopSelf();
                return;
            }
            registerSubsystems();
            reloadShortcutsAsync();
            refreshIslandUI();
        } catch (Throwable t) {
            lastStartupError = t.getClass().getSimpleName() + ": " + t.getMessage();
            prefs.setIslandEnabled(false);
            stopSelf();
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null) {
            String action = intent.getAction();
            if (ACTION_STOP.equals(action)) {
                stopSelf();
                return START_NOT_STICKY;
            } else if (ACTION_DEMO_EXPAND.equals(action)) {
                toggleExpand();
            } else if (ACTION_DEMO_CHARGING.equals(action)) {
                triggerDemoCharging();
            } else if (ACTION_DEMO_VOLUME.equals(action)) {
                triggerDemoVolume();
            } else if (ACTION_DEMO_NOTIF.equals(action)) {
                triggerDemoNotification();
            } else if (ACTION_DEMO_CALL.equals(action)) {
                triggerDemoCall();
            } else if (ACTION_DEMO_NAV.equals(action)) {
                triggerDemoNavigation();
            } else if (ACTION_DEMO_CONNECTIVITY.equals(action)) {
                triggerDemoConnectivity();
            }
        }
        if (!overlayAdded && PermissionManager.hasEssentialOverlayPermission(this)) {
            try {
                setupOverlayWindow();
                refreshIslandUI();
            } catch (Throwable ignored) {
            }
        }
        return START_STICKY;
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (islandView == null || layoutParams == null || !overlayAdded) {
            return;
        }
        isLandscape = newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE;
        updateOverlayVisibility();
        if (islandView.getVisibility() == View.VISIBLE) {
            updatePlacementGeometry(true);
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private boolean startForegroundCompat() {
        Intent openIntent = new Intent(this, MainActivity.class);
        openIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent contentIntent = PendingIntent.getActivity(
                this,
                0,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Notification notification = new NotificationCompat.Builder(this, DynaPulseApplication.CHANNEL_ISLAND_SERVICE)
                .setSmallIcon(R.drawable.ic_bolt)
                .setContentTitle(getString(R.string.fgs_title))
                .setContentText(getString(R.string.fgs_text))
                .setContentIntent(contentIntent)
                .setOngoing(true)
                .setSilent(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build();

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(NOTIF_ID_SERVICE, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            } else {
                startForeground(NOTIF_ID_SERVICE, notification);
            }
            return true;
        } catch (Throwable t) {
            lastStartupError = "Foreground service blocked: " + t.getMessage();
            return false;
        }
    }

    private void syncOverlayWindowTypeIfNeeded() {
        if (!serviceRunning) {
            return;
        }
        boolean shouldUseAcc = DynaAccessibilityOverlayService.isConnected();
        if (overlayAdded && shouldUseAcc == usingAccessibilityOverlay) {
            return;
        }
        detachOverlayView();
        setupOverlayWindow();
        if (overlayAdded) {
            refreshIslandUI();
        }
    }

    private void detachOverlayView() {
        if (overlayAdded && windowManager != null && islandView != null) {
            try {
                windowManager.removeViewImmediate(islandView);
            } catch (Throwable ignored) {
            }
            overlayAdded = false;
            islandView = null;
            usingAccessibilityOverlay = false;
        }
    }

    private void setupOverlayWindow() {
        if (overlayAdded) {
            return;
        }
        DynaAccessibilityOverlayService accService = DynaAccessibilityOverlayService.getActiveInstance();
        boolean preferAcc = accService != null;
        WindowManager targetWm = preferAcc
                ? (WindowManager) accService.getSystemService(WINDOW_SERVICE)
                : (WindowManager) getSystemService(WINDOW_SERVICE);
        if (targetWm == null) {
            targetWm = (WindowManager) getSystemService(WINDOW_SERVICE);
            preferAcc = false;
        }
        if (targetWm == null) {
            return;
        }

        windowManager = targetWm;
        usingAccessibilityOverlay = preferAcc;
        cutoutInfo = CutoutHelper.detectCutout(this, null);
        currentPlacement = CutoutHelper.computePlacement(this, cutoutInfo, prefs);

        Context hostContext = preferAcc ? accService : this;
        Context themedContext = new ContextThemeWrapper(hostContext, R.style.Theme_DynaPulse_Dark);
        islandView = new DynamicIslandView(themedContext, animatorController, this);
        islandView.applyPlacementSpacer(currentPlacement);

        int overlayFlags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            overlayFlags |= WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
        }

        int windowType = preferAcc
                ? WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
                : WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;

        layoutParams = new WindowManager.LayoutParams(
                currentPlacement.compactWidthPx,
                currentPlacement.compactHeightPx + currentPlacement.touchBottomPadPx,
                windowType,
                overlayFlags,
                PixelFormat.TRANSLUCENT
        );
        layoutParams.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        layoutParams.x = currentPlacement.xOffsetPx;
        layoutParams.y = currentPlacement.yOffsetPx;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            layoutParams.setFitInsetsTypes(0);
            layoutParams.setFitInsetsIgnoringVisibility(true);
            layoutParams.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            layoutParams.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }

        try {
            windowManager.addView(islandView, layoutParams);
            overlayAdded = true;
            islandView.post(() -> {
                if (overlayAdded && islandView != null) {
                    cutoutInfo = CutoutHelper.detectCutout(this, islandView);
                    updatePlacementGeometry(false);
                }
            });
        } catch (Throwable e) {
            if (preferAcc && PermissionManager.canDrawOverlays(this)) {
                usingAccessibilityOverlay = false;
                islandView = null;
                windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
                if (windowManager != null) {
                    Context fallbackCtx = new ContextThemeWrapper(this, R.style.Theme_DynaPulse_Dark);
                    islandView = new DynamicIslandView(fallbackCtx, animatorController, this);
                    islandView.applyPlacementSpacer(currentPlacement);
                    layoutParams.type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
                    try {
                        windowManager.addView(islandView, layoutParams);
                        overlayAdded = true;
                        return;
                    } catch (Throwable fallbackErr) {
                        e = fallbackErr;
                    }
                }
            }
            overlayAdded = false;
            usingAccessibilityOverlay = false;
            lastStartupError = "Overlay window failed: " + e.getMessage();
        }
    }

    private void updateOverlayVisibility() {
        if (!overlayAdded || islandView == null) return;
        boolean hiddenByFullscreen = isLandscape && prefs.isHideInFullscreen();
        boolean hiddenByLock = isDeviceLocked() && prefs.isHideOnLockscreen();
        islandView.setVisibility((hiddenByFullscreen || hiddenByLock) ? View.GONE : View.VISIBLE);
    }

    private void updatePlacementGeometry(boolean forceRefresh) {
        if (!overlayAdded || islandView == null || layoutParams == null || windowManager == null) {
            return;
        }
        cutoutInfo = CutoutHelper.detectCutout(this, islandView);
        currentPlacement = CutoutHelper.computePlacement(this, cutoutInfo, prefs);
        islandView.applyPlacementSpacer(currentPlacement);

        if (islandView.getExpandLevel() == ExpandLevel.COMPACT) {
            IslandMode mode = islandData.resolveActiveMode(prefs);
            IslandMode secondary = islandData.getSecondaryActivity(mode, prefs);
            boolean hasSec = prefs.isSecondaryPillEnabled() && secondary != null;
            boolean secOnLeft = "left".equals(prefs.getSecondarySide());
            int baseW = (mode == IslandMode.IDLE || mode == IslandMode.SHORTCUTS)
                    ? currentPlacement.compactWidthPx
                    : currentPlacement.compactActiveWidthPx;
            int baseX = (mode == IslandMode.IDLE || mode == IslandMode.SHORTCUTS)
                    ? currentPlacement.xOffsetPx
                    : currentPlacement.compactActiveXOffsetPx;
            int secExtra = hasSec ? CutoutHelper.dpToPx(this, 38) : 0;
            layoutParams.x = secExtra == 0
                    ? baseX
                    : (secOnLeft ? baseX - (secExtra / 2) : baseX + (secExtra / 2));
            layoutParams.width = baseW + secExtra;
            layoutParams.height = currentPlacement.compactHeightPx + currentPlacement.touchBottomPadPx;
            layoutParams.y = currentPlacement.yOffsetPx;
        } else {
            layoutParams.x = currentPlacement.xOffsetPx;
            layoutParams.width = currentPlacement.expandedWidthPx;
            layoutParams.y = currentPlacement.expandedYOffsetPx;
        }
        try {
            windowManager.updateViewLayout(islandView, layoutParams);
        } catch (IllegalArgumentException ignored) {
        }
        if (forceRefresh) {
            refreshIslandUI();
        }
    }

    private void registerSubsystems() {
        if (!receiversRegistered) {
            batteryReceiver = new BatteryBroadcastReceiver(this);
            IntentFilter batteryFilter = new IntentFilter();
            batteryFilter.addAction(Intent.ACTION_BATTERY_CHANGED);
            batteryFilter.addAction(Intent.ACTION_POWER_CONNECTED);
            batteryFilter.addAction(Intent.ACTION_POWER_DISCONNECTED);
            batteryFilter.addAction(Intent.ACTION_BATTERY_LOW);
            Intent stickyBattery = ContextCompat.registerReceiver(
                    this, batteryReceiver, batteryFilter, ContextCompat.RECEIVER_EXPORTED);
            if (stickyBattery != null) {
                batteryReceiver.onReceive(this, stickyBattery);
            }

            volumeReceiver = new VolumeBroadcastReceiver(this);
            IntentFilter volumeFilter = new IntentFilter();
            volumeFilter.addAction(VolumeBroadcastReceiver.ACTION_VOLUME_CHANGED);
            volumeFilter.addAction(AudioManager.RINGER_MODE_CHANGED_ACTION);
            ContextCompat.registerReceiver(
                    this, volumeReceiver, volumeFilter, ContextCompat.RECEIVER_EXPORTED);

            try {
                volumeObserver = new VolumeBroadcastReceiver.VolumeContentObserver(mainHandler, this, this);
                getContentResolver().registerContentObserver(
                        Settings.System.CONTENT_URI, true, volumeObserver);
            } catch (Throwable ignored) {
            }

            screenReceiver = new ScreenStateReceiver(this);
            IntentFilter screenFilter = new IntentFilter();
            screenFilter.addAction(Intent.ACTION_SCREEN_OFF);
            screenFilter.addAction(Intent.ACTION_SCREEN_ON);
            screenFilter.addAction(Intent.ACTION_USER_PRESENT);
            ContextCompat.registerReceiver(
                    this, screenReceiver, screenFilter, ContextCompat.RECEIVER_EXPORTED);

            receiversRegistered = true;
        }

        islandData.ringerMode = VolumeBroadcastReceiver.getRingerMode(this);
        islandData.audioOutputName = VolumeBroadcastReceiver.getActiveOutputName(this);

        mediaController = new MediaSessionController(this, this);
        mediaController.start();

        connectivityMonitor = new ConnectivityMonitor(this, this);
        connectivityMonitor.start();

        systemAlertsMonitor = new SystemAlertsMonitor(this, mainHandler, this);
        systemAlertsMonitor.start();

        NotificationBridge.getInstance().setListener(this);
        TimerStopwatchManager.getInstance().addListener(this);
    }

    private void reloadShortcutsAsync() {
        new Thread(() -> {
            List<AppEntry> entries = AppShortcutManager.getInstance().getFavoriteShortcuts(this, prefs);
            mainHandler.post(() -> {
                cachedFavoriteApps = entries != null ? entries : new ArrayList<>();
                if (islandView != null && overlayAdded && TextUtils.isEmpty(pendingAppSearchQuery)) {
                    islandView.updateShortcuts(cachedFavoriteApps);
                }
            });
        }).start();
    }

    private List<IslandMode> getAvailableActivities() {
        return islandData.getActiveActivities(
                prefs.isVolumeEnabled(),
                prefs.isTimerEnabled(),
                prefs.isChargingEnabled(),
                prefs.isLowBatteryAlertEnabled(),
                prefs.isNotificationsFeatureEnabled(),
                prefs.isMusicEnabled(),
                prefs.isCallsEnabled(),
                prefs.isNavigationEnabled(),
                prefs.isLiveActivitiesEnabled(),
                prefs.isConnectivityEnabled(),
                prefs.isShortcutsEnabled()
        );
    }

    private void refreshIslandUI() {
        if (!overlayAdded || islandView == null || layoutParams == null || windowManager == null) {
            return;
        }
        updateOverlayVisibility();
        IslandMode mode = islandData.resolveActiveMode(prefs);
        IslandMode secondary = islandData.getSecondaryActivity(mode, prefs);
        List<IslandMode> available = getAvailableActivities();
        islandView.render(islandData, mode, secondary, available, prefs, screenOn);

        boolean expanded = islandView.getExpandLevel() == ExpandLevel.EXPANDED;
        boolean hasSec = prefs.isSecondaryPillEnabled() && secondary != null;
        boolean secOnLeft = "left".equals(prefs.getSecondarySide());
        if (mediaController != null) {
            mediaController.setProgressTrackingEnabled(expanded && mode == IslandMode.MUSIC && screenOn);
        }
        islandView.syncWindowDimensions(expanded, windowManager, layoutParams, currentPlacement, mode, hasSec, secOnLeft);
    }

    private long lastExpandToggleMs = 0L;

    private void toggleExpand() {
        if (!overlayAdded || islandView == null) return;
        long now = android.os.SystemClock.elapsedRealtime();
        if (now - lastExpandToggleMs < 180L) {
            return;
        }
        lastExpandToggleMs = now;
        boolean shouldExpand = islandView.getExpandLevel() == ExpandLevel.COMPACT;
        setExpanded(shouldExpand);
    }

    private void setExpanded(boolean expand) {
        if (!overlayAdded || islandView == null || layoutParams == null || windowManager == null) return;
        mainHandler.removeCallbacks(autoCollapseRunnable);
        IslandMode mode = islandData.resolveActiveMode(prefs);
        IslandMode secondary = islandData.getSecondaryActivity(mode, prefs);
        List<IslandMode> available = getAvailableActivities();
        boolean hasSec = prefs.isSecondaryPillEnabled() && secondary != null;
        boolean secOnLeft = "left".equals(prefs.getSecondarySide());
        if (mediaController != null) {
            mediaController.setProgressTrackingEnabled(expand && mode == IslandMode.MUSIC && screenOn);
        }
        if (!expand) {
            mainHandler.removeCallbacks(chargingStatsRunnable);
            onRequestInputFocus(false);
        } else if (islandData.isCharging && screenOn
                && (mode == IslandMode.CHARGING || mode == IslandMode.CHARGING_COMPLETE)) {
            mainHandler.removeCallbacks(chargingStatsRunnable);
            mainHandler.postDelayed(chargingStatsRunnable, 1000L);
        }
        islandView.render(islandData, mode, secondary, available, prefs, screenOn);
        islandView.syncWindowDimensions(expand, windowManager, layoutParams, currentPlacement, mode, hasSec, secOnLeft);
    }

    private void expandBriefly(long durationMs) {
        if (!prefs.isAutoExpandEvents() || !screenOn) return;
        setExpanded(true);
        mainHandler.removeCallbacks(autoCollapseRunnable);
        mainHandler.postDelayed(autoCollapseRunnable, durationMs);
    }

    private void collapseAndRefresh() {
        if (islandView != null && islandView.getExpandLevel() == ExpandLevel.EXPANDED) {
            setExpanded(false);
        }
        refreshIslandUI();
    }

    private boolean isDeviceLocked() {
        KeyguardManager km = (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
        return km != null && km.isKeyguardLocked();
    }

    private void executeGesture(String prefKey, GestureAction fallback) {
        if (prefs.isRequireUnlockForGestures() && isDeviceLocked()) {
            return;
        }
        GestureAction action = prefs.getGestureAction(prefKey, fallback);
        if (action == GestureAction.NONE) return;
        HapticHelper.tap(this);

        switch (action) {
            case TOGGLE_EXPAND:
                toggleExpand();
                break;
            case NEXT_ACTIVITY:
                cycleOrSwitchActivity(1);
                break;
            case PREV_ACTIVITY:
                cycleOrSwitchActivity(-1);
                break;
            case PLAY_PAUSE:
                if (mediaController != null) mediaController.playPause();
                break;
            case NEXT_TRACK:
                if (mediaController != null) mediaController.skipToNext();
                break;
            case PREV_TRACK:
                if (mediaController != null) mediaController.skipToPrevious();
                break;
            case TOGGLE_FLASHLIGHT:
                if (systemAlertsMonitor != null) systemAlertsMonitor.toggleFlashlight();
                break;
            case CYCLE_RINGER:
                onVolumeVibrateToggle();
                break;
            case OPEN_SHORTCUTS:
                onShowShortcutsPanel();
                break;
            case OPEN_APP:
                onOpenMainApp();
                break;
        }
    }

    private void cycleOrSwitchActivity(int delta) {
        mainHandler.removeCallbacks(autoCollapseRunnable);
        if (islandView != null
                && islandView.getCurrentMode() == IslandMode.NOTIFICATION
                && islandData.notificationQueue.size() > 1) {
            islandData.cycleNotification(delta);
        } else {
            islandData.cycleActivity(delta, prefs);
        }
        refreshIslandUI();
    }

    // --- DynamicIslandView.ActionCallback ---

    @Override
    public void onIslandSingleTap() {
        executeGesture(DynaPrefs.KEY_GESTURE_TAP, GestureAction.TOGGLE_EXPAND);
    }

    @Override
    public void onIslandDoubleTap() {
        executeGesture(DynaPrefs.KEY_GESTURE_DOUBLE_TAP, GestureAction.NONE);
    }

    @Override
    public void onIslandLongPress() {
        GestureAction action = prefs.getGestureAction(
                DynaPrefs.KEY_GESTURE_LONG_PRESS, GestureAction.OPEN_SHORTCUTS);
        if (action == GestureAction.OPEN_SHORTCUTS) {
            HapticHelper.alert(this);
            if (islandView != null) {
                mainHandler.removeCallbacks(autoCollapseRunnable);
                islandView.setContextBarVisible(!islandView.isContextBarVisible());
                if (islandView.getExpandLevel() == ExpandLevel.COMPACT) {
                    islandView.setContextBarVisible(true);
                    setExpanded(true);
                }
                refreshIslandUI();
            }
        } else {
            executeGesture(DynaPrefs.KEY_GESTURE_LONG_PRESS, GestureAction.OPEN_SHORTCUTS);
        }
    }

    @Override
    public void onSwipeLeft() {
        executeGesture(DynaPrefs.KEY_GESTURE_SWIPE_LEFT, GestureAction.NEXT_ACTIVITY);
    }

    @Override
    public void onSwipeRight() {
        executeGesture(DynaPrefs.KEY_GESTURE_SWIPE_RIGHT, GestureAction.PREV_ACTIVITY);
    }

    @Override
    public void onSwipeDown() {
        if (islandView != null && islandView.getExpandLevel() == ExpandLevel.EXPANDED) {
            HapticHelper.tap(this);
            setExpanded(false);
        } else {
            executeGesture(DynaPrefs.KEY_GESTURE_SWIPE_DOWN, GestureAction.TOGGLE_EXPAND);
        }
    }

    @Override
    public void onOutsideTapped() {
        setExpanded(false);
    }

    @Override
    public void onSecondaryPillTapped(IslandMode secondaryMode) {
        HapticHelper.tap(this);
        islandData.manualPinnedMode = secondaryMode;
        setExpanded(true);
        refreshIslandUI();
    }

    // --- Music ---

    @Override
    public void onMusicPlayPause() {
        HapticHelper.tap(this);
        if (mediaController != null) mediaController.playPause();
    }

    @Override
    public void onMusicNext() {
        HapticHelper.tap(this);
        if (mediaController != null) mediaController.skipToNext();
    }

    @Override
    public void onMusicPrev() {
        HapticHelper.tap(this);
        if (mediaController != null) mediaController.skipToPrevious();
    }

    @Override
    public void onMusicSeek(long positionMs) {
        if (mediaController != null) mediaController.seekTo(positionMs);
    }

    @Override
    public void onMusicOpenApp() {
        HapticHelper.tap(this);
        setExpanded(false);
        if (mediaController != null) mediaController.openMediaApp();
    }

    // --- Calls ---

    @Override
    public void onCallPrimaryAction(IslandNotificationData callData) {
        HapticHelper.tap(this);
        setExpanded(false);
        PendingIntent target = callData.primaryActionIntent != null
                ? callData.primaryActionIntent
                : callData.contentIntent;
        if (target != null) {
            try {
                target.send();
            } catch (PendingIntent.CanceledException ignored) {
            }
        }
    }

    @Override
    public void onCallSecondaryAction(IslandNotificationData callData) {
        HapticHelper.tap(this);
        setExpanded(false);
        PendingIntent target = callData.secondaryActionIntent != null
                ? callData.secondaryActionIntent
                : callData.contentIntent;
        if (target != null) {
            try {
                target.send();
            } catch (PendingIntent.CanceledException ignored) {
            }
        }
    }

    // --- Notifications & Live Activities ---

    @Override
    public void onNotificationOpen(IslandNotificationData data) {
        HapticHelper.tap(this);
        setExpanded(false);
        if (data != null && data.contentIntent != null) {
            try {
                data.contentIntent.send();
            } catch (PendingIntent.CanceledException ignored) {
            }
        }
        if (data != null && data.category == Category.GENERAL) {
            islandData.transientNotificationActive = false;
            islandData.removeNotificationByKey(data.key);
            refreshIslandUI();
        }
    }

    @Override
    public void onNotificationDismiss(IslandNotificationData data) {
        HapticHelper.tap(this);
        if (data != null) {
            suppressedKeys.remove(data.key);
            NotificationBridge.getInstance().dismissNotification(data.key);
            islandData.removeNotificationByKey(data.key);
        }
        islandData.transientNotificationActive = false;
        collapseAndRefresh();
    }

    @Override
    public void onNotificationReply(IslandNotificationData data, String replyText) {
        HapticHelper.tap(this);
        if (data == null || TextUtils.isEmpty(replyText)) return;
        boolean sent = NotificationBridge.getInstance().sendInlineReply(this, data, replyText);
        if (sent) {
            suppressedKeys.remove(data.key);
            islandData.removeNotificationByKey(data.key);
            islandData.transientNotificationActive = false;
            collapseAndRefresh();
        }
    }

    @Override
    public void onNotificationMarkRead(IslandNotificationData data) {
        HapticHelper.tap(this);
        if (data == null) return;
        boolean marked = NotificationBridge.getInstance().triggerMarkRead(data);
        if (!marked) {
            NotificationBridge.getInstance().dismissNotification(data.key);
        }
        suppressedKeys.remove(data.key);
        islandData.removeNotificationByKey(data.key);
        islandData.transientNotificationActive = false;
        collapseAndRefresh();
    }

    @Override
    public void onRequestInputFocus(boolean focusable) {
        if (!overlayAdded || islandView == null || layoutParams == null || windowManager == null) {
            return;
        }
        if (focusable) {
            mainHandler.removeCallbacks(autoCollapseRunnable);
            layoutParams.flags &= ~WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
        } else {
            layoutParams.flags |= WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
        }
        try {
            windowManager.updateViewLayout(islandView, layoutParams);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onSearchAppsQuery(String query) {
        String clean = query != null ? query.trim() : "";
        pendingAppSearchQuery = clean;
        if (islandView == null || !overlayAdded) return;
        if (TextUtils.isEmpty(clean)) {
            islandView.updateShortcuts(cachedFavoriteApps);
            return;
        }
        List<AppEntry> source = cachedAllApps != null ? cachedAllApps : cachedFavoriteApps;
        islandView.updateShortcuts(filterAppsByQuery(source, clean));
        if (cachedAllApps == null && !loadingAllApps) {
            loadingAllApps = true;
            new Thread(() -> {
                List<AppEntry> loaded = AppShortcutManager.getInstance().loadAllLaunchableApps(this, prefs);
                cachedAllApps = loaded != null ? loaded : new ArrayList<>();
                loadingAllApps = false;
                mainHandler.post(() -> {
                    if (islandView != null && overlayAdded && !TextUtils.isEmpty(pendingAppSearchQuery)) {
                        islandView.updateShortcuts(filterAppsByQuery(cachedAllApps, pendingAppSearchQuery));
                    }
                });
            }).start();
        }
    }

    private static List<AppEntry> filterAppsByQuery(List<AppEntry> source, String query) {
        List<AppEntry> out = new ArrayList<>();
        if (source == null) return out;
        String lower = query.toLowerCase(Locale.US);
        for (AppEntry e : source) {
            if (e != null && e.label != null && e.label.toLowerCase(Locale.US).contains(lower)) {
                out.add(e);
            }
        }
        return out;
    }

    @Override
    public void onQuickChecklistChanged(String rawChecklist) {
        prefs.setQuickChecklistRaw(rawChecklist);
    }

    // --- Timer & Stopwatch ---

    @Override
    public void onTimerToggle(boolean isStopwatch) {
        HapticHelper.tap(this);
        if (isStopwatch) {
            TimerStopwatchManager.getInstance().toggleStopwatchPause();
        } else {
            TimerStopwatchManager.getInstance().toggleTimerPause();
        }
    }

    @Override
    public void onTimerReset(boolean isStopwatch) {
        HapticHelper.tap(this);
        islandData.transientTimerDoneActive = false;
        if (isStopwatch) {
            TimerStopwatchManager.getInstance().resetStopwatch();
        } else {
            TimerStopwatchManager.getInstance().resetTimer();
        }
        collapseAndRefresh();
    }

    @Override
    public void onCycleTimer() {
        HapticHelper.tap(this);
        TimerStopwatchManager.getInstance().cycleTimer();
    }

    // --- Volume & Multi-Stream Controls ---

    @Override
    public void onVolumeChangedFromSlider(int streamType, int percent) {
        mainHandler.removeCallbacks(clearVolumeRunnable);
        VolumeBroadcastReceiver.setStreamVolumePercent(this, streamType, percent);
        islandData.volumePercent = percent;
        islandData.volumeMuted = (percent == 0);
        mainHandler.postDelayed(clearVolumeRunnable, 4200L);
    }

    @Override
    public void onVolumeStreamIndexChanged(int streamType, int index) {
        mainHandler.removeCallbacks(clearVolumeRunnable);
        VolumeBroadcastReceiver.setStreamVolumeIndex(this, streamType, index);
        if (streamType == islandData.volumeStreamType) {
            int max = VolumeBroadcastReceiver.getStreamMaxVolume(this, streamType);
            islandData.volumePercent = Math.round((index * 100f) / max);
            islandData.volumeMuted = (index == 0);
        }
        mainHandler.postDelayed(clearVolumeRunnable, 4500L);
    }

    @Override
    public void onVolumeMuteToggle(int streamType) {
        HapticHelper.tap(this);
        int target = islandData.volumeMuted ? 50 : 0;
        onVolumeChangedFromSlider(streamType, target);
        refreshIslandUI();
    }

    @Override
    public void onVolumeVibrateToggle() {
        HapticHelper.tap(this);
        mainHandler.removeCallbacks(clearVolumeRunnable);
        int nextMode = VolumeBroadcastReceiver.cycleRingerMode(this);
        islandData.ringerMode = nextMode;
        mainHandler.postDelayed(clearVolumeRunnable, 4200L);
        refreshIslandUI();
    }

    @Override
    public void onVolumeOutputClicked() {
        HapticHelper.tap(this);
        setExpanded(false);
        try {
            Intent intent = new Intent(Settings.ACTION_SOUND_SETTINGS);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onVolumeStreamsDrawerToggled(boolean open) {
        HapticHelper.tap(this);
        islandData.volumeStreamsDrawerOpen = open;
        mainHandler.removeCallbacks(clearVolumeRunnable);
        mainHandler.removeCallbacks(autoCollapseRunnable);
        mainHandler.postDelayed(clearVolumeRunnable, open ? 8000L : 4000L);
        refreshIslandUI();
    }

    @Override
    public void onToggleFlashlightClicked() {
        HapticHelper.tap(this);
        if (systemAlertsMonitor != null) {
            systemAlertsMonitor.toggleFlashlight();
        }
    }

    // --- Shortcuts & Settings ---

    @Override
    public void onShowShortcutsPanel() {
        HapticHelper.tap(this);
        mainHandler.removeCallbacks(autoCollapseRunnable);
        islandData.manualPinnedMode = IslandMode.SHORTCUTS;
        setExpanded(true);
        refreshIslandUI();
    }

    @Override
    public void onShortcutClicked(AppEntry entry) {
        HapticHelper.tap(this);
        setExpanded(false);
        if (entry != null) {
            AppShortcutManager.getInstance().launchApp(this, entry.packageName);
        }
    }

    @Override
    public void onOpenMainApp() {
        HapticHelper.tap(this);
        setExpanded(false);
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
    }

    // --- System Event Callbacks ---

    @Override
    public void onBatteryUpdated(
            int percent,
            boolean isCharging,
            boolean isFull,
            boolean justPluggedIn,
            boolean justCompletedCharging,
            boolean justLowBattery,
            String sourceLabel,
            boolean isFastCharging,
            float tempCelsius,
            float voltageVolts,
            float currentAmps,
            float watts
    ) {
        boolean wasCharging = islandData.isCharging;
        if (percent >= 0) {
            islandData.batteryPercent = percent;
        }
        islandData.isCharging = isCharging;
        islandData.isBatteryFull = isFull;
        islandData.chargingSourceLabel = sourceLabel;
        islandData.isFastCharging = isFastCharging;
        if (tempCelsius > 0f) {
            islandData.batteryTempCelsius = tempCelsius;
        }
        if (voltageVolts > 0f) {
            islandData.batteryVoltageVolts = voltageVolts;
        }
        islandData.batteryCurrentAmps = currentAmps;
        islandData.batteryWatts = watts;
        if (isCharging) {
            if (islandData.chargingSessionStartMs <= 0L || justPluggedIn) {
                islandData.chargingSessionStartMs = System.currentTimeMillis();
            }
        } else if (!isFull) {
            islandData.chargingSessionStartMs = 0L;
        }

        if (prefs.isChargingEnabled()) {
            if (justPluggedIn) {
                islandData.transientLowBatteryActive = false;
                islandData.transientChargingStoppedActive = false;
                islandData.transientChargingPlugActive = true;
                mainHandler.removeCallbacks(clearChargingTransientRunnable);
                mainHandler.postDelayed(clearChargingTransientRunnable, 4000L);
                refreshIslandUI();
                expandBriefly(3500L);
                return;
            }
            if (wasCharging && !isCharging && prefs.isChargingStoppedAlertEnabled()) {
                islandData.transientChargingPlugActive = false;
                islandData.transientChargingStoppedActive = true;
                mainHandler.removeCallbacks(clearChargingTransientRunnable);
                mainHandler.postDelayed(clearChargingTransientRunnable, 3500L);
                refreshIslandUI();
                return;
            }
            if (justCompletedCharging && prefs.isBatteryFullAlertEnabled()) {
                islandData.transientChargingCompleteActive = true;
                mainHandler.removeCallbacks(clearChargingTransientRunnable);
                mainHandler.postDelayed(clearChargingTransientRunnable, 4800L);
                postAlertNotification(
                        NOTIF_ID_CHARGING_FULL,
                        getString(R.string.charging_complete_title),
                        getString(R.string.charging_complete_body)
                );
                refreshIslandUI();
                expandBriefly(4200L);
                return;
            }
        }
        if (prefs.isLowBatteryAlertEnabled() && justLowBattery) {
            islandData.transientLowBatteryActive = true;
            mainHandler.removeCallbacks(clearChargingTransientRunnable);
            mainHandler.postDelayed(clearChargingTransientRunnable, 4500L);
            refreshIslandUI();
            expandBriefly(3800L);
            return;
        }
        refreshIslandUI();
    }

    @Override
    public void onVolumeChanged(int streamType, int percent, boolean muted) {
        islandData.volumeStreamType = streamType;
        islandData.volumePercent = percent;
        islandData.volumeMuted = muted;
        islandData.audioOutputName = VolumeBroadcastReceiver.getActiveOutputName(this);
        islandData.ringerMode = VolumeBroadcastReceiver.getRingerMode(this);
        if (!prefs.isVolumeEnabled()) return;
        islandData.transientVolumeActive = true;
        mainHandler.removeCallbacks(clearVolumeRunnable);
        mainHandler.postDelayed(clearVolumeRunnable, islandData.volumeStreamsDrawerOpen ? 6000L : 3200L);
        refreshIslandUI();
    }

    @Override
    public void onRingerModeChanged(int ringerMode, String label) {
        islandData.ringerMode = ringerMode;
        if (!prefs.isRingModeAlertEnabled()) {
            refreshIslandUI();
            return;
        }
        onSystemAlert(
                AlertType.DND,
                "Ring",
                label,
                "Audio ringer mode updated",
                ringerMode == AudioManager.RINGER_MODE_NORMAL,
                -1
        );
    }

    @Override
    public void onConnectivityEvent(ConnectivityMonitor.Kind kind, String badge, String title, String detail) {
        if (!prefs.isConnectivityEnabled()) return;
        if (kind == ConnectivityMonitor.Kind.BLUETOOTH && !prefs.isBluetoothAlertEnabled()) return;
        if (kind == ConnectivityMonitor.Kind.WIFI && !prefs.isWifiAlertEnabled()) return;
        if (kind == ConnectivityMonitor.Kind.HOTSPOT && !prefs.isHotspotAlertEnabled()) return;
        if (kind == ConnectivityMonitor.Kind.VPN && !prefs.isVpnAlertEnabled()) return;

        mainHandler.post(() -> {
            islandData.audioOutputName = VolumeBroadcastReceiver.getActiveOutputName(this);
            islandData.connectivityBadge = badge;
            islandData.connectivityTitle = title;
            islandData.connectivityDetail = detail;
            islandData.connectivityIsBluetooth = (kind == ConnectivityMonitor.Kind.BLUETOOTH);
            islandData.transientConnectivityActive = true;
            mainHandler.removeCallbacks(clearConnectivityRunnable);
            mainHandler.postDelayed(clearConnectivityRunnable, 3800L);
            refreshIslandUI();
            expandBriefly(3200L);
        });
    }

    @Override
    public void onSystemAlert(AlertType type, String badge, String title, String detail, boolean activeState, int percentValue) {
        if (type == AlertType.BATTERY_SAVER && !prefs.isBatterySaverAlertEnabled()) return;
        if (type == AlertType.AIRPLANE_MODE && !prefs.isAirplaneAlertEnabled()) return;
        if (type == AlertType.DND && !prefs.isDndAlertEnabled() && !"Ring".equals(badge)) return;
        if (type == AlertType.FLASHLIGHT && !prefs.isFlashlightAlertEnabled()) return;
        if (type == AlertType.BRIGHTNESS && !prefs.isBrightnessAlertEnabled()) return;
        if (type == AlertType.ROTATION && !prefs.isRotationAlertEnabled()) return;
        if (type == AlertType.APP_CHANGE && !prefs.isAppsChangeAlertEnabled()) return;

        mainHandler.post(() -> {
            islandData.systemAlertType = type;
            islandData.systemAlertBadge = badge;
            islandData.systemAlertTitle = title;
            islandData.systemAlertDetail = detail;
            islandData.systemAlertStateOn = activeState;
            islandData.transientSystemAlertActive = true;
            mainHandler.removeCallbacks(clearSystemAlertRunnable);
            mainHandler.postDelayed(clearSystemAlertRunnable, 3600L);
            refreshIslandUI();
        });
    }

    @Override
    public void onScreenOff() {
        screenOn = false;
        mainHandler.removeCallbacks(callDurationRunnable);
        mainHandler.removeCallbacks(chargingStatsRunnable);
        if (islandView != null && islandView.getExpandLevel() == ExpandLevel.EXPANDED) {
            setExpanded(false);
        }
        refreshIslandUI();
    }

    @Override
    public void onScreenOn() {
        screenOn = true;
        if (islandData.activeCall != null && !islandData.activeCall.isIncomingCall) {
            mainHandler.removeCallbacks(callDurationRunnable);
            mainHandler.post(callDurationRunnable);
        }
        refreshIslandUI();
    }

    @Override
    public void onDeviceUnlocked() {
        screenOn = true;
        if (islandData.activeCall != null && !islandData.activeCall.isIncomingCall) {
            mainHandler.removeCallbacks(callDurationRunnable);
            mainHandler.post(callDurationRunnable);
        }
        refreshIslandUI();
    }

    @Override
    public void onMediaStateChanged(
            boolean hasSession,
            boolean isPlaying,
            String title,
            String artist,
            String packageName,
            Bitmap albumArt,
            long positionMs,
            long durationMs,
            boolean canSkipNext,
            boolean canSkipPrev,
            boolean canSeek
    ) {
        islandData.hasActiveMedia = hasSession;
        islandData.isMediaPlaying = isPlaying;
        islandData.mediaTitle = title;
        islandData.mediaArtist = artist;
        islandData.mediaPackageName = packageName;
        islandData.mediaAlbumArt = albumArt;
        islandData.mediaPositionMs = positionMs;
        islandData.mediaDurationMs = durationMs;
        islandData.canSkipNext = canSkipNext;
        islandData.canSkipPrev = canSkipPrev;
        islandData.canSeek = canSeek;
        refreshIslandUI();
    }

    @Override
    public void onMediaProgressUpdated(long positionMs, long durationMs) {
        islandData.mediaPositionMs = positionMs;
        islandData.mediaDurationMs = durationMs;
        if (islandView != null && overlayAdded) {
            islandView.updateMediaProgressOnly(positionMs, durationMs);
        }
    }

    @Override
    public void onNotificationPosted(IslandNotificationData data) {
        if (data == null) return;
        mainHandler.post(() -> {
            if (data.category == Category.CALL) {
                if (!prefs.isCallsEnabled()) return;
                islandData.activeCall = data;
                mainHandler.removeCallbacks(callDurationRunnable);
                if (data.isIncomingCall) {
                    // Keep compact while system incoming-call heads-up UI is visible to avoid overlap
                    if (islandView != null && islandView.getExpandLevel() == ExpandLevel.EXPANDED) {
                        setExpanded(false);
                    }
                    refreshIslandUI();
                } else {
                    refreshIslandUI();
                    mainHandler.postDelayed(callDurationRunnable, 1000L);
                }
                return;
            }
            if (data.category == Category.NAVIGATION) {
                if (!prefs.isNavigationEnabled()) return;
                islandData.activeNavigation = data;
                refreshIslandUI();
                return;
            }
            if (data.category == Category.LIVE_ACTIVITY) {
                if (!prefs.isLiveActivitiesEnabled()) return;
                islandData.activeLiveActivity = data;
                refreshIslandUI();
                return;
            }
            if (!prefs.isNotificationsFeatureEnabled()) return;
            islandData.pushNotification(data);
            islandData.transientNotificationActive = true;
            if (prefs.isSuppressSystemNotifEnabled()
                    && !getPackageName().equals(data.packageName)
                    && !TextUtils.isEmpty(data.key)) {
                suppressedKeys.add(data.key);
                NotificationBridge.getInstance().dismissNotification(data.key);
            }
            mainHandler.removeCallbacks(clearNotificationTransientRunnable);
            mainHandler.postDelayed(clearNotificationTransientRunnable, 4800L);
            refreshIslandUI();
            expandBriefly(4200L);
        });
    }

    @Override
    public void onNotificationRemoved(String key) {
        mainHandler.post(() -> {
            if (suppressedKeys.remove(key)) {
                return;
            }
            if (islandData.removeNotificationByKey(key)) {
                if (islandData.activeCall == null) {
                    mainHandler.removeCallbacks(callDurationRunnable);
                }
                if (islandData.notificationQueue.isEmpty()) {
                    islandData.transientNotificationActive = false;
                }
                collapseAndRefresh();
            }
        });
    }

    @Override
    public void onNotificationListenerConnectedChanged(boolean connected) {
        if (connected && mediaController != null) {
            mainHandler.post(() -> mediaController.refreshSessions());
        }
    }

    @Override
    public void onTimerTick(boolean running, boolean paused, long remainingMs) {
        TimerStopwatchManager tm = TimerStopwatchManager.getInstance();
        islandData.timerRunning = running;
        islandData.timerPaused = paused;
        islandData.timerRemainingMs = remainingMs;
        islandData.activeTimerCount = tm.getActiveTimerCount();
        islandData.focusedTimerLabel = tm.getFocusedTimerLabel();
        if (running || paused) {
            islandData.transientTimerDoneActive = false;
        }
        refreshIslandUI();
    }

    @Override
    public void onTimerFinished() {
        if (!prefs.isTimerEnabled()) return;
        islandData.timerRunning = false;
        islandData.timerPaused = false;
        islandData.timerRemainingMs = 0L;
        islandData.transientTimerDoneActive = true;

        HapticHelper.alert(this);
        postAlertNotification(
                NOTIF_ID_TIMER_DONE,
                getString(R.string.timer_finished_title),
                getString(R.string.timer_finished_body)
        );
        refreshIslandUI();
        if (islandView != null) {
            islandView.flashAlertBorder(R.color.dyna_amber);
        }
        expandBriefly(5000L);

        mainHandler.removeCallbacks(clearTimerDoneRunnable);
        mainHandler.postDelayed(clearTimerDoneRunnable, 6000L);
    }

    @Override
    public void onStopwatchTick(boolean running, boolean paused, long elapsedMs) {
        islandData.stopwatchRunning = running;
        islandData.stopwatchPaused = paused;
        islandData.stopwatchElapsedMs = elapsedMs;
        refreshIslandUI();
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences sharedPreferences, String key) {
        if (DynaPrefs.KEY_ISLAND_ENABLED.equals(key)) {
            if (!prefs.isIslandEnabled()) {
                stopSelf();
            }
            return;
        }
        if (DynaPrefs.KEY_ANIM_SPEED.equals(key) && animatorController != null) {
            animatorController.setSpeedMultiplier(prefs.getAnimSpeedMultiplier());
        }
        if (DynaPrefs.KEY_FAVORITE_APPS.equals(key)) {
            reloadShortcutsAsync();
        }
        updatePlacementGeometry(true);
    }

    // --- Demo Triggers ---

    private void triggerDemoCharging() {
        onBatteryUpdated(
                islandData.batteryPercent > 0 ? islandData.batteryPercent : 75,
                true, false, true, false, false, "AC Fast", true, 31.5f, 3.9f, 2.4f, 9.4f
        );
    }

    private void triggerDemoVolume() {
        int cur = VolumeBroadcastReceiver.getStreamVolumePercent(this, AudioManager.STREAM_MUSIC);
        onVolumeChanged(AudioManager.STREAM_MUSIC, cur >= 0 ? cur : 65, cur == 0);
        expandBriefly(4200L);
    }

    private void triggerDemoNotification() {
        IslandNotificationData sample = new IslandNotificationData(
                "demo_notif_key", getPackageName(), "DynaPulse",
                "Swipe & Tap Preview",
                "Swipe left/right to switch active activities, or swipe down/outside to collapse.",
                null, null, null, false, System.currentTimeMillis(),
                Category.GENERAL, false, 0L, null, null, null, null,
                "", "", NavDirection.STRAIGHT, 0, 0, false, ""
        );
        onNotificationPosted(sample);
    }

    private void triggerDemoCall() {
        IslandNotificationData sampleCall = new IslandNotificationData(
                "demo_call_key", getPackageName(), "Phone", "Call Preview", "Ongoing Call",
                null, null, null, false, System.currentTimeMillis(),
                Category.CALL, false, System.currentTimeMillis() - 8000L,
                "Open", null, "Dismiss", null, "", "", NavDirection.STRAIGHT, 0, 0, false, ""
        );
        islandData.activeCall = sampleCall;
        refreshIslandUI();
        expandBriefly(4200L);
        mainHandler.postDelayed(() -> {
            islandData.removeNotificationByKey("demo_call_key");
            collapseAndRefresh();
        }, 5500L);
    }

    private void triggerDemoNavigation() {
        IslandNotificationData sampleNav = new IslandNotificationData(
                "demo_nav_key", getPackageName(), "Maps", "Turn left onto Church St", "20 m • 7 min",
                null, null, null, false, System.currentTimeMillis(),
                Category.NAVIGATION, false, 0L, null, null, null, null,
                "20 m", "7 min", NavDirection.LEFT, 0, 0, false, ""
        );
        islandData.activeNavigation = sampleNav;
        refreshIslandUI();
        expandBriefly(4200L);
        mainHandler.postDelayed(() -> {
            islandData.removeNotificationByKey("demo_nav_key");
            collapseAndRefresh();
        }, 5500L);
    }

    private void triggerDemoConnectivity() {
        onConnectivityEvent(ConnectivityMonitor.Kind.BLUETOOTH, "Bluetooth", "Wireless Audio", "Device connected");
    }

    private void postAlertNotification(int id, String title, String text) {
        if (!PermissionManager.hasPostNotificationsPermission(this)) return;
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm == null) return;
        Notification n = new NotificationCompat.Builder(this, DynaPulseApplication.CHANNEL_ALERTS)
                .setSmallIcon(R.drawable.ic_bolt)
                .setContentTitle(title)
                .setContentText(text)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build();
        nm.notify(id, n);
    }

    @Override
    public void onDestroy() {
        if (runningInstance == this) {
            runningInstance = null;
        }
        serviceRunning = false;
        mainHandler.removeCallbacksAndMessages(null);

        if (prefs != null) prefs.unregisterListener(this);
        if (animatorController != null) animatorController.cancelAll();
        if (mediaController != null) {
            mediaController.destroy();
            mediaController = null;
        }
        if (connectivityMonitor != null) {
            connectivityMonitor.destroy();
            connectivityMonitor = null;
        }
        if (systemAlertsMonitor != null) {
            systemAlertsMonitor.destroy();
            systemAlertsMonitor = null;
        }
        NotificationBridge.getInstance().setListener(null);
        TimerStopwatchManager.getInstance().removeListener(this);

        if (volumeObserver != null) {
            try {
                getContentResolver().unregisterContentObserver(volumeObserver);
            } catch (Throwable ignored) {
            }
            volumeObserver = null;
        }

        if (receiversRegistered) {
            safeUnregister(batteryReceiver);
            safeUnregister(volumeReceiver);
            safeUnregister(screenReceiver);
            receiversRegistered = false;
        }

        detachOverlayView();

        super.onDestroy();
    }

    private void safeUnregister(android.content.BroadcastReceiver receiver) {
        if (receiver != null) {
            try {
                unregisterReceiver(receiver);
            } catch (IllegalArgumentException ignored) {
            }
        }
    }
}
