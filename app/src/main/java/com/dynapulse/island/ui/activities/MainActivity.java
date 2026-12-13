package com.dynapulse.island.ui.activities;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ViewFlipper;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.dynapulse.island.R;
import com.dynapulse.island.permission.PermissionManager;
import com.dynapulse.island.prefs.DynaPrefs;
import com.dynapulse.island.prefs.GestureAction;
import com.dynapulse.island.service.DynamicIslandService;
import com.dynapulse.island.timer.TimerStopwatchManager;
import com.dynapulse.island.ui.island.CutoutHelper;
import com.dynapulse.island.util.ThemeHelper;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.slider.Slider;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * 4-tab companion dashboard (Home, Island, Behavior, Settings) matching the
 * reference UI
 * with all features unlocked and live WindowManager synchronization.
 */
public class MainActivity extends AppCompatActivity implements TimerStopwatchManager.Listener {

    private DynaPrefs prefs;
    private String appliedTheme;
    private boolean appliedDynamicTheme;
    private boolean updatingUiProgrammatically = false;

    private ViewFlipper tabFlipper;
    private View[] navTabContainers;
    private ImageView[] navTabIcons;
    private TextView[] navTabLabels;

    // Home Tab
    private MaterialSwitch switchMaster;
    private TextView txtStatusTitle;
    private TextView txtCutoutSummary;
    private View cardPermissionBanner;
    private TextView txtMissingPermissionsDetail;
    private TextView txtTimerReadout;
    private View timerActiveControlsRow;
    private MaterialButton btnTimerPauseResume;
    private boolean showingStopwatch = false;

    // Island Tab
    private TextView txtNudgeOffsets;
    private TextView txtIslandWidthVal;
    private TextView txtIslandHeightVal;
    private TextView txtIslandMaxWidthVal;
    private Slider slIslandWidth;
    private Slider slIslandHeight;
    private Slider slIslandMaxWidth;
    private MaterialButtonToggleGroup toggleIslandAlign;
    private TextView txtShapeAlphaVal;
    private Slider slShapeAlpha;
    private TextView txtShapeRadiusVal;
    private Slider slShapeRadius;

    // Behavior Tab
    private TextView valGestureTap;
    private TextView valGestureDoubleTap;
    private TextView valGestureLongPress;
    private TextView valGestureSwipeLeft;
    private TextView valGestureSwipeRight;
    private TextView valGestureSwipeDown;

    // Settings Tab
    private ImageView iconReliability;
    private TextView txtReliabilityStatus;
    private TextView txtReliabilityDetail;
    private MaterialButtonToggleGroup toggleSettingsThemeMode;

