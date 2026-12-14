package com.dynapulse.island.prefs;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.text.TextUtils;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/**
 * Centralized SharedPreferences repository for DynaPulse geometry, shape, animations,
 * typography, secondary pill, alert toggles, gestures, hide rules, appearance, and JSON backup.
 */
public final class DynaPrefs {

    public static final String PREFS_NAME = "dynapulse_prefs";

    public static final String KEY_ISLAND_ENABLED = "island_enabled";
    public static final String KEY_ONBOARDING_COMPLETED = "onboarding_completed";
    public static final String KEY_SERVICE_START_TIME = "service_start_time_ms";

    // Geometry
    public static final String KEY_PILL_WIDTH_DP = "pill_width_dp";
    public static final String KEY_PILL_HEIGHT_DP = "pill_height_dp";
    public static final String KEY_EXPANDED_WIDTH_DP = "expanded_width_dp";
    public static final String KEY_CORNER_RADIUS_DP = "corner_radius_dp";
    public static final String KEY_OFFSET_X_DP = "offset_x_dp";
    public static final String KEY_OFFSET_Y_DP = "offset_y_dp";
    public static final String KEY_CUTOUT_ALIGN_MODE = "cutout_align_mode";
    public static final String KEY_GROW_DIRECTION = "grow_direction";
    public static final String KEY_EXPANDED_RENDER_MODE = "expanded_render_mode";

    // Shape & Style
    public static final String KEY_BG_ALPHA_PCT = "bg_alpha_pct";
    public static final String KEY_BEVEL_ENABLED = "bevel_enabled";
    public static final String KEY_STROKE_WIDTH_TENTHS = "stroke_width_tenths";
    public static final String KEY_STROKE_ALPHA_PCT = "stroke_alpha_pct";
    public static final String KEY_STROKE_COLOR = "stroke_color";
    public static final String KEY_SHADOW_STRENGTH_PCT = "shadow_strength_pct";

    // Animations & Typography
    public static final String KEY_ANIM_SPEED = "anim_speed";
    public static final String KEY_MOTION_STYLE = "motion_style";
    public static final String KEY_TOUCH_LIGHT = "touch_light_enabled";
    public static final String KEY_TEXT_SIZE_PCT = "text_size_pct";
    public static final String KEY_FONT_FAMILY = "font_family";
    public static final String KEY_TEXT_WEIGHT = "text_weight";

    // Secondary Pill & Progress Ring
    public static final String KEY_SECONDARY_PILL = "secondary_pill_enabled";
    public static final String KEY_PROGRESS_RING = "progress_ring_enabled";
    public static final String KEY_PROGRESS_RING_STYLE = "progress_ring_style";
    public static final String KEY_SECONDARY_SEPARATION = "secondary_separation";
    public static final String KEY_SECONDARY_SIDE = "secondary_side";

    // Hide rules
    public static final String KEY_HIDE_WHEN_EMPTY = "hide_when_empty";
    public static final String KEY_HIDE_FULLSCREEN = "hide_in_fullscreen";
    public static final String KEY_HIDE_LOCKSCREEN = "hide_on_lockscreen";
    public static final String KEY_HIDDEN_APPS = "hidden_apps_csv";

    // Gestures
    public static final String KEY_GESTURE_TAP = "gesture_tap";
    public static final String KEY_GESTURE_DOUBLE_TAP = "gesture_double_tap";
    public static final String KEY_GESTURE_LONG_PRESS = "gesture_long_press";
    public static final String KEY_GESTURE_SWIPE_LEFT = "gesture_swipe_left";
    public static final String KEY_GESTURE_SWIPE_RIGHT = "gesture_swipe_right";
    public static final String KEY_GESTURE_SWIPE_DOWN = "gesture_swipe_down";
    public static final String KEY_GESTURE_SWIPE_LEFT_HOLD = "gesture_swipe_left_hold";
    public static final String KEY_GESTURE_SWIPE_RIGHT_HOLD = "gesture_swipe_right_hold";
    public static final String KEY_REQUIRE_UNLOCK_GESTURES = "require_unlock_gestures";

    // Appearance
    public static final String KEY_APP_THEME = "app_theme";
    public static final String KEY_DYNAMIC_THEME = "dynamic_theme_enabled";
    public static final String KEY_ACCENT_PALETTE = "accent_palette";

