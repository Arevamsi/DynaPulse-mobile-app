package com.dynapulse.island.ui.activities;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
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
import com.dynapulse.island.ui.island.CircularRingView;
import com.dynapulse.island.ui.island.CutoutHelper;
import com.dynapulse.island.util.ThemeHelper;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.slider.Slider;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 4-tab companion dashboard (Home, Island, Behavior, Settings) matching the Shima Material 3
 * Expressive reference UI with all features unlocked and live WindowManager synchronization.
 */
public class MainActivity extends AppCompatActivity implements TimerStopwatchManager.Listener {

    private DynaPrefs prefs;
    private String appliedTheme;
    private String appliedPalette;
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
    private View rowAttnAccessibility;
    private View rowAttnNotif;
    private View rowAttnBattery;
    private View badgeNotifPermNeeded;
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
    private MaterialButtonToggleGroup toggleExpandedRenderMode;
    private TextView txtBarcodePassSummary;
    private TextView txtShapeAlphaVal;
    private Slider slShapeAlpha;
    private TextView txtShapeRadiusVal;
    private Slider slShapeRadius;
    private MaterialButtonToggleGroup toggleMotionStyle;
    private TextView txtAnimSpeedVal;
    private Slider slIslandAnimSpeed;
    private TextView txtTypographySizeVal;
    private Slider slTypographySize;
    private TextView txtSecondaryPillSummary;
    private TextView txtHideIslandSummary;

    // Behavior Tab
    private TextView txtBehaviorPreviewLabel;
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
        appliedPalette = prefs.getAccentPalette();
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

    private int resolveThemeAttrColor(int attrRes, int fallbackColorRes) {
        TypedValue tv = new TypedValue();
        if (getTheme().resolveAttribute(attrRes, tv, true)) {
            if (tv.resourceId != 0) {
                return ContextCompat.getColor(this, tv.resourceId);
            }
            return tv.data;
        }
        return ContextCompat.getColor(this, fallbackColorRes);
    }

    private void bindNavigation() {
        tabFlipper = findViewById(R.id.mainTabFlipper);
        navTabContainers = new View[]{
                findViewById(R.id.navTabHome),
                findViewById(R.id.navTabIsland),
                findViewById(R.id.navTabBehavior),
                findViewById(R.id.navTabSettings)
        };
        navTabIcons = new ImageView[]{
                findViewById(R.id.navIconHome),
                findViewById(R.id.navIconIsland),
                findViewById(R.id.navIconBehavior),
                findViewById(R.id.navIconSettings)
        };
        navTabLabels = new TextView[]{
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
        int activeTextColor = resolveThemeAttrColor(R.attr.dynaTextPrimary, R.color.dark_text_primary);
        int inactiveColor = resolveThemeAttrColor(R.attr.dynaTextSecondary, R.color.dark_text_secondary);

        for (int i = 0; i < navTabContainers.length; i++) {
            boolean selected = (i == index);
            navTabContainers[i].setBackgroundResource(selected ? R.drawable.bg_nav_tab_selected : 0);
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) navTabContainers[i].getLayoutParams();
            lp.weight = selected ? 1.45f : 0.85f;
            navTabContainers[i].setLayoutParams(lp);
            navTabIcons[i].setColorFilter(selected ? activeTextColor : inactiveColor);
            navTabLabels[i].setVisibility(selected ? View.VISIBLE : View.GONE);
            navTabLabels[i].setTextColor(activeTextColor);
        }
        if (index == 0) {
            refreshStatusUi();
        } else if (index == 1) {
            refreshIslandTabValues();
        } else if (index == 3) {
            refreshReliabilityCenter();
            updateSelectedSwatchHighlight();
        }
    }

    // --- HOME TAB ---