    private final ActivityResultLauncher<String> exportBackupLauncher = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("application/json"), uri -> {
                if (uri != null)
                    writeBackupToUri(uri);
            });

    private final ActivityResultLauncher<String[]> importBackupLauncher = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null)
                    readBackupFromUri(uri);
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        prefs = new DynaPrefs(this);
        appliedTheme = prefs.getAppTheme();
        appliedDynamicTheme = prefs.isDynamicThemeEnabled();
        ThemeHelper.applyActivityTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        bindNavigation();
        bindAndWireHomeTab();
        bindAndWireIslandTab();
        bindAndWireBehaviorTab();
        bindAndWireSettingsTab();
        selectTab(0);
    }

    private void bindNavigation() {
        tabFlipper = findViewById(R.id.mainTabFlipper);
        navTabContainers = new View[] {
                findViewById(R.id.navTabHome),
                findViewById(R.id.navTabIsland),
                findViewById(R.id.navTabBehavior),
                findViewById(R.id.navTabSettings)
        };
        navTabIcons = new ImageView[] {
                findViewById(R.id.navIconHome),
                findViewById(R.id.navIconIsland),
                findViewById(R.id.navIconBehavior),
                findViewById(R.id.navIconSettings)
        };
        navTabLabels = new TextView[] {
                findViewById(R.id.navLabelHome),
                findViewById(R.id.navLabelIsland),
                findViewById(R.id.navLabelBehavior),
                findViewById(R.id.navLabelSettings)
        };

        for (int i = 0; i < navTabContainers.length; i++) {
            final int index = i;
            navTabContainers[i].setOnClickListener(v -> selectTab(index));
        }

        findViewById(R.id.fabPreviewIsland)
                .setOnClickListener(v -> sendDemoAction(DynamicIslandService.ACTION_DEMO_EXPAND));
    }

    private void selectTab(int index) {
        tabFlipper.setDisplayedChild(index);
        int activeColor = ContextCompat.getColor(this, R.color.dyna_accent);
        int inactiveColor = ContextCompat.getColor(this, R.color.dark_text_secondary);

        for (int i = 0; i < navTabContainers.length; i++) {
            boolean selected = (i == index);
            navTabContainers[i].setBackgroundResource(selected ? R.drawable.bg_nav_tab_selected : 0);
            navTabIcons[i].setColorFilter(selected ? activeColor : inactiveColor);
            navTabLabels[i].setTextColor(selected ? activeColor : inactiveColor);
        }
    }

    // --- HOME TAB ---

    private void bindAndWireHomeTab() {
        switchMaster = findViewById(R.id.switchMasterIsland);
        txtStatusTitle = findViewById(R.id.txtIslandStatusTitle);
        txtCutoutSummary = findViewById(R.id.txtCutoutSummary);
        cardPermissionBanner = findViewById(R.id.cardPermissionBanner);
        txtMissingPermissionsDetail = findViewById(R.id.txtMissingPermissionsDetail);
        txtTimerReadout = findViewById(R.id.txtTimerReadout);
        timerActiveControlsRow = findViewById(R.id.timerActiveControlsRow);
        btnTimerPauseResume = findViewById(R.id.btnMainTimerPauseResume);

        findViewById(R.id.btnHomePermissions)
                .setOnClickListener(v -> startActivity(new Intent(this, PermissionsActivity.class)));
        findViewById(R.id.btnBannerSetup)
                .setOnClickListener(v -> startActivity(new Intent(this, PermissionsActivity.class)));

        switchMaster.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (updatingUiProgrammatically)
                return;
            if (isChecked) {
                if (!PermissionManager.hasEssentialOverlayPermission(this)) {
                    revertSwitch(false);
                    Toast.makeText(this, "Grant Display Over Other Apps first.", Toast.LENGTH_SHORT).show();
                    startActivity(new Intent(this, PermissionsActivity.class));
                    return;
                }
                prefs.setIslandEnabled(true);
                if (!DynamicIslandService.startSafely(this)) {
                    prefs.setIslandEnabled(false);
                    revertSwitch(false);
                    Toast.makeText(this, "Could not start Dynamic Island service.", Toast.LENGTH_SHORT).show();
                }
            } else {
                prefs.setIslandEnabled(false);
                DynamicIslandService.stopSafely(this);
            }
            refreshStatusUi();
        });

        setupAccordion(R.id.headerBatteryAlerts, R.id.bodyBatteryAlerts, R.id.arrowBatteryAlerts);
        setupAccordion(R.id.headerNetworkAlerts, R.id.bodyNetworkAlerts, R.id.arrowNetworkAlerts);
        setupAccordion(R.id.headerSoundAlerts, R.id.bodySoundAlerts, R.id.arrowSoundAlerts);

        // Alert toggles
        wireSwitch(R.id.swHomeCharging, prefs.isChargingEnabled(), prefs::setChargingEnabled);
        wireSwitch(R.id.swHomeChargingStopped, prefs.isChargingStoppedAlertEnabled(),
                prefs::setChargingStoppedAlertEnabled);
        wireSwitch(R.id.swHomeBatteryFull, prefs.isBatteryFullAlertEnabled(), prefs::setBatteryFullAlertEnabled);
        wireSwitch(R.id.swHomeLowBattery, prefs.isLowBatteryAlertEnabled(), prefs::setLowBatteryAlertEnabled);
        wireSwitch(R.id.swHomeBatterySaver, prefs.isBatterySaverAlertEnabled(), prefs::setBatterySaverAlertEnabled);

        wireSwitch(R.id.swHomeWifi, prefs.isWifiAlertEnabled(), prefs::setWifiAlertEnabled);
        wireSwitch(R.id.swHomeBluetooth, prefs.isBluetoothAlertEnabled(), prefs::setBluetoothAlertEnabled);
        wireSwitch(R.id.swHomeAirplane, prefs.isAirplaneAlertEnabled(), prefs::setAirplaneAlertEnabled);
        wireSwitch(R.id.swHomeHotspot, prefs.isHotspotAlertEnabled(), prefs::setHotspotAlertEnabled);
        wireSwitch(R.id.swHomeVpn, prefs.isVpnAlertEnabled(), prefs::setVpnAlertEnabled);

        wireSwitch(R.id.swHomeVolume, prefs.isVolumeEnabled(), prefs::setVolumeEnabled);
        wireSwitch(R.id.swHomeRingMode, prefs.isRingModeAlertEnabled(), prefs::setRingModeAlertEnabled);
        wireSwitch(R.id.swHomeDnd, prefs.isDndAlertEnabled(), prefs::setDndAlertEnabled);
        wireSwitch(R.id.swHomeFlashlight, prefs.isFlashlightAlertEnabled(), prefs::setFlashlightAlertEnabled);
        wireSwitch(R.id.swHomeBrightness, prefs.isBrightnessAlertEnabled(), prefs::setBrightnessAlertEnabled);
        wireSwitch(R.id.swHomeRotation, prefs.isRotationAlertEnabled(), prefs::setRotationAlertEnabled);
        wireSwitch(R.id.swHomeAppsChange, prefs.isAppsChangeAlertEnabled(), prefs::setAppsChangeAlertEnabled);

        wireSwitch(R.id.swHomeMusic, prefs.isMusicEnabled(), prefs::setMusicEnabled);
        wireSwitch(R.id.swHomeCalls, prefs.isCallsEnabled(), prefs::setCallsEnabled);
        wireSwitch(R.id.swHomeNavigation, prefs.isNavigationEnabled(), prefs::setNavigationEnabled);
        wireSwitch(R.id.swHomeLiveUpdates, prefs.isLiveActivitiesEnabled(), prefs::setLiveActivitiesEnabled);
        wireSwitch(R.id.swHomeNotifications, prefs.isNotificationsFeatureEnabled(),
                prefs::setNotificationsFeatureEnabled);
        wireSwitch(R.id.swHomeShortcuts, prefs.isShortcutsEnabled(), prefs::setShortcutsEnabled);

        // Demos
        findViewById(R.id.btnDemoExpand)
                .setOnClickListener(v -> sendDemoAction(DynamicIslandService.ACTION_DEMO_EXPAND));
        findViewById(R.id.btnDemoCharging)
                .setOnClickListener(v -> sendDemoAction(DynamicIslandService.ACTION_DEMO_CHARGING));
        findViewById(R.id.btnDemoVolume)
                .setOnClickListener(v -> sendDemoAction(DynamicIslandService.ACTION_DEMO_VOLUME));
        findViewById(R.id.btnDemoNotif).setOnClickListener(v -> sendDemoAction(DynamicIslandService.ACTION_DEMO_NOTIF));
        findViewById(R.id.btnDemoCall).setOnClickListener(v -> sendDemoAction(DynamicIslandService.ACTION_DEMO_CALL));
        findViewById(R.id.btnDemoNav).setOnClickListener(v -> sendDemoAction(DynamicIslandService.ACTION_DEMO_NAV));
        findViewById(R.id.btnDemoConnectivity)
                .setOnClickListener(v -> sendDemoAction(DynamicIslandService.ACTION_DEMO_CONNECTIVITY));

        // Timer & Stopwatch
        findViewById(R.id.btnTimer1m).setOnClickListener(v -> startTimerAndEnsureIsland(60_000L, "1m Timer"));
        findViewById(R.id.btnTimer3m).setOnClickListener(v -> startTimerAndEnsureIsland(180_000L, "3m Timer"));
        findViewById(R.id.btnTimer5m).setOnClickListener(v -> startTimerAndEnsureIsland(300_000L, "5m Timer"));
        findViewById(R.id.btnStopwatchStart).setOnClickListener(v -> {
            showingStopwatch = true;
            TimerStopwatchManager.getInstance().resetAllTimers();
            TimerStopwatchManager.getInstance().startStopwatch();
        });
        btnTimerPauseResume.setOnClickListener(v -> {
            TimerStopwatchManager tm = TimerStopwatchManager.getInstance();
            if (showingStopwatch)
                tm.toggleStopwatchPause();
            else
                tm.toggleTimerPause();
        });
        findViewById(R.id.btnMainTimerReset).setOnClickListener(v -> {
            TimerStopwatchManager tm = TimerStopwatchManager.getInstance();
            if (showingStopwatch) {
                tm.resetStopwatch();
                showingStopwatch = false;
            } else {
                tm.resetTimer();
            }
        });
    }

    // --- ISLAND TAB ---

    private void bindAndWireIslandTab() {
        setupAccordion(R.id.headerIslandGeometry, R.id.bodyIslandGeometry, R.id.arrowIslandGeometry);
        setupAccordion(R.id.headerIslandShape, R.id.bodyIslandShape, R.id.arrowIslandShape);

        txtNudgeOffsets = findViewById(R.id.txtNudgeOffsets);
        txtIslandWidthVal = findViewById(R.id.txtIslandWidthVal);
        txtIslandHeightVal = findViewById(R.id.txtIslandHeightVal);
        txtIslandMaxWidthVal = findViewById(R.id.txtIslandMaxWidthVal);
        slIslandWidth = findViewById(R.id.slIslandWidth);
        slIslandHeight = findViewById(R.id.slIslandHeight);
        slIslandMaxWidth = findViewById(R.id.slIslandMaxWidth);
        toggleIslandAlign = findViewById(R.id.toggleIslandAlign);

        txtShapeAlphaVal = findViewById(R.id.txtShapeAlphaVal);
        slShapeAlpha = findViewById(R.id.slShapeAlpha);
        txtShapeRadiusVal = findViewById(R.id.txtShapeRadiusVal);
        slShapeRadius = findViewById(R.id.slShapeRadius);

        findViewById(R.id.btnNudgeLeft).setOnClickListener(v -> nudge(-1, 0));
        findViewById(R.id.btnNudgeRight).setOnClickListener(v -> nudge(1, 0));
        findViewById(R.id.btnNudgeUp).setOnClickListener(v -> nudge(0, -1));
        findViewById(R.id.btnNudgeDown).setOnClickListener(v -> nudge(0, 1));
        findViewById(R.id.btnNudgeReset).setOnClickListener(v -> {
            CutoutHelper.CutoutInfo info = CutoutHelper.detectCutout(this, getWindow().getDecorView());
            prefs.resetGeometryToDefaults(CutoutHelper.getRecommendedDefaultYDp(this, info));
            refreshIslandTabValues();
            Toast.makeText(this, "Reset to camera cutout defaults.", Toast.LENGTH_SHORT).show();
        });

        slIslandWidth.addOnChangeListener((s, value, fromUser) -> {
            int val = Math.round(value);
            txtIslandWidthVal.setText("Collapsed Width: " + val + " dp");
            if (fromUser)
                prefs.setPillWidthDp(val);
        });
        slIslandHeight.addOnChangeListener((s, value, fromUser) -> {
            int val = Math.round(value);
            txtIslandHeightVal.setText("Collapsed Height: " + val + " dp");
            if (fromUser)
                prefs.setPillHeightDp(val);
        });
        slIslandMaxWidth.addOnChangeListener((s, value, fromUser) -> {
            int val = Math.round(value);
            txtIslandMaxWidthVal.setText("Expanded Width: " + val + " dp");
            if (fromUser)
                prefs.setExpandedWidthDp(val);
        });
        toggleIslandAlign.addOnButtonCheckedListener((g, checkedId, isChecked) -> {
            if (updatingUiProgrammatically || !isChecked)
                return;
            prefs.setCutoutAlignMode(checkedId == R.id.btnTabAlignBelow
                    ? DynaPrefs.ALIGN_BELOW_CUTOUT
                    : DynaPrefs.ALIGN_CUTOUT_WRAP);
        });

        slShapeAlpha.addOnChangeListener((s, value, fromUser) -> {
            int val = Math.round(value);
            txtShapeAlphaVal.setText("Background Alpha: " + val + "%");
            if (fromUser)
                prefs.setBgAlphaPct(val);
        });
        slShapeRadius.addOnChangeListener((s, value, fromUser) -> {
            int val = Math.round(value);
            txtShapeRadiusVal.setText("Corner Radius: " + val + " dp");
            if (fromUser)
                prefs.setCornerRadiusDp(val);
        });

        wireSwitch(R.id.swShapeBevel, prefs.isBevelEnabled(), prefs::setBevelEnabled);
        wireSwitch(R.id.swSecondaryPill, prefs.isSecondaryPillEnabled(), prefs::setSecondaryPillEnabled);
        wireSwitch(R.id.swProgressRing, prefs.isProgressRingEnabled(), prefs::setProgressRingEnabled);
        wireSwitch(R.id.swHideEmpty, prefs.isHideWhenEmpty(), prefs::setHideWhenEmpty);
        wireSwitch(R.id.swHideFullscreen, prefs.isHideInFullscreen(), prefs::setHideInFullscreen);
        wireSwitch(R.id.swHideLockscreen, prefs.isHideOnLockscreen(), prefs::setHideOnLockscreen);

        findViewById(R.id.btnOpenFullCustomize)
                .setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        findViewById(R.id.cardAppShortcuts)
                .setOnClickListener(v -> startActivity(new Intent(this, AppShortcutsActivity.class)));

        refreshIslandTabValues();
    }

    private void nudge(int dx, int dy) {
        prefs.setOffsetXDp(prefs.getOffsetXDp() + dx);
        prefs.setOffsetYDp(prefs.getOffsetYDp() + dy);
        refreshIslandTabValues();
    }

    private void refreshIslandTabValues() {
        updatingUiProgrammatically = true;
        txtNudgeOffsets
                .setText("Offset X: " + prefs.getOffsetXDp() + " dp  •  Offset Y: " + prefs.getOffsetYDp() + " dp");
        int w = prefs.getPillWidthDp();
        int h = prefs.getPillHeightDp();
        int ew = prefs.getExpandedWidthDp();
        ThemeHelper.setSliderValueSafe(slIslandWidth, w);
        ThemeHelper.setSliderValueSafe(slIslandHeight, h);
        ThemeHelper.setSliderValueSafe(slIslandMaxWidth, ew);
        txtIslandWidthVal.setText("Collapsed Width: " + w + " dp");
        txtIslandHeightVal.setText("Collapsed Height: " + h + " dp");
        txtIslandMaxWidthVal.setText("Expanded Width: " + ew + " dp");
        toggleIslandAlign.check(DynaPrefs.ALIGN_BELOW_CUTOUT.equals(prefs.getCutoutAlignMode())
                ? R.id.btnTabAlignBelow
                : R.id.btnTabAlignWrap);

        int alpha = prefs.getBgAlphaPct();
        int rad = prefs.getCornerRadiusDp();
        ThemeHelper.setSliderValueSafe(slShapeAlpha, alpha);
        ThemeHelper.setSliderValueSafe(slShapeRadius, rad);
        txtShapeAlphaVal.setText("Background Alpha: " + alpha + "%");
        txtShapeRadiusVal.setText("Corner Radius: " + rad + " dp");
        updatingUiProgrammatically = false;
    }

    // --- BEHAVIOR TAB ---

    private void bindAndWireBehaviorTab() {
        valGestureTap = findViewById(R.id.valGestureTap);
        valGestureDoubleTap = findViewById(R.id.valGestureDoubleTap);
        valGestureLongPress = findViewById(R.id.valGestureLongPress);
        valGestureSwipeLeft = findViewById(R.id.valGestureSwipeLeft);
        valGestureSwipeRight = findViewById(R.id.valGestureSwipeRight);
        valGestureSwipeDown = findViewById(R.id.valGestureSwipeDown);

        findViewById(R.id.rowGestureTap).setOnClickListener(
                v -> pickGestureAction("Tap", DynaPrefs.KEY_GESTURE_TAP, GestureAction.TOGGLE_EXPAND));
        findViewById(R.id.rowGestureDoubleTap).setOnClickListener(
                v -> pickGestureAction("Double tap", DynaPrefs.KEY_GESTURE_DOUBLE_TAP, GestureAction.NONE));
        findViewById(R.id.rowGestureLongPress).setOnClickListener(
                v -> pickGestureAction("Long press", DynaPrefs.KEY_GESTURE_LONG_PRESS, GestureAction.OPEN_SHORTCUTS));
        findViewById(R.id.rowGestureSwipeLeft).setOnClickListener(
                v -> pickGestureAction("Swipe left", DynaPrefs.KEY_GESTURE_SWIPE_LEFT, GestureAction.NEXT_ACTIVITY));
        findViewById(R.id.rowGestureSwipeRight).setOnClickListener(
                v -> pickGestureAction("Swipe right", DynaPrefs.KEY_GESTURE_SWIPE_RIGHT, GestureAction.PREV_ACTIVITY));
        findViewById(R.id.rowGestureSwipeDown).setOnClickListener(
                v -> pickGestureAction("Swipe down", DynaPrefs.KEY_GESTURE_SWIPE_DOWN, GestureAction.TOGGLE_EXPAND));

        findViewById(R.id.btnResetGestures).setOnClickListener(v -> {
            prefs.resetGesturesToDefaults();
            refreshGestureLabels();
            Toast.makeText(this, "Gestures reset to defaults.", Toast.LENGTH_SHORT).show();
        });

        wireSwitch(R.id.swBehaviorHaptic, prefs.isHapticEnabled(), prefs::setHapticEnabled);
        wireSwitch(R.id.swBehaviorRequireUnlock, prefs.isRequireUnlockForGestures(),
                prefs::setRequireUnlockForGestures);
        wireSwitch(R.id.swBehaviorAutoExpand, prefs.isAutoExpandEvents(), prefs::setAutoExpandEvents);
        wireSwitch(R.id.swBehaviorHideSensitive, prefs.isHideSensitiveOnLockEnabled(),
                prefs::setHideSensitiveOnLockEnabled);

        refreshGestureLabels();
    }

    private void pickGestureAction(String title, String prefKey, GestureAction fallback) {
        GestureAction[] all = GestureAction.values();
        String[] labels = new String[all.length];
        GestureAction current = prefs.getGestureAction(prefKey, fallback);
        int checked = 0;
        for (int i = 0; i < all.length; i++) {
            labels[i] = all[i].label;
            if (all[i] == current)
                checked = i;
        }
        new AlertDialog.Builder(this)
                .setTitle(title + " action")
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    prefs.setGestureAction(prefKey, all[which]);
                    refreshGestureLabels();
                    dialog.dismiss();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void refreshGestureLabels() {
        valGestureTap.setText(prefs.getGestureAction(DynaPrefs.KEY_GESTURE_TAP, GestureAction.TOGGLE_EXPAND).label);
        valGestureDoubleTap.setText(prefs.getGestureAction(DynaPrefs.KEY_GESTURE_DOUBLE_TAP, GestureAction.NONE).label);
        valGestureLongPress
                .setText(prefs.getGestureAction(DynaPrefs.KEY_GESTURE_LONG_PRESS, GestureAction.OPEN_SHORTCUTS).label);
        valGestureSwipeLeft
                .setText(prefs.getGestureAction(DynaPrefs.KEY_GESTURE_SWIPE_LEFT, GestureAction.NEXT_ACTIVITY).label);
        valGestureSwipeRight
                .setText(prefs.getGestureAction(DynaPrefs.KEY_GESTURE_SWIPE_RIGHT, GestureAction.PREV_ACTIVITY).label);
        valGestureSwipeDown
                .setText(prefs.getGestureAction(DynaPrefs.KEY_GESTURE_SWIPE_DOWN, GestureAction.TOGGLE_EXPAND).label);
    }

    // --- SETTINGS TAB ---

    private void bindAndWireSettingsTab() {
        iconReliability = findViewById(R.id.iconReliability);
        txtReliabilityStatus = findViewById(R.id.txtReliabilityStatus);
        txtReliabilityDetail = findViewById(R.id.txtReliabilityDetail);
        toggleSettingsThemeMode = findViewById(R.id.toggleSettingsThemeMode);

        findViewById(R.id.cardReliabilityCenter)
                .setOnClickListener(v -> startActivity(new Intent(this, PermissionsActivity.class)));

        MaterialSwitch swDyn = findViewById(R.id.swDynamicTheme);
        swDyn.setChecked(prefs.isDynamicThemeEnabled());
        swDyn.setOnCheckedChangeListener((b, c) -> {
            if (c != prefs.isDynamicThemeEnabled()) {
                prefs.setDynamicThemeEnabled(c);
                recreate();
            }
        });

        String t = prefs.getAppTheme();
        if (DynaPrefs.THEME_LIGHT.equals(t))
            toggleSettingsThemeMode.check(R.id.btnModeLight);
        else if (DynaPrefs.THEME_AMOLED.equals(t))
            toggleSettingsThemeMode.check(R.id.btnModeAmoled);
        else if (DynaPrefs.THEME_SYSTEM.equals(t))
            toggleSettingsThemeMode.check(R.id.btnModeSystem);
        else
            toggleSettingsThemeMode.check(R.id.btnModeDark);

        toggleSettingsThemeMode.addOnButtonCheckedListener((g, checkedId, isChecked) -> {
            if (!isChecked)
                return;
            String chosen = DynaPrefs.THEME_DARK;
            if (checkedId == R.id.btnModeLight)
                chosen = DynaPrefs.THEME_LIGHT;
            else if (checkedId == R.id.btnModeAmoled)
                chosen = DynaPrefs.THEME_AMOLED;
            else if (checkedId == R.id.btnModeSystem)
                chosen = DynaPrefs.THEME_SYSTEM;

            if (!chosen.equals(prefs.getAppTheme())) {
                prefs.setAppTheme(chosen);
                ThemeHelper.applyNightMode(this);
                recreate();
            }
        });

        findViewById(R.id.btnBackupExport)
                .setOnClickListener(v -> exportBackupLauncher.launch("dynapulse-backup.json"));
        findViewById(R.id.btnBackupImport).setOnClickListener(
                v -> importBackupLauncher.launch(new String[] { "application/json", "text/plain" }));

        findViewById(R.id.cardSettingsCustomize)
                .setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        findViewById(R.id.cardSettingsWhatsNew).setOnClickListener(v -> showWhatsNewDialog());
        findViewById(R.id.cardPrivacy)
                .setOnClickListener(v -> startActivity(new Intent(this, PrivacyPolicyActivity.class)));
    }

    private void showWhatsNewDialog() {
        new AlertDialog.Builder(this)
                .setTitle("DynaPulse v1.0 • Release Notes")
                .setMessage("• Pure black Apple-inspired Dynamic Island pill around centered camera punch-holes\n"
                        + "• All features unlocked: Secondary mini-pill, progress ring, interactive Music SeekBar, expandable multi-stream Volume card (Media, Ring, Notif, Alarm)\n"
                        + "• System alerts: Battery & Power, Wi-Fi, Bluetooth, Hotspot, VPN, Airplane, Flashlight, Brightness, Rotation, DND, Apps\n"
                        + "• Live Call, Navigation turn-by-turn, Multi-Timer & Stopwatch, and Favorite App Shortcuts\n"
                        + "• Configurable Tap, Double Tap, Long Press & Swipe gestures + JSON Backup/Restore")
                .setPositiveButton("Got it", null)
                .show();
    }

    private void writeBackupToUri(Uri uri) {
        try (OutputStream out = getContentResolver().openOutputStream(uri)) {
            if (out == null)
                return;
            String json = prefs.exportToJson();
            out.write(json.getBytes(StandardCharsets.UTF_8));
            Toast.makeText(this, "Backup exported successfully.", Toast.LENGTH_SHORT).show();
        } catch (Throwable e) {
            Toast.makeText(this, "Export failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void readBackupFromUri(Uri uri) {
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null)
                return;
            BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
            }
            prefs.importFromJson(sb.toString());
            Toast.makeText(this, "Backup restored.", Toast.LENGTH_SHORT).show();
            ThemeHelper.applyNightMode(this);
            recreate();
        } catch (Throwable e) {
            Toast.makeText(this, "Import failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    // --- HELPERS ---

    private interface BoolSetter {
        void set(boolean value);
    }

    private void wireSwitch(int viewId, boolean initial, BoolSetter setter) {
        MaterialSwitch sw = findViewById(viewId);
        if (sw == null)
            return;
        sw.setChecked(initial);
        sw.setOnCheckedChangeListener((b, isChecked) -> {
            if (!updatingUiProgrammatically) {
                setter.set(isChecked);
            }
        });
    }

    private void setupAccordion(int headerId, int bodyId, int arrowId) {
        View header = findViewById(headerId);
        View body = findViewById(bodyId);
        TextView arrow = findViewById(arrowId);
        if (header == null || body == null)
            return;
        header.setOnClickListener(v -> {
            boolean show = body.getVisibility() != View.VISIBLE;
            body.setVisibility(show ? View.VISIBLE : View.GONE);
            if (arrow != null)
                arrow.setText(show ? "⌃" : "⌄");
        });
    }

    private void startTimerAndEnsureIsland(long durationMs, String label) {
        showingStopwatch = false;
        TimerStopwatchManager.getInstance().resetStopwatch();
        TimerStopwatchManager.getInstance().addTimer(durationMs, label);
        if (prefs.isIslandEnabled() && !DynamicIslandService.isRunning() && PermissionManager.canDrawOverlays(this)) {
            DynamicIslandService.startSafely(this);
        }
    }

    private void sendDemoAction(String action) {
        if (!PermissionManager.canDrawOverlays(this)) {
            Toast.makeText(this, "Grant Display Over Other Apps permission to preview.", Toast.LENGTH_SHORT).show();
            startActivity(new Intent(this, PermissionsActivity.class));
            return;
        }
        prefs.setIslandEnabled(true);
        Intent intent = new Intent(this, DynamicIslandService.class);
        intent.setAction(action);
        try {
            ContextCompat.startForegroundService(this, intent);
            refreshStatusUi();
        } catch (Throwable e) {
            Toast.makeText(this, "Enable Dynamic Island first.", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!prefs.getAppTheme().equals(appliedTheme)
                || prefs.isDynamicThemeEnabled() != appliedDynamicTheme) {
            ThemeHelper.applyNightMode(this);
            recreate();
            return;
        }
        TimerStopwatchManager.getInstance().addListener(this);
        updateCutoutBanner();
        syncServiceIfNeeded();
        refreshStatusUi();
        refreshReliabilityCenter();
    }

    @Override
    protected void onPause() {
        TimerStopwatchManager.getInstance().removeListener(this);
        super.onPause();
    }

    private void syncServiceIfNeeded() {
        String err = DynamicIslandService.getLastStartupError();
        if (err != null) {
            Toast.makeText(this, "Dynamic Island stopped: " + err, Toast.LENGTH_LONG).show();
            DynamicIslandService.clearLastStartupError();
        }
        if (prefs.isIslandEnabled() && PermissionManager.hasEssentialOverlayPermission(this)
                && !DynamicIslandService.isRunning()) {
            boolean ok = DynamicIslandService.startSafely(this);
            if (!ok) {
                prefs.setIslandEnabled(false);
            }
        }
    }

    private void updateCutoutBanner() {
        View decor = getWindow().getDecorView();
        decor.post(() -> {
            if (isFinishing() || isDestroyed())
                return;
            CutoutHelper.CutoutInfo info = CutoutHelper.detectCutout(this, decor);
            if (info.hasCutout && info.isCenteredPunchHole) {
                txtCutoutSummary.setText("Centered punch-hole cutout detected");
            } else if (info.hasCutout) {
                txtCutoutSummary.setText("Display cutout detected • Ready");
            } else {
                txtCutoutSummary.setText(R.string.app_tagline);
            }
        });
    }

    private void refreshStatusUi() {
        boolean active = prefs.isIslandEnabled() && PermissionManager.hasEssentialOverlayPermission(this);
        revertSwitch(active);
        txtStatusTitle.setText(active ? "Active" : "Paused");

        List<String> missing = new ArrayList<>();
        if (!PermissionManager.hasEssentialOverlayPermission(this))
            missing.add("Display Over Other Apps");
        if (!PermissionManager.isNotificationListenerEnabled(this))
            missing.add("Notification & Media Access");
        if (!PermissionManager.hasPostNotificationsPermission(this))
            missing.add("Post Notifications");
        if (!PermissionManager.isAccessibilityOverlayEnabled(this))
            missing.add("Full Camera Touch (Accessibility)");

        if (missing.isEmpty()) {
            cardPermissionBanner.setVisibility(View.GONE);
        } else {
            cardPermissionBanner.setVisibility(View.VISIBLE);
            txtMissingPermissionsDetail.setText("Missing: " + android.text.TextUtils.join(", ", missing));
        }
    }

    private void refreshReliabilityCenter() {
        boolean running = DynamicIslandService.isRunning();
        boolean batteryOk = PermissionManager.isIgnoringBatteryOptimizations(this);
        boolean overlayOk = PermissionManager.canDrawOverlays(this);

        if (running && batteryOk && overlayOk) {
            long mins = Math.max(0L, (System.currentTimeMillis() - prefs.getServiceStartTimeMs()) / 60_000L);
            txtReliabilityStatus.setText("Service healthy • uptime " + mins + "m");
            txtReliabilityStatus.setTextColor(ContextCompat.getColor(this, R.color.dyna_emerald));
            iconReliability.setColorFilter(ContextCompat.getColor(this, R.color.dyna_emerald));
            txtReliabilityDetail.setText("Battery optimization unrestricted. Background overlay is stable.");
        } else if (!overlayOk) {
            txtReliabilityStatus.setText("Overlay permission required");
            txtReliabilityStatus.setTextColor(ContextCompat.getColor(this, R.color.dyna_rose));
            iconReliability.setColorFilter(ContextCompat.getColor(this, R.color.dyna_rose));
            txtReliabilityDetail.setText("Tap to grant Display Over Other Apps.");
        } else if (!batteryOk) {
            txtReliabilityStatus.setText("Battery saver is set to Optimized / Restricted");
            txtReliabilityStatus.setTextColor(ContextCompat.getColor(this, R.color.dyna_amber));
            iconReliability.setColorFilter(ContextCompat.getColor(this, R.color.dyna_amber));
            txtReliabilityDetail
                    .setText("On Redmi K50i / HyperOS, tap here to set Battery Saver to 'No restrictions'.");
        } else {
            txtReliabilityStatus.setText("Service idle (paused by user)");
            txtReliabilityStatus.setTextColor(ContextCompat.getColor(this, R.color.dark_text_secondary));
            iconReliability.setColorFilter(ContextCompat.getColor(this, R.color.dyna_accent));
            txtReliabilityDetail.setText("Enable Active on the Home tab to display the floating island.");
        }
    }

    private void revertSwitch(boolean checked) {
        updatingUiProgrammatically = true;
        switchMaster.setChecked(checked);
        updatingUiProgrammatically = false;
    }

    @Override
    public void onTimerTick(boolean running, boolean paused, long remainingMs) {
        if (showingStopwatch && (TimerStopwatchManager.getInstance().isStopwatchRunning()
                || TimerStopwatchManager.getInstance().isStopwatchPaused())) {
            return;
        }
        boolean active = running || paused;
        txtTimerReadout.setText(TimerStopwatchManager.formatDuration(remainingMs));
        timerActiveControlsRow.setVisibility(active ? View.VISIBLE : View.GONE);
        btnTimerPauseResume.setText(running ? R.string.pause : R.string.resume);
    }

    @Override
    public void onTimerFinished() {
        txtTimerReadout.setText("0:00");
        timerActiveControlsRow.setVisibility(View.GONE);
    }

    @Override
    public void onStopwatchTick(boolean running, boolean paused, long elapsedMs) {
        if (!running && !paused && !showingStopwatch)
            return;
        showingStopwatch = running || paused;
        txtTimerReadout.setText(TimerStopwatchManager.formatDuration(elapsedMs));
        timerActiveControlsRow.setVisibility((running || paused) ? View.VISIBLE : View.GONE);
        btnTimerPauseResume.setText(running ? R.string.pause : R.string.resume);
    }
}