    // Modules & Alerts
    public static final String KEY_FEATURE_NOTIFICATIONS = "feature_notifications";
    public static final String KEY_NOTIF_PREVIEW_ENABLED = "notif_preview_enabled";
    public static final String KEY_HIDE_SENSITIVE_ON_LOCK = "hide_sensitive_on_lock";
    public static final String KEY_SUPPRESS_SYS_NOTIF = "suppress_sys_notif";
    public static final String KEY_FEATURE_MUSIC = "feature_music";
    public static final String KEY_MUSIC_WAVEFORM_ENABLED = "music_waveform_enabled";
    public static final String KEY_MATCH_COVER_COLOR = "match_cover_color";
    public static final String KEY_MUSIC_GLOW = "music_glow_enabled";
    public static final String KEY_FEATURE_CALLS = "feature_calls";
    public static final String KEY_FEATURE_CHARGING = "feature_charging";
    public static final String KEY_ALERT_CHARGING_STOPPED = "alert_charging_stopped";
    public static final String KEY_ALERT_BATTERY_FULL = "alert_battery_full";
    public static final String KEY_LOW_BATTERY_ALERT = "low_battery_alert";
    public static final String KEY_ALERT_BATTERY_SAVER = "alert_battery_saver";
    public static final String KEY_FEATURE_VOLUME = "feature_volume";
    public static final String KEY_ALERT_RING_MODE = "alert_ring_mode";
    public static final String KEY_ALERT_DND = "alert_dnd";
    public static final String KEY_ALERT_FLASHLIGHT = "alert_flashlight";
    public static final String KEY_ALERT_BRIGHTNESS = "alert_brightness";
    public static final String KEY_ALERT_ROTATION = "alert_rotation";
    public static final String KEY_FEATURE_TIMER = "feature_timer";
    public static final String KEY_FEATURE_NAVIGATION = "feature_navigation";
    public static final String KEY_FEATURE_LIVE_ACTIVITIES = "feature_live_activities";
    public static final String KEY_FEATURE_CONNECTIVITY = "feature_connectivity";
    public static final String KEY_ALERT_WIFI = "alert_wifi";
    public static final String KEY_ALERT_AIRPLANE = "alert_airplane";
    public static final String KEY_ALERT_HOTSPOT = "alert_hotspot";
    public static final String KEY_ALERT_VPN = "alert_vpn";
    public static final String KEY_ALERT_BLUETOOTH = "alert_bluetooth";
    public static final String KEY_ALERT_APPS_CHANGE = "alert_apps_change";
    public static final String KEY_ALERT_SCREENSHOT_REC = "alert_screenshot_rec";
    public static final String KEY_FEATURE_SHORTCUTS = "feature_shortcuts";
    public static final String KEY_FAVORITE_APPS = "favorite_apps_csv";
    public static final String KEY_QUICK_CHECKLIST_ITEMS = "quick_checklist_items";
    public static final String KEY_BARCODE_LABEL = "barcode_pass_label";
    public static final String KEY_BARCODE_VALUE = "barcode_pass_value";

    public static final String KEY_HAPTIC_ENABLED = "haptic_enabled";
    public static final String KEY_AUTO_EXPAND_EVENTS = "auto_expand_events";
    public static final String KEY_AUTO_START_BOOT = "auto_start_boot";

    public static final String ALIGN_CUTOUT_WRAP = "cutout_wrap";
    public static final String ALIGN_BELOW_CUTOUT = "below_cutout";

    public static final String GROW_LEFT = "left";
    public static final String GROW_BOTH = "both";
    public static final String GROW_RIGHT = "right";

    public static final String EXPAND_WRAP_CAMERA = "wrap_camera";
    public static final String EXPAND_SEPARATE_CARD = "separate_card";

    public static final String MOTION_SPRING = "spring";
    public static final String MOTION_EMPHASIZED = "emphasized";
    public static final String MOTION_FLUID = "fluid";

    public static final String THEME_LIGHT = "light";
    public static final String THEME_DARK = "dark";
    public static final String THEME_AMOLED = "amoled";
    public static final String THEME_SYSTEM = "system";

    public static final int DEFAULT_PILL_WIDTH_DP = 84;
    public static final int DEFAULT_PILL_HEIGHT_DP = 36;
    public static final int DEFAULT_EXPANDED_WIDTH_DP = 380;
    public static final int DEFAULT_CORNER_RADIUS_DP = 24;
    public static final int DEFAULT_OFFSET_X_DP = 0;
    public static final int DEFAULT_OFFSET_Y_DP = 8;
    public static final float DEFAULT_ANIM_SPEED = 1.0f;

    private static final String KEY_PREF_SCHEMA = "pref_schema_version";
    private static final int CURRENT_PREF_SCHEMA = 5;

    private final SharedPreferences prefs;

    public DynaPrefs(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        migrateDefaultsIfNeeded();
    }

