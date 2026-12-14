package com.dynapulse.island.ui.island;

import android.graphics.Bitmap;
import android.media.AudioManager;

import com.dynapulse.island.notification.IslandNotificationData;
import com.dynapulse.island.prefs.DynaPrefs;
import com.dynapulse.island.receiver.SystemAlertsMonitor.AlertType;
import com.dynapulse.island.ui.island.IslandState.IslandMode;

import java.util.ArrayList;
import java.util.List;

/**
 * Aggregated live state snapshot supporting prioritized and simultaneous activities,
 * secondary pill selection, multi-notification queues, and system alerts.
 */
public class IslandData {

    // Battery
    public int batteryPercent = 80;
    public boolean isCharging = false;
    public boolean isFastCharging = false;
    public boolean isBatteryFull = false;
    public String chargingSourceLabel = "USB";
    public float batteryTempCelsius = 0f;
    public float batteryVoltageVolts = 0f;
    public float batteryCurrentAmps = 0f;
    public float batteryWatts = 0f;
    public long chargingSessionStartMs = 0L;
    public boolean transientChargingCompleteActive = false;
    public boolean transientChargingPlugActive = false;
    public boolean transientChargingStoppedActive = false;
    public boolean transientLowBatteryActive = false;

    // Music
    public boolean hasActiveMedia = false;
    public boolean isMediaPlaying = false;
    public String mediaTitle = "";
    public String mediaArtist = "";
    public String mediaPackageName = "";
    public Bitmap mediaAlbumArt = null;
    public long mediaPositionMs = 0L;
    public long mediaDurationMs = 0L;
    public boolean canSkipNext = true;
    public boolean canSkipPrev = true;
    public boolean canSeek = false;

    // Calls, Navigation, Live Activities, and Notification Queue
    public IslandNotificationData activeCall = null;
    public IslandNotificationData activeNavigation = null;
    public IslandNotificationData activeLiveActivity = null;
    public final List<IslandNotificationData> notificationQueue = new ArrayList<>();
    public int notificationIndex = 0;
    public boolean transientNotificationActive = false;

    // Connectivity (Bluetooth / Wi-Fi / Hotspot / VPN)
    public boolean transientConnectivityActive = false;
    public String connectivityBadge = "";
    public String connectivityTitle = "";
    public String connectivityDetail = "";
    public boolean connectivityIsBluetooth = false;

    // System Alerts (Flashlight, Airplane, Battery Saver, DND, Brightness, Rotation, Ring Mode, Apps)
    public boolean transientSystemAlertActive = false;
    public AlertType systemAlertType = AlertType.FLASHLIGHT;
    public String systemAlertBadge = "";
    public String systemAlertTitle = "";
    public String systemAlertDetail = "";
    public boolean systemAlertStateOn = false;

    // Timer & Stopwatch
    public boolean timerRunning = false;
    public boolean timerPaused = false;
    public long timerRemainingMs = 0L;
    public int activeTimerCount = 0;
    public String focusedTimerLabel = "Timer";
    public boolean stopwatchRunning = false;
    public boolean stopwatchPaused = false;
    public long stopwatchElapsedMs = 0L;
    public boolean transientTimerDoneActive = false;

    // Volume & Audio Streams
    public int volumeStreamType = AudioManager.STREAM_MUSIC;
    public int volumePercent = 50;
    public boolean volumeMuted = false;
    public boolean transientVolumeActive = false;
    public String audioOutputName = "Phone speaker";
    public int ringerMode = AudioManager.RINGER_MODE_NORMAL;
    public boolean volumeStreamsDrawerOpen = false;

    // Manual swipe-selected activity
    public IslandMode manualPinnedMode = null;

    public IslandNotificationData getCurrentNotification() {
        if (notificationQueue.isEmpty()) return null;
        if (notificationIndex < 0 || notificationIndex >= notificationQueue.size()) {
            notificationIndex = 0;
        }
        return notificationQueue.get(notificationIndex);
    }

    public void pushNotification(IslandNotificationData data) {
        if (data == null) return;
        removeNotificationByKey(data.key);
        notificationQueue.add(0, data);
        if (notificationQueue.size() > 5) {
            notificationQueue.remove(notificationQueue.size() - 1);
        }
        notificationIndex = 0;
    }

    public boolean removeNotificationByKey(String key) {
        if (key == null) return false;
        if (activeCall != null && key.equals(activeCall.key)) {
            activeCall = null;
            return true;
        }
        if (activeNavigation != null && key.equals(activeNavigation.key)) {
            activeNavigation = null;
            return true;
        }
        if (activeLiveActivity != null && key.equals(activeLiveActivity.key)) {
            activeLiveActivity = null;
            return true;
        }
        for (int i = 0; i < notificationQueue.size(); i++) {
            if (key.equals(notificationQueue.get(i).key)) {
                notificationQueue.remove(i);
                if (notificationIndex >= notificationQueue.size()) {
                    notificationIndex = Math.max(0, notificationQueue.size() - 1);
                }
                return true;
            }
        }
        return false;
    }

    public void cycleNotification(int delta) {
        if (notificationQueue.size() <= 1) return;
        int n = notificationQueue.size();
        notificationIndex = ((notificationIndex + delta) % n + n) % n;
    }