    private void bindAndWireHomeTab() {
        switchMaster = findViewById(R.id.switchMasterIsland);
        txtStatusTitle = findViewById(R.id.txtIslandStatusTitle);
        txtCutoutSummary = findViewById(R.id.txtCutoutSummary);
        cardPermissionBanner = findViewById(R.id.cardPermissionBanner);
        txtMissingPermissionsDetail = findViewById(R.id.txtMissingPermissionsDetail);
        rowAttnAccessibility = findViewById(R.id.rowAttnAccessibility);
        rowAttnNotif = findViewById(R.id.rowAttnNotif);
        rowAttnBattery = findViewById(R.id.rowAttnBattery);
        badgeNotifPermNeeded = findViewById(R.id.badgeNotifPermNeeded);
        txtTimerReadout = findViewById(R.id.txtTimerReadout);
        timerActiveControlsRow = findViewById(R.id.timerActiveControlsRow);
        btnTimerPauseResume = findViewById(R.id.btnMainTimerPauseResume);

        setupAccordion(R.id.headerAttentionBanner, R.id.bodyAttentionItems, R.id.arrowAttentionBanner);

        findViewById(R.id.btnHomePermissions)
                .setOnClickListener(v -> startActivity(new Intent(this, PermissionsActivity.class)));
        findViewById(R.id.btnBannerSetup)
                .setOnClickListener(v -> startActivity(new Intent(this, PermissionsActivity.class)));
        findViewById(R.id.btnAttnNotifAllow)
                .setOnClickListener(v -> startActivity(PermissionManager.getNotificationListenerSettingsIntent()));
        findViewById(R.id.btnAttnBatteryFix)
                .setOnClickListener(v -> startActivity(PermissionManager.getBatteryOptimizationSettingsIntent(this)));

        View tipBanner = findViewById(R.id.cardHomeTipBanner);
        findViewById(R.id.btnDismissTipBanner).setOnClickListener(v -> tipBanner.setVisibility(View.GONE));

        findViewById(R.id.btnAlertsSelectAll).setOnClickListener(v -> enableAllAlerts());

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
        wireSwitch(R.id.swHomeSuppressSysPopup, prefs.isSuppressSystemNotifEnabled(),
                prefs::setSuppressSystemNotifEnabled);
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

    private void enableAllAlerts() {
        updatingUiProgrammatically = true;
        int[] ids = {
                R.id.swHomeCharging, R.id.swHomeChargingStopped, R.id.swHomeBatteryFull,
                R.id.swHomeLowBattery, R.id.swHomeBatterySaver,
                R.id.swHomeWifi, R.id.swHomeBluetooth, R.id.swHomeAirplane,
                R.id.swHomeHotspot, R.id.swHomeVpn,
                R.id.swHomeVolume, R.id.swHomeRingMode, R.id.swHomeDnd,
                R.id.swHomeFlashlight, R.id.swHomeBrightness, R.id.swHomeRotation, R.id.swHomeAppsChange
        };
        for (int id : ids) {
            MaterialSwitch sw = findViewById(id);
            if (sw != null) sw.setChecked(true);
        }
        prefs.setChargingEnabled(true);
        prefs.setChargingStoppedAlertEnabled(true);
        prefs.setBatteryFullAlertEnabled(true);
        prefs.setLowBatteryAlertEnabled(true);
        prefs.setBatterySaverAlertEnabled(true);
        prefs.setWifiAlertEnabled(true);
        prefs.setBluetoothAlertEnabled(true);
        prefs.setAirplaneAlertEnabled(true);
        prefs.setHotspotAlertEnabled(true);
        prefs.setVpnAlertEnabled(true);
        prefs.setVolumeEnabled(true);
        prefs.setRingModeAlertEnabled(true);
        prefs.setDndAlertEnabled(true);
        prefs.setFlashlightAlertEnabled(true);
        prefs.setBrightnessAlertEnabled(true);
        prefs.setRotationAlertEnabled(true);
        prefs.setAppsChangeAlertEnabled(true);
        updatingUiProgrammatically = false;
        Toast.makeText(this, "All system alerts enabled.", Toast.LENGTH_SHORT).show();
    }

    // --- ISLAND TAB ---

    private void bindAndWireIslandTab() {
        setupAccordion(R.id.headerIslandGeometry, R.id.bodyIslandGeometry, R.id.arrowIslandGeometry);
        setupAccordion(R.id.headerIslandShape, R.id.bodyIslandShape, R.id.arrowIslandShape);
        setupAccordion(R.id.headerIslandAnimations, R.id.bodyIslandAnimations, R.id.arrowIslandAnimations);
        setupAccordion(R.id.headerIslandTypography, R.id.bodyIslandTypography, R.id.arrowIslandTypography);
        setupAccordion(R.id.headerHideIsland, R.id.bodyHideIsland, R.id.arrowHideIsland);

        txtNudgeOffsets = findViewById(R.id.txtNudgeOffsets);
        txtIslandWidthVal = findViewById(R.id.txtIslandWidthVal);
        txtIslandHeightVal = findViewById(R.id.txtIslandHeightVal);
        txtIslandMaxWidthVal = findViewById(R.id.txtIslandMaxWidthVal);
        slIslandWidth = findViewById(R.id.slIslandWidth);
        slIslandHeight = findViewById(R.id.slIslandHeight);
        slIslandMaxWidth = findViewById(R.id.slIslandMaxWidth);
        toggleIslandAlign = findViewById(R.id.toggleIslandAlign);
        toggleExpandedRenderMode = findViewById(R.id.toggleExpandedRenderMode);
        txtBarcodePassSummary = findViewById(R.id.txtBarcodePassSummary);

        txtShapeAlphaVal = findViewById(R.id.txtShapeAlphaVal);
        slShapeAlpha = findViewById(R.id.slShapeAlpha);
        txtShapeRadiusVal = findViewById(R.id.txtShapeRadiusVal);
        slShapeRadius = findViewById(R.id.slShapeRadius);

        toggleMotionStyle = findViewById(R.id.toggleMotionStyle);
        txtAnimSpeedVal = findViewById(R.id.txtAnimSpeedVal);
        slIslandAnimSpeed = findViewById(R.id.slIslandAnimSpeed);
        txtTypographySizeVal = findViewById(R.id.txtTypographySizeVal);
        slTypographySize = findViewById(R.id.slTypographySize);
        txtSecondaryPillSummary = findViewById(R.id.txtSecondaryPillSummary);
        txtHideIslandSummary = findViewById(R.id.txtHideIslandSummary);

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
        toggleExpandedRenderMode.addOnButtonCheckedListener((g, checkedId, isChecked) -> {
            if (updatingUiProgrammatically || !isChecked)
                return;
            prefs.setExpandedRenderMode(checkedId == R.id.btnExpandBelowStatus
                    ? DynaPrefs.EXPAND_SEPARATE_CARD
                    : DynaPrefs.EXPAND_WRAP_CAMERA);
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

        toggleMotionStyle.addOnButtonCheckedListener((g, checkedId, isChecked) -> {
            if (updatingUiProgrammatically || !isChecked) return;
            String style = DynaPrefs.MOTION_SPRING;
            if (checkedId == R.id.btnMotionEmphasized) style = DynaPrefs.MOTION_EMPHASIZED;
            else if (checkedId == R.id.btnMotionFluid) style = DynaPrefs.MOTION_FLUID;
            prefs.setMotionStyle(style);
        });

        slIslandAnimSpeed.addOnChangeListener((s, value, fromUser) -> {
            float rounded = Math.round(value * 10f) / 10f;
            txtAnimSpeedVal.setText("Speed: " + rounded + "x");
            if (fromUser) {
                prefs.setAnimSpeedMultiplier(rounded);
            }
        });

        slTypographySize.addOnChangeListener((s, value, fromUser) -> {
            int val = Math.round(value);
            txtTypographySizeVal.setText("Text Size: " + val + "%");
            if (fromUser) {
                prefs.setTextSizePct(val);
            }
        });

        wireSwitch(R.id.swShapeBevel, prefs.isBevelEnabled(), prefs::setBevelEnabled);
        wireSwitch(R.id.swSecondaryPill, prefs.isSecondaryPillEnabled(), prefs::setSecondaryPillEnabled);
        wireSwitch(R.id.swProgressRing, prefs.isProgressRingEnabled(), prefs::setProgressRingEnabled);
        wireSwitch(R.id.swHideEmpty, prefs.isHideWhenEmpty(), v -> {
            prefs.setHideWhenEmpty(v);
            updateHideSummary();
        });
        wireSwitch(R.id.swHideFullscreen, prefs.isHideInFullscreen(), v -> {
            prefs.setHideInFullscreen(v);
            updateHideSummary();
        });
        wireSwitch(R.id.swHideLockscreen, prefs.isHideOnLockscreen(), v -> {
            prefs.setHideOnLockscreen(v);
            updateHideSummary();
        });

        findViewById(R.id.cardSecondaryPillEditor).setOnClickListener(v -> showSecondaryPillSheet());
        findViewById(R.id.btnOpenFullCustomize)
                .setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        findViewById(R.id.cardAppShortcuts)
                .setOnClickListener(v -> startActivity(new Intent(this, AppShortcutsActivity.class)));
        findViewById(R.id.cardBarcodePassEditor)
                .setOnClickListener(v -> showBarcodePassEditorDialog());

        refreshIslandTabValues();
    }

    private void showBarcodePassEditorDialog() {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 20f, getResources().getDisplayMetrics());
        container.setPadding(pad, pad / 2, pad, pad / 4);

        EditText editLabel = new EditText(this);
        editLabel.setHint("Pass / Card Name (e.g. Store Card)");
        editLabel.setText(prefs.getBarcodeLabel());
        container.addView(editLabel);

        EditText editCode = new EditText(this);
        editCode.setHint("Barcode Value (e.g. DYNAPULSE-2026)");
        editCode.setText(prefs.getBarcodeValue());
        container.addView(editCode);

        new AlertDialog.Builder(this)
                .setTitle("Quick Barcode Pass")
                .setView(container)
                .setPositiveButton("Save", (d, w) -> {
                    String label = editLabel.getText() != null ? editLabel.getText().toString().trim() : "";
                    String code = editCode.getText() != null ? editCode.getText().toString().trim() : "";
                    prefs.setBarcodeLabel(label);
                    prefs.setBarcodeValue(code);
                    refreshIslandTabValues();
                    Toast.makeText(this, "Barcode Pass updated", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showSecondaryPillSheet() {
        BottomSheetDialog sheet = new BottomSheetDialog(this);
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_secondary_pill, null, false);
        sheet.setContentView(view);

        View circleLeft = view.findViewById(R.id.previewSecCircleLeft);
        View circleRight = view.findViewById(R.id.previewSecCircleRight);
        CircularRingView previewRingLeft = view.findViewById(R.id.previewSecRingLeft);
        CircularRingView previewRingRight = view.findViewById(R.id.previewSecRingRight);

        MaterialSwitch swSec = view.findViewById(R.id.swSheetSecondaryPill);
        MaterialSwitch swRing = view.findViewById(R.id.swSheetProgressRing);
        RadioGroup rgSep = view.findViewById(R.id.rgSheetSeparation);
        MaterialButtonToggleGroup toggleSide = view.findViewById(R.id.toggleSheetSide);

        View[] styleTiles = {
                view.findViewById(R.id.ringStyle0),
                view.findViewById(R.id.ringStyle1),
                view.findViewById(R.id.ringStyle2),
                view.findViewById(R.id.ringStyle3)
        };
        CircularRingView[] ringSamples = {
                view.findViewById(R.id.ringSample0),
                view.findViewById(R.id.ringSample1),
                view.findViewById(R.id.ringSample2),
                view.findViewById(R.id.ringSample3)
        };

        Runnable syncPreview = () -> {
            boolean enabled = prefs.isSecondaryPillEnabled();
            boolean ringOn = prefs.isProgressRingEnabled();
            boolean leftSide = "left".equals(prefs.getSecondarySide());
            int style = prefs.getProgressRingStyle();

            circleLeft.setVisibility(enabled && leftSide ? View.VISIBLE : View.GONE);
            circleRight.setVisibility(enabled && !leftSide ? View.VISIBLE : View.GONE);

            previewRingLeft.setVisibility(ringOn ? View.VISIBLE : View.GONE);
            previewRingRight.setVisibility(ringOn ? View.VISIBLE : View.GONE);
            previewRingLeft.setRingStyle(style);
            previewRingRight.setRingStyle(style);
            previewRingLeft.setProgress(0.76f, false);
            previewRingRight.setProgress(0.76f, false);

            for (int i = 0; i < styleTiles.length; i++) {
                ringSamples[i].setRingStyle(i);
                ringSamples[i].setProgress(0.74f, false);
                styleTiles[i].setBackgroundResource(i == style
                        ? R.drawable.bg_swatch_selected_frame
                        : R.drawable.bg_m3_group_mid);
            }
            refreshIslandTabValues();
        };

        swSec.setChecked(prefs.isSecondaryPillEnabled());
        swSec.setOnCheckedChangeListener((b, c) -> {
            prefs.setSecondaryPillEnabled(c);
            syncPreview.run();
        });

        swRing.setChecked(prefs.isProgressRingEnabled());
        swRing.setOnCheckedChangeListener((b, c) -> {
            prefs.setProgressRingEnabled(c);
            syncPreview.run();
        });

        for (int i = 0; i < styleTiles.length; i++) {
            final int styleIdx = i;
            styleTiles[i].setOnClickListener(v1 -> {
                prefs.setProgressRingStyle(styleIdx);
                syncPreview.run();
            });
        }

        String sep = prefs.getSecondarySeparation();
        if ("pop".equals(sep)) rgSep.check(R.id.rbSepPop);
        else if ("slide".equals(sep)) rgSep.check(R.id.rbSepSlide);
        else rgSep.check(R.id.rbSepTeardrop);

        rgSep.setOnCheckedChangeListener((g, id) -> {
            if (id == R.id.rbSepPop) prefs.setSecondarySeparation("pop");
            else if (id == R.id.rbSepSlide) prefs.setSecondarySeparation("slide");
            else prefs.setSecondarySeparation("teardrop");
        });

        toggleSide.check("right".equals(prefs.getSecondarySide())
                ? R.id.btnSheetSideRight
                : R.id.btnSheetSideLeft);
        toggleSide.addOnButtonCheckedListener((g, checkedId, isChecked) -> {
            if (!isChecked) return;
            prefs.setSecondarySide(checkedId == R.id.btnSheetSideRight ? "right" : "left");
            syncPreview.run();
        });

        view.findViewById(R.id.btnSheetSecReset).setOnClickListener(v1 -> {
            prefs.setSecondaryPillEnabled(true);
            prefs.setProgressRingEnabled(true);
            prefs.setProgressRingStyle(0);
            prefs.setSecondarySeparation("teardrop");
            prefs.setSecondarySide("left");
            swSec.setChecked(true);
            swRing.setChecked(true);
            rgSep.check(R.id.rbSepTeardrop);
            toggleSide.check(R.id.btnSheetSideLeft);
            syncPreview.run();
        });

        syncPreview.run();
        sheet.show();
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
        toggleExpandedRenderMode.check(DynaPrefs.EXPAND_SEPARATE_CARD.equals(prefs.getExpandedRenderMode())
                ? R.id.btnExpandBelowStatus
                : R.id.btnExpandOverStatus);
        if (txtBarcodePassSummary != null) {
            txtBarcodePassSummary.setText(prefs.getBarcodeLabel() + " • " + prefs.getBarcodeValue());
        }

        int alpha = prefs.getBgAlphaPct();
        int rad = prefs.getCornerRadiusDp();
        ThemeHelper.setSliderValueSafe(slShapeAlpha, alpha);
        ThemeHelper.setSliderValueSafe(slShapeRadius, rad);
        txtShapeAlphaVal.setText("Background Alpha: " + alpha + "%");
        txtShapeRadiusVal.setText("Corner Radius: " + rad + " dp");

        String motion = prefs.getMotionStyle();
        if (DynaPrefs.MOTION_EMPHASIZED.equals(motion)) toggleMotionStyle.check(R.id.btnMotionEmphasized);
        else if (DynaPrefs.MOTION_FLUID.equals(motion)) toggleMotionStyle.check(R.id.btnMotionFluid);
        else toggleMotionStyle.check(R.id.btnMotionSpring);

        float spd = prefs.getAnimSpeedMultiplier();
        ThemeHelper.setSliderValueSafe(slIslandAnimSpeed, spd);
        txtAnimSpeedVal.setText("Speed: " + (Math.round(spd * 10f) / 10f) + "x");

        int textPct = prefs.getTextSizePct();
        ThemeHelper.setSliderValueSafe(slTypographySize, textPct);
        txtTypographySizeVal.setText("Text Size: " + textPct + "%");

        String sideLabel = "right".equals(prefs.getSecondarySide()) ? "Right" : "Left";
        txtSecondaryPillSummary.setText(prefs.isSecondaryPillEnabled()
                ? ("On • " + sideLabel + " • " + prefs.getSecondarySeparation()
                + (prefs.isProgressRingEnabled() ? " • ring enabled" : ""))
                : "Off • tap to configure circle alert & progress ring");
        updateHideSummary();
        updatingUiProgrammatically = false;
    }

    private void updateHideSummary() {
        int count = 0;
        if (prefs.isHideWhenEmpty()) count++;
        if (prefs.isHideInFullscreen()) count++;
        if (prefs.isHideOnLockscreen()) count++;
        txtHideIslandSummary.setText(count + " of 3 rules on");
    }

    // --- BEHAVIOR TAB ---

    private void bindAndWireBehaviorTab() {
        txtBehaviorPreviewLabel = findViewById(R.id.txtBehaviorPreviewLabel);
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
        if (txtBehaviorPreviewLabel != null) {
            txtBehaviorPreviewLabel.setText(title);
        }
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

        wirePaletteSwatch(R.id.swatchTilePlum, ThemeHelper.PALETTE_PLUM);
        wirePaletteSwatch(R.id.swatchTileTeal, ThemeHelper.PALETTE_TEAL);
        wirePaletteSwatch(R.id.swatchTileRose, ThemeHelper.PALETTE_ROSE);
        wirePaletteSwatch(R.id.swatchTileGold, ThemeHelper.PALETTE_GOLD);
        wirePaletteSwatch(R.id.swatchTileBlue, ThemeHelper.PALETTE_BLUE);
        wirePaletteSwatch(R.id.swatchTileSage, ThemeHelper.PALETTE_SAGE);
        wirePaletteSwatch(R.id.swatchTileMono, ThemeHelper.PALETTE_MONO);
        findViewById(R.id.swatchTileCustom).setOnClickListener(v -> {
            prefs.setDynamicThemeEnabled(!prefs.isDynamicThemeEnabled());
            ThemeHelper.applyNightMode(this);
            recreate();
        });
        updateSelectedSwatchHighlight();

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
                v -> importBackupLauncher.launch(new String[]{"application/json", "text/plain"}));

        findViewById(R.id.cardSettingsCustomize)
                .setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        findViewById(R.id.cardSettingsWhatsNew).setOnClickListener(v -> showWhatsNewDialog());
        findViewById(R.id.cardPrivacy)
                .setOnClickListener(v -> startActivity(new Intent(this, PrivacyPolicyActivity.class)));
    }

    private void wirePaletteSwatch(int viewId, String paletteKey) {
        View tile = findViewById(viewId);
        if (tile == null) return;
        tile.setOnClickListener(v -> {
            prefs.setDynamicThemeEnabled(false);
            prefs.setAccentPalette(paletteKey);
            if (DynaPrefs.THEME_LIGHT.equals(prefs.getAppTheme())
                    || DynaPrefs.THEME_AMOLED.equals(prefs.getAppTheme())) {
                prefs.setAppTheme(DynaPrefs.THEME_DARK);
            }
            ThemeHelper.applyNightMode(this);
            recreate();
        });
    }

    private void updateSelectedSwatchHighlight() {
        String active = prefs.getAccentPalette();
        boolean dynamic = prefs.isDynamicThemeEnabled();
        int[] ids = {
                R.id.swatchTilePlum, R.id.swatchTileTeal, R.id.swatchTileRose,
                R.id.swatchTileGold, R.id.swatchTileBlue, R.id.swatchTileSage, R.id.swatchTileMono
        };
        String[] keys = {
                ThemeHelper.PALETTE_PLUM, ThemeHelper.PALETTE_TEAL, ThemeHelper.PALETTE_ROSE,
                ThemeHelper.PALETTE_GOLD, ThemeHelper.PALETTE_BLUE, ThemeHelper.PALETTE_SAGE, ThemeHelper.PALETTE_MONO
        };
        for (int i = 0; i < ids.length; i++) {
            View v = findViewById(ids[i]);
            if (v != null) {
                boolean selected = !dynamic && keys[i].equals(active);
                v.setBackgroundResource(selected ? R.drawable.bg_swatch_selected_frame : 0);
            }
        }
    }

    private void showWhatsNewDialog() {
        new AlertDialog.Builder(this)
                .setTitle("DynaPulse v1.0 • Release Notes")
                .setMessage("• Material 3 Expressive Plum & Lavender UI with 7 palette themes\n"
                        + "• Zero-IPC 120Hz+ Damped Spring Dynamic Island morphing animations\n"
                        + "• Custom anti-aliased Circular Progress Rings & Teardrop/Pop/Slide Secondary Pill\n"
                        + "• All Pro alerts, Music SeekBar, Multi-Stream Volume & App Shortcuts unlocked")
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
                || !prefs.getAccentPalette().equals(appliedPalette)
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
        txtStatusTitle.setText(active ? "On" : "Off");

        boolean needAccOrOverlay = !PermissionManager.hasEssentialOverlayPermission(this)
                || !PermissionManager.isAccessibilityOverlayEnabled(this);
        boolean needNotif = !PermissionManager.isNotificationListenerEnabled(this);
        boolean needBattery = !PermissionManager.isIgnoringBatteryOptimizations(this);

        rowAttnAccessibility.setVisibility(needAccOrOverlay ? View.VISIBLE : View.GONE);
        rowAttnNotif.setVisibility(needNotif ? View.VISIBLE : View.GONE);
        rowAttnBattery.setVisibility(needBattery ? View.VISIBLE : View.GONE);
        badgeNotifPermNeeded.setVisibility(needNotif ? View.VISIBLE : View.GONE);

        int missingCount = (needAccOrOverlay ? 1 : 0) + (needNotif ? 1 : 0) + (needBattery ? 1 : 0);
        if (missingCount == 0) {
            cardPermissionBanner.setVisibility(View.GONE);
        } else {
            cardPermissionBanner.setVisibility(View.VISIBLE);
            txtMissingPermissionsDetail.setText(
                    missingCount == 1
                            ? "1 item needs attention"
                            : (missingCount + " items need attention"));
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
            iconReliability.setColorFilter(ContextCompat.getColor(this, R.color.dark_on_accent));
            txtReliabilityDetail.setText("Battery optimization unrestricted. Background overlay is stable.");
        } else if (!overlayOk) {
            txtReliabilityStatus.setText("Overlay permission required");
            txtReliabilityStatus.setTextColor(ContextCompat.getColor(this, R.color.dyna_rose));
            iconReliability.setColorFilter(ContextCompat.getColor(this, R.color.dark_on_accent));
            txtReliabilityDetail.setText("Tap to grant Display Over Other Apps.");
        } else if (!batteryOk) {
            txtReliabilityStatus.setText("Battery saver is set to Optimized / Restricted");
            txtReliabilityStatus.setTextColor(ContextCompat.getColor(this, R.color.dyna_amber));
            iconReliability.setColorFilter(ContextCompat.getColor(this, R.color.dark_on_accent));
            txtReliabilityDetail
                    .setText("On Redmi K50i / HyperOS, tap here to set Battery Saver to 'No restrictions'.");
        } else {
            txtReliabilityStatus.setText("Service idle (paused by user)");
            txtReliabilityStatus.setTextColor(resolveThemeAttrColor(R.attr.dynaTextSecondary, R.color.dark_text_secondary));
            iconReliability.setColorFilter(ContextCompat.getColor(this, R.color.dark_on_accent));
            txtReliabilityDetail.setText("Enable On on the Home tab to display the floating island.");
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