    private void migrateDefaultsIfNeeded() {
        int schema = prefs.getInt(KEY_PREF_SCHEMA, 0);
        if (schema >= CURRENT_PREF_SCHEMA) {
            return;
        }
        SharedPreferences.Editor editor = prefs.edit();
        if (schema == 0) {
            // Migrate unmodified v1 geometry/secondary defaults so upgrades over existing APK apply fixes cleanly
            int savedW = prefs.getInt(KEY_PILL_WIDTH_DP, -1);
            if (savedW == 104 || savedW == 108) {
                editor.putInt(KEY_PILL_WIDTH_DP, DEFAULT_PILL_WIDTH_DP);
            }
            int savedH = prefs.getInt(KEY_PILL_HEIGHT_DP, -1);
            if (savedH == 32 || savedH == 34) {
                editor.putInt(KEY_PILL_HEIGHT_DP, DEFAULT_PILL_HEIGHT_DP);
            }
            if ("right".equals(prefs.getString(KEY_SECONDARY_SIDE, "right"))) {
                editor.putString(KEY_SECONDARY_SIDE, "left");
            }
        }
        if (schema < 3) {
            // Default to the Shima-inspired Plum/Lavender palette unless the user later enables wallpaper Dynamic Color
            editor.putBoolean(KEY_DYNAMIC_THEME, false);
            if ("indigo".equals(prefs.getString(KEY_ACCENT_PALETTE, "indigo"))) {
                editor.putString(KEY_ACCENT_PALETTE, "plum");
            }
            if ("pop".equals(prefs.getString(KEY_SECONDARY_SEPARATION, "pop"))) {
                editor.putString(KEY_SECONDARY_SEPARATION, "teardrop");
            }
        }
        if (schema < 5) {
            // Default expanded capsule mode & width to cover the entire status bar cleanly around camera cutout
            editor.putString(KEY_EXPANDED_RENDER_MODE, EXPAND_WRAP_CAMERA);
            if (prefs.getInt(KEY_EXPANDED_WIDTH_DP, DEFAULT_EXPANDED_WIDTH_DP) < 376) {
                editor.putInt(KEY_EXPANDED_WIDTH_DP, DEFAULT_EXPANDED_WIDTH_DP);
            }
        }
        editor.putInt(KEY_PREF_SCHEMA, CURRENT_PREF_SCHEMA).apply();
    }

    public SharedPreferences getRaw() {
        return prefs;
    }

    public void registerListener(SharedPreferences.OnSharedPreferenceChangeListener listener) {
        prefs.registerOnSharedPreferenceChangeListener(listener);
    }