    public List<IslandMode> getActiveActivities(
            boolean volumeEnabled,
            boolean timerEnabled,
            boolean chargingEnabled,
            boolean lowBatteryEnabled,
            boolean notificationsEnabled,
            boolean musicEnabled,
            boolean callsEnabled,
            boolean navigationEnabled,
            boolean liveEnabled,
            boolean connectivityEnabled,
            boolean shortcutsEnabled
    ) {
        List<IslandMode> modes = new ArrayList<>();
        if (callsEnabled && activeCall != null) modes.add(IslandMode.CALL);
        if (musicEnabled && hasActiveMedia) modes.add(IslandMode.MUSIC);
        if (navigationEnabled && activeNavigation != null) modes.add(IslandMode.NAVIGATION);
        if (timerEnabled && (timerRunning || timerPaused) && timerRemainingMs > 0) modes.add(IslandMode.TIMER);
        if (timerEnabled && (stopwatchRunning || stopwatchPaused) && stopwatchElapsedMs > 0) modes.add(IslandMode.STOPWATCH);
        if (liveEnabled && activeLiveActivity != null) modes.add(IslandMode.LIVE_ACTIVITY);
        if (chargingEnabled && isCharging) {
            modes.add(isBatteryFull ? IslandMode.CHARGING_COMPLETE : IslandMode.CHARGING);
        }
        if (notificationsEnabled && !notificationQueue.isEmpty()) modes.add(IslandMode.NOTIFICATION);
        if (volumeEnabled && transientVolumeActive) modes.add(IslandMode.VOLUME);
        if (connectivityEnabled && transientConnectivityActive) modes.add(IslandMode.CONNECTIVITY);
        if (transientSystemAlertActive) modes.add(IslandMode.SYSTEM_ALERT);
        if (lowBatteryEnabled && transientLowBatteryActive) modes.add(IslandMode.LOW_BATTERY);
        if (shortcutsEnabled) modes.add(IslandMode.SHORTCUTS);
        return modes;
    }

    public IslandMode getSecondaryActivity(IslandMode primaryMode, DynaPrefs prefs) {
        List<IslandMode> available = getActiveActivities(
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
                false // Don't show Shortcuts as a secondary live bubble
        );
        for (IslandMode m : available) {
            if (m != primaryMode && m != IslandMode.IDLE) {
                return m;
            }
        }
        return null;
    }

    public IslandMode cycleActivity(int delta, DynaPrefs prefs) {
        List<IslandMode> available = getActiveActivities(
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
        if (available.isEmpty()) {
            manualPinnedMode = null;
            return IslandMode.IDLE;
        }
        IslandMode current = resolveActiveMode(prefs);
        int idx = available.indexOf(current);
        if (idx < 0) idx = 0;
        int nextIdx = ((idx + delta) % available.size() + available.size()) % available.size();
        manualPinnedMode = available.get(nextIdx);
        return manualPinnedMode;
    }

    public IslandMode resolveActiveMode(DynaPrefs prefs) {
        return resolveActiveMode(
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

    public IslandMode resolveActiveMode(
            boolean volumeEnabled,
            boolean timerEnabled,
            boolean chargingEnabled,
            boolean lowBatteryEnabled,
            boolean notificationsEnabled,
            boolean musicEnabled,
            boolean callsEnabled,
            boolean navigationEnabled,
            boolean liveEnabled,
            boolean connectivityEnabled,
            boolean shortcutsEnabled
    ) {
        if (volumeEnabled && transientVolumeActive) return IslandMode.VOLUME;
        if (timerEnabled && transientTimerDoneActive) return IslandMode.TIMER_DONE;
        if (callsEnabled && activeCall != null && activeCall.isIncomingCall) return IslandMode.CALL;
        if (transientSystemAlertActive) return IslandMode.SYSTEM_ALERT;
        if (chargingEnabled && (transientChargingCompleteActive || transientChargingStoppedActive)) {
            return transientChargingCompleteActive ? IslandMode.CHARGING_COMPLETE : IslandMode.CHARGING;
        }
        if (lowBatteryEnabled && transientLowBatteryActive) return IslandMode.LOW_BATTERY;
        if (connectivityEnabled && transientConnectivityActive) return IslandMode.CONNECTIVITY;
        if (notificationsEnabled && transientNotificationActive && !notificationQueue.isEmpty()) {
            return IslandMode.NOTIFICATION;
        }
        if (chargingEnabled && transientChargingPlugActive && isCharging) return IslandMode.CHARGING;

        if (manualPinnedMode != null) {
            List<IslandMode> available = getActiveActivities(
                    volumeEnabled, timerEnabled, chargingEnabled, lowBatteryEnabled,
                    notificationsEnabled, musicEnabled, callsEnabled, navigationEnabled,
                    liveEnabled, connectivityEnabled, shortcutsEnabled
            );
            if (available.contains(manualPinnedMode)) {
                return manualPinnedMode;
            }
            manualPinnedMode = null;
        }

        if (callsEnabled && activeCall != null) return IslandMode.CALL;
        if (timerEnabled && (timerRunning || timerPaused) && timerRemainingMs > 0) return IslandMode.TIMER;
        if (navigationEnabled && activeNavigation != null) return IslandMode.NAVIGATION;
        if (musicEnabled && hasActiveMedia && isMediaPlaying) return IslandMode.MUSIC;
        if (timerEnabled && (stopwatchRunning || stopwatchPaused) && stopwatchElapsedMs > 0) return IslandMode.STOPWATCH;
        if (liveEnabled && activeLiveActivity != null) return IslandMode.LIVE_ACTIVITY;
        if (chargingEnabled && isCharging) {
            return isBatteryFull ? IslandMode.CHARGING_COMPLETE : IslandMode.CHARGING;
        }
        if (musicEnabled && hasActiveMedia) return IslandMode.MUSIC;
        if (notificationsEnabled && !notificationQueue.isEmpty()) return IslandMode.NOTIFICATION;

        return IslandMode.IDLE;
    }
}