    public void unregisterListener(SharedPreferences.OnSharedPreferenceChangeListener listener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener);
    }

    public boolean isIslandEnabled() {
        return prefs.getBoolean(KEY_ISLAND_ENABLED, false);
    }

    public void setIslandEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_ISLAND_ENABLED, enabled).apply();
    }

    public boolean isOnboardingCompleted() {
        return prefs.getBoolean(KEY_ONBOARDING_COMPLETED, false);
    }

    public void setOnboardingCompleted(boolean completed) {
        prefs.edit().putBoolean(KEY_ONBOARDING_COMPLETED, completed).apply();
    }

    public long getServiceStartTimeMs() {
        return prefs.getLong(KEY_SERVICE_START_TIME, 0L);
    }

    public void setServiceStartTimeMs(long ts) {
        prefs.edit().putLong(KEY_SERVICE_START_TIME, ts).apply();
    }

    // Geometry
    public int getPillWidthDp() {
        return clamp(prefs.getInt(KEY_PILL_WIDTH_DP, DEFAULT_PILL_WIDTH_DP), 76, 240);
    }

    public void setPillWidthDp(int widthDp) {
        prefs.edit().putInt(KEY_PILL_WIDTH_DP, clamp(widthDp, 76, 240)).apply();
    }

    public int getPillHeightDp() {
        return clamp(prefs.getInt(KEY_PILL_HEIGHT_DP, DEFAULT_PILL_HEIGHT_DP), 24, 52);
    }

    public void setPillHeightDp(int heightDp) {
        prefs.edit().putInt(KEY_PILL_HEIGHT_DP, clamp(heightDp, 24, 52)).apply();
    }

    public int getExpandedWidthDp() {
        return clamp(prefs.getInt(KEY_EXPANDED_WIDTH_DP, DEFAULT_EXPANDED_WIDTH_DP), 296, 410);
    }

    public void setExpandedWidthDp(int widthDp) {
        prefs.edit().putInt(KEY_EXPANDED_WIDTH_DP, clamp(widthDp, 296, 410)).apply();
    }

    public int getCornerRadiusDp() {
        return clamp(prefs.getInt(KEY_CORNER_RADIUS_DP, DEFAULT_CORNER_RADIUS_DP), 12, 40);
    }

    public void setCornerRadiusDp(int radiusDp) {
        prefs.edit().putInt(KEY_CORNER_RADIUS_DP, clamp(radiusDp, 12, 40)).apply();
    }

    public int getOffsetXDp() {
        return clamp(prefs.getInt(KEY_OFFSET_X_DP, DEFAULT_OFFSET_X_DP), -80, 80);
    }

    public void setOffsetXDp(int offsetXDp) {
        prefs.edit().putInt(KEY_OFFSET_X_DP, clamp(offsetXDp, -80, 80)).apply();
    }

    public int getOffsetYDp() {
        return clamp(prefs.getInt(KEY_OFFSET_Y_DP, DEFAULT_OFFSET_Y_DP), 0, 72);
    }

    public void setOffsetYDp(int offsetYDp) {
        prefs.edit().putInt(KEY_OFFSET_Y_DP, clamp(offsetYDp, 0, 72)).apply();
    }

    public String getCutoutAlignMode() {
        return prefs.getString(KEY_CUTOUT_ALIGN_MODE, ALIGN_CUTOUT_WRAP);
    }

    public void setCutoutAlignMode(String mode) {
        prefs.edit().putString(KEY_CUTOUT_ALIGN_MODE, mode).apply();
    }

    public String getGrowDirection() {
        return prefs.getString(KEY_GROW_DIRECTION, GROW_BOTH);
    }

    public void setGrowDirection(String dir) {
        prefs.edit().putString(KEY_GROW_DIRECTION, dir).apply();
    }

    public String getExpandedRenderMode() {
        return prefs.getString(KEY_EXPANDED_RENDER_MODE, EXPAND_WRAP_CAMERA);
    }

    public void setExpandedRenderMode(String mode) {
        prefs.edit().putString(KEY_EXPANDED_RENDER_MODE, mode).apply();
    }

    // Shape
    public int getBgAlphaPct() {
        return clamp(prefs.getInt(KEY_BG_ALPHA_PCT, 100), 60, 100);
    }

    public void setBgAlphaPct(int pct) {
        prefs.edit().putInt(KEY_BG_ALPHA_PCT, clamp(pct, 60, 100)).apply();
    }

    public boolean isBevelEnabled() {
        return prefs.getBoolean(KEY_BEVEL_ENABLED, false);
    }

    public void setBevelEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_BEVEL_ENABLED, enabled).apply();
    }

    public int getStrokeWidthTenths() {
        return clamp(prefs.getInt(KEY_STROKE_WIDTH_TENTHS, 0), 0, 30);
    }

    public void setStrokeWidthTenths(int tenths) {
        prefs.edit().putInt(KEY_STROKE_WIDTH_TENTHS, clamp(tenths, 0, 30)).apply();
    }

    public int getStrokeAlphaPct() {
        return clamp(prefs.getInt(KEY_STROKE_ALPHA_PCT, 18), 0, 100);
    }

    public void setStrokeAlphaPct(int pct) {
        prefs.edit().putInt(KEY_STROKE_ALPHA_PCT, clamp(pct, 0, 100)).apply();
    }

    public int getStrokeColor() {
        return prefs.getInt(KEY_STROKE_COLOR, Color.WHITE);
    }

    public void setStrokeColor(int color) {
        prefs.edit().putInt(KEY_STROKE_COLOR, color).apply();
    }

    public int getShadowStrengthPct() {
        return clamp(prefs.getInt(KEY_SHADOW_STRENGTH_PCT, 50), 0, 100);
    }

    public void setShadowStrengthPct(int pct) {
        prefs.edit().putInt(KEY_SHADOW_STRENGTH_PCT, clamp(pct, 0, 100)).apply();
    }

    // Animations & Typography
    public float getAnimSpeedMultiplier() {
        float val = prefs.getFloat(KEY_ANIM_SPEED, DEFAULT_ANIM_SPEED);
        if (val < 0.4f) return 0.4f;
        if (val > 1.6f) return 1.6f;
        return val;
    }

    public void setAnimSpeedMultiplier(float multiplier) {
        prefs.edit().putFloat(KEY_ANIM_SPEED, multiplier).apply();
    }

    public String getMotionStyle() {
        return prefs.getString(KEY_MOTION_STYLE, MOTION_SPRING);
    }

    public void setMotionStyle(String style) {
        prefs.edit().putString(KEY_MOTION_STYLE, style).apply();
    }

    public boolean isTouchLightEnabled() {
        return prefs.getBoolean(KEY_TOUCH_LIGHT, true);
    }

    public void setTouchLightEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_TOUCH_LIGHT, enabled).apply();
    }

    public int getTextSizePct() {
        return clamp(prefs.getInt(KEY_TEXT_SIZE_PCT, 100), 85, 125);
    }

    public void setTextSizePct(int pct) {
        prefs.edit().putInt(KEY_TEXT_SIZE_PCT, clamp(pct, 85, 125)).apply();
    }

    public String getFontFamily() {
        return prefs.getString(KEY_FONT_FAMILY, "sans");
    }

    public void setFontFamily(String family) {
        prefs.edit().putString(KEY_FONT_FAMILY, family).apply();
    }

    public String getTextWeight() {
        return prefs.getString(KEY_TEXT_WEIGHT, "medium");
    }

    public void setTextWeight(String weight) {
        prefs.edit().putString(KEY_TEXT_WEIGHT, weight).apply();
    }

    // Secondary pill
    public boolean isSecondaryPillEnabled() {
        return prefs.getBoolean(KEY_SECONDARY_PILL, true);
    }

    public void setSecondaryPillEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_SECONDARY_PILL, enabled).apply();
    }

    public boolean isProgressRingEnabled() {
        return prefs.getBoolean(KEY_PROGRESS_RING, true);
    }

    public void setProgressRingEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_PROGRESS_RING, enabled).apply();
    }

    public int getProgressRingStyle() {
        return clamp(prefs.getInt(KEY_PROGRESS_RING_STYLE, 0), 0, 3);
    }

    public void setProgressRingStyle(int style) {
        prefs.edit().putInt(KEY_PROGRESS_RING_STYLE, clamp(style, 0, 3)).apply();
    }

    public String getSecondarySeparation() {
        return prefs.getString(KEY_SECONDARY_SEPARATION, "teardrop");
    }

    public void setSecondarySeparation(String sep) {
        prefs.edit().putString(KEY_SECONDARY_SEPARATION, sep).apply();
    }

    public String getSecondarySide() {
        return prefs.getString(KEY_SECONDARY_SIDE, "left");
    }

    public void setSecondarySide(String side) {
        prefs.edit().putString(KEY_SECONDARY_SIDE, side).apply();
    }

    // Hide rules
    public boolean isHideWhenEmpty() {
        return prefs.getBoolean(KEY_HIDE_WHEN_EMPTY, false);
    }

    public void setHideWhenEmpty(boolean hide) {
        prefs.edit().putBoolean(KEY_HIDE_WHEN_EMPTY, hide).apply();
    }

    public boolean isHideInFullscreen() {
        return prefs.getBoolean(KEY_HIDE_FULLSCREEN, true);
    }

    public void setHideInFullscreen(boolean hide) {
        prefs.edit().putBoolean(KEY_HIDE_FULLSCREEN, hide).apply();
    }

    public boolean isHideOnLockscreen() {
        return prefs.getBoolean(KEY_HIDE_LOCKSCREEN, false);
    }

    public void setHideOnLockscreen(boolean hide) {
        prefs.edit().putBoolean(KEY_HIDE_LOCKSCREEN, hide).apply();
    }

    public Set<String> getHiddenAppPackages() {
        String raw = prefs.getString(KEY_HIDDEN_APPS, "");
        if (TextUtils.isEmpty(raw)) return new HashSet<>();
        return new HashSet<>(Arrays.asList(raw.split(",")));
    }

    public void setHiddenAppPackages(Set<String> pkgs) {
        if (pkgs == null || pkgs.isEmpty()) {
            prefs.edit().putString(KEY_HIDDEN_APPS, "").apply();
        } else {
            prefs.edit().putString(KEY_HIDDEN_APPS, TextUtils.join(",", pkgs)).apply();
        }
    }

    // Gestures
    public GestureAction getGestureAction(String key, GestureAction fallback) {
        return GestureAction.fromKey(prefs.getString(key, fallback.name()), fallback);
    }

    public void setGestureAction(String key, GestureAction action) {
        prefs.edit().putString(key, action.name()).apply();
    }

    public boolean isRequireUnlockForGestures() {
        return prefs.getBoolean(KEY_REQUIRE_UNLOCK_GESTURES, true);
    }

    public void setRequireUnlockForGestures(boolean require) {
        prefs.edit().putBoolean(KEY_REQUIRE_UNLOCK_GESTURES, require).apply();
    }

    public void resetGesturesToDefaults() {
        prefs.edit()
                .putString(KEY_GESTURE_TAP, GestureAction.TOGGLE_EXPAND.name())
                .putString(KEY_GESTURE_DOUBLE_TAP, GestureAction.NONE.name())
                .putString(KEY_GESTURE_LONG_PRESS, GestureAction.OPEN_SHORTCUTS.name())
                .putString(KEY_GESTURE_SWIPE_LEFT, GestureAction.NEXT_ACTIVITY.name())
                .putString(KEY_GESTURE_SWIPE_RIGHT, GestureAction.PREV_ACTIVITY.name())
                .putString(KEY_GESTURE_SWIPE_DOWN, GestureAction.TOGGLE_EXPAND.name())
                .putString(KEY_GESTURE_SWIPE_LEFT_HOLD, GestureAction.NEXT_TRACK.name())
                .putString(KEY_GESTURE_SWIPE_RIGHT_HOLD, GestureAction.PREV_TRACK.name())
                .apply();
    }

    // Appearance
    public String getAppTheme() {
        return prefs.getString(KEY_APP_THEME, THEME_DARK);
    }

    public void setAppTheme(String theme) {
        prefs.edit().putString(KEY_APP_THEME, theme).apply();
    }

    public boolean isDynamicThemeEnabled() {
        return prefs.getBoolean(KEY_DYNAMIC_THEME, false);
    }

    public void setDynamicThemeEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_DYNAMIC_THEME, enabled).apply();
    }

    public String getAccentPalette() {
        return prefs.getString(KEY_ACCENT_PALETTE, "plum");
    }

    public void setAccentPalette(String palette) {
        prefs.edit().putString(KEY_ACCENT_PALETTE, palette).apply();
    }

    // Module & Alert toggles
    public boolean isNotificationsFeatureEnabled() {
        return prefs.getBoolean(KEY_FEATURE_NOTIFICATIONS, true);
    }

    public void setNotificationsFeatureEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_FEATURE_NOTIFICATIONS, enabled).apply();
    }

    public boolean isNotifPreviewEnabled() {
        return prefs.getBoolean(KEY_NOTIF_PREVIEW_ENABLED, true);
    }

    public void setNotifPreviewEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_NOTIF_PREVIEW_ENABLED, enabled).apply();
    }

    public boolean isHideSensitiveOnLockEnabled() {
        return prefs.getBoolean(KEY_HIDE_SENSITIVE_ON_LOCK, true);
    }

    public void setHideSensitiveOnLockEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_HIDE_SENSITIVE_ON_LOCK, enabled).apply();
    }

    public boolean isSuppressSystemNotifEnabled() {
        return prefs.getBoolean(KEY_SUPPRESS_SYS_NOTIF, false);
    }

    public void setSuppressSystemNotifEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_SUPPRESS_SYS_NOTIF, enabled).apply();
    }

    public boolean isMusicEnabled() {
        return prefs.getBoolean(KEY_FEATURE_MUSIC, true);
    }

    public void setMusicEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_FEATURE_MUSIC, enabled).apply();
    }

    public boolean isMusicWaveformEnabled() {
        return prefs.getBoolean(KEY_MUSIC_WAVEFORM_ENABLED, true);
    }

    public void setMusicWaveformEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_MUSIC_WAVEFORM_ENABLED, enabled).apply();
    }

    public boolean isMatchCoverColorEnabled() {
        return prefs.getBoolean(KEY_MATCH_COVER_COLOR, true);
    }

    public void setMatchCoverColorEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_MATCH_COVER_COLOR, enabled).apply();
    }

    public boolean isMusicGlowEnabled() {
        return prefs.getBoolean(KEY_MUSIC_GLOW, true);
    }

    public void setMusicGlowEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_MUSIC_GLOW, enabled).apply();
    }

    public boolean isCallsEnabled() {
        return prefs.getBoolean(KEY_FEATURE_CALLS, true);
    }

    public void setCallsEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_FEATURE_CALLS, enabled).apply();
    }

    public boolean isChargingEnabled() {
        return prefs.getBoolean(KEY_FEATURE_CHARGING, true);
    }

    public void setChargingEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_FEATURE_CHARGING, enabled).apply();
    }

    public boolean isChargingStoppedAlertEnabled() {
        return prefs.getBoolean(KEY_ALERT_CHARGING_STOPPED, true);
    }

    public void setChargingStoppedAlertEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_ALERT_CHARGING_STOPPED, enabled).apply();
    }

    public boolean isBatteryFullAlertEnabled() {
        return prefs.getBoolean(KEY_ALERT_BATTERY_FULL, true);
    }

    public void setBatteryFullAlertEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_ALERT_BATTERY_FULL, enabled).apply();
    }

    public boolean isLowBatteryAlertEnabled() {
        return prefs.getBoolean(KEY_LOW_BATTERY_ALERT, true);
    }

    public void setLowBatteryAlertEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_LOW_BATTERY_ALERT, enabled).apply();
    }

    public boolean isBatterySaverAlertEnabled() {
        return prefs.getBoolean(KEY_ALERT_BATTERY_SAVER, true);
    }

    public void setBatterySaverAlertEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_ALERT_BATTERY_SAVER, enabled).apply();
    }

    public boolean isVolumeEnabled() {
        return prefs.getBoolean(KEY_FEATURE_VOLUME, true);
    }

    public void setVolumeEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_FEATURE_VOLUME, enabled).apply();
    }

    public boolean isRingModeAlertEnabled() {
        return prefs.getBoolean(KEY_ALERT_RING_MODE, true);
    }

    public void setRingModeAlertEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_ALERT_RING_MODE, enabled).apply();
    }

    public boolean isDndAlertEnabled() {
        return prefs.getBoolean(KEY_ALERT_DND, true);
    }

    public void setDndAlertEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_ALERT_DND, enabled).apply();
    }

    public boolean isFlashlightAlertEnabled() {
        return prefs.getBoolean(KEY_ALERT_FLASHLIGHT, true);
    }

    public void setFlashlightAlertEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_ALERT_FLASHLIGHT, enabled).apply();
    }

    public boolean isBrightnessAlertEnabled() {
        return prefs.getBoolean(KEY_ALERT_BRIGHTNESS, true);
    }

    public void setBrightnessAlertEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_ALERT_BRIGHTNESS, enabled).apply();
    }

    public boolean isRotationAlertEnabled() {
        return prefs.getBoolean(KEY_ALERT_ROTATION, true);
    }

    public void setRotationAlertEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_ALERT_ROTATION, enabled).apply();
    }

    public boolean isTimerEnabled() {
        return prefs.getBoolean(KEY_FEATURE_TIMER, true);
    }

    public void setTimerEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_FEATURE_TIMER, enabled).apply();
    }

    public boolean isNavigationEnabled() {
        return prefs.getBoolean(KEY_FEATURE_NAVIGATION, true);
    }

    public void setNavigationEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_FEATURE_NAVIGATION, enabled).apply();
    }

    public boolean isLiveActivitiesEnabled() {
        return prefs.getBoolean(KEY_FEATURE_LIVE_ACTIVITIES, true);
    }

    public void setLiveActivitiesEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_FEATURE_LIVE_ACTIVITIES, enabled).apply();
    }

    public boolean isConnectivityEnabled() {
        return prefs.getBoolean(KEY_FEATURE_CONNECTIVITY, true);
    }

    public void setConnectivityEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_FEATURE_CONNECTIVITY, enabled).apply();
    }

    public boolean isWifiAlertEnabled() {
        return prefs.getBoolean(KEY_ALERT_WIFI, true);
    }

    public void setWifiAlertEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_ALERT_WIFI, enabled).apply();
    }

    public boolean isAirplaneAlertEnabled() {
        return prefs.getBoolean(KEY_ALERT_AIRPLANE, true);
    }

    public void setAirplaneAlertEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_ALERT_AIRPLANE, enabled).apply();
    }

    public boolean isHotspotAlertEnabled() {
        return prefs.getBoolean(KEY_ALERT_HOTSPOT, true);
    }

    public void setHotspotAlertEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_ALERT_HOTSPOT, enabled).apply();
    }

    public boolean isVpnAlertEnabled() {
        return prefs.getBoolean(KEY_ALERT_VPN, true);
    }

    public void setVpnAlertEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_ALERT_VPN, enabled).apply();
    }

    public boolean isBluetoothAlertEnabled() {
        return prefs.getBoolean(KEY_ALERT_BLUETOOTH, true);
    }

    public void setBluetoothAlertEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_ALERT_BLUETOOTH, enabled).apply();
    }

    public boolean isAppsChangeAlertEnabled() {
        return prefs.getBoolean(KEY_ALERT_APPS_CHANGE, true);
    }

    public void setAppsChangeAlertEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_ALERT_APPS_CHANGE, enabled).apply();
    }

    public boolean isScreenshotRecAlertEnabled() {
        return prefs.getBoolean(KEY_ALERT_SCREENSHOT_REC, true);
    }

    public void setScreenshotRecAlertEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_ALERT_SCREENSHOT_REC, enabled).apply();
    }

    public boolean isShortcutsEnabled() {
        return prefs.getBoolean(KEY_FEATURE_SHORTCUTS, true);
    }

    public void setShortcutsEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_FEATURE_SHORTCUTS, enabled).apply();
    }

    public List<String> getFavoriteAppPackages() {
        String raw = prefs.getString(KEY_FAVORITE_APPS, null);
        if (raw == null) {
            return null;
        }
        if (raw.trim().isEmpty()) {
            return new ArrayList<>();
        }
        return new ArrayList<>(Arrays.asList(raw.split(",")));
    }

    public void setFavoriteAppPackages(List<String> packages) {
        if (packages == null || packages.isEmpty()) {
            prefs.edit().putString(KEY_FAVORITE_APPS, "").apply();
            return;
        }
        prefs.edit().putString(KEY_FAVORITE_APPS, TextUtils.join(",", packages)).apply();
    }

    public String getQuickChecklistRaw() {
        return prefs.getString(KEY_QUICK_CHECKLIST_ITEMS,
                "0:Check messages\n0:Charge phone\n0:Review tasks");
    }

    public void setQuickChecklistRaw(String raw) {
        prefs.edit().putString(KEY_QUICK_CHECKLIST_ITEMS, raw != null ? raw : "").apply();
    }

    public String getBarcodeLabel() {
        return prefs.getString(KEY_BARCODE_LABEL, "Quick Pass");
    }

    public void setBarcodeLabel(String label) {
        prefs.edit().putString(KEY_BARCODE_LABEL, label != null ? label : "Pass").apply();
    }

    public String getBarcodeValue() {
        return prefs.getString(KEY_BARCODE_VALUE, "DYNAPULSE-2026");
    }

    public void setBarcodeValue(String value) {
        prefs.edit().putString(KEY_BARCODE_VALUE, value != null ? value : "DYNAPULSE").apply();
    }

    public boolean isHapticEnabled() {
        return prefs.getBoolean(KEY_HAPTIC_ENABLED, true);
    }

    public void setHapticEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_HAPTIC_ENABLED, enabled).apply();
    }

    public boolean isAutoExpandEvents() {
        return prefs.getBoolean(KEY_AUTO_EXPAND_EVENTS, true);
    }

    public void setAutoExpandEvents(boolean enabled) {
        prefs.edit().putBoolean(KEY_AUTO_EXPAND_EVENTS, enabled).apply();
    }

    public boolean isAutoStartOnBoot() {
        return prefs.getBoolean(KEY_AUTO_START_BOOT, false);
    }

    public void setAutoStartOnBoot(boolean enabled) {
        prefs.edit().putBoolean(KEY_AUTO_START_BOOT, enabled).apply();
    }

    public void resetGeometryToDefaults(int recommendedYDp) {
        prefs.edit()
                .putInt(KEY_PILL_WIDTH_DP, DEFAULT_PILL_WIDTH_DP)
                .putInt(KEY_PILL_HEIGHT_DP, DEFAULT_PILL_HEIGHT_DP)
                .putInt(KEY_EXPANDED_WIDTH_DP, DEFAULT_EXPANDED_WIDTH_DP)
                .putInt(KEY_CORNER_RADIUS_DP, DEFAULT_CORNER_RADIUS_DP)
                .putInt(KEY_OFFSET_X_DP, DEFAULT_OFFSET_X_DP)
                .putInt(KEY_OFFSET_Y_DP, clamp(recommendedYDp, 0, 72))
                .putString(KEY_GROW_DIRECTION, GROW_BOTH)
                .putString(KEY_EXPANDED_RENDER_MODE, EXPAND_WRAP_CAMERA)
                .apply();
    }

    public void resetShapeToDefaults() {
        prefs.edit()
                .putInt(KEY_BG_ALPHA_PCT, 100)
                .putInt(KEY_CORNER_RADIUS_DP, DEFAULT_CORNER_RADIUS_DP)
                .putInt(KEY_SHADOW_STRENGTH_PCT, 50)
                .putBoolean(KEY_BEVEL_ENABLED, false)
                .putInt(KEY_STROKE_WIDTH_TENTHS, 0)
                .putInt(KEY_STROKE_ALPHA_PCT, 18)
                .putInt(KEY_STROKE_COLOR, Color.WHITE)
                .apply();
    }

    public String exportToJson() throws JSONException {
        JSONObject obj = new JSONObject();
        for (String key : prefs.getAll().keySet()) {
            if (KEY_SERVICE_START_TIME.equals(key)) continue;
            Object val = prefs.getAll().get(key);
            obj.put(key, val);
        }
        return obj.toString(2);
    }

    public void importFromJson(String json) throws JSONException {
        JSONObject obj = new JSONObject(json);
        SharedPreferences.Editor editor = prefs.edit();
        Iterator<String> keys = obj.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            Object val = obj.get(key);
            if (val instanceof Boolean) {
                editor.putBoolean(key, (Boolean) val);
            } else if (val instanceof Integer) {
                editor.putInt(key, (Integer) val);
            } else if (val instanceof Double) {
                editor.putFloat(key, ((Double) val).floatValue());
            } else if (val instanceof String) {
                editor.putString(key, (String) val);
            }
        }
        editor.apply();
    }

    public static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
