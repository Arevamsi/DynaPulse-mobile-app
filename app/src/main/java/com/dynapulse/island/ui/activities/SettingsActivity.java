package com.dynapulse.island.ui.activities;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.dynapulse.island.R;
import com.dynapulse.island.permission.PermissionManager;
import com.dynapulse.island.prefs.DynaPrefs;
import com.dynapulse.island.service.DynamicIslandService;
import com.dynapulse.island.ui.island.CutoutHelper;
import com.dynapulse.island.util.ThemeHelper;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.slider.Slider;

/**
 * Live customization screen updating Dynamic Island geometry, expanded panel
 * width,
 * animation speed, themes, privacy, and module toggles.
 */
public class SettingsActivity extends AppCompatActivity {

    private DynaPrefs prefs;
    private boolean initializing = true;

    private MaterialSwitch switchEnabled;
    private MaterialButtonToggleGroup toggleAlignMode;
    private Slider sliderWidth;
    private Slider sliderExpandedWidth;
    private Slider sliderHeight;
    private Slider sliderRadius;
    private Slider sliderOffsetX;
    private Slider sliderOffsetY;
    private TextView lblWidth;
    private TextView lblExpandedWidth;
    private TextView lblHeight;
    private TextView lblRadius;
    private TextView lblOffsetX;
    private TextView lblOffsetY;

    private MaterialButtonToggleGroup toggleSpeed;
    private MaterialButtonToggleGroup toggleMotionStyle;
    private Slider sliderTextSize;
    private TextView lblTextSize;
    private MaterialButtonToggleGroup toggleSecondarySide;
    private MaterialButtonToggleGroup toggleTheme;

    private MaterialSwitch switchFeatureNotif;
    private MaterialSwitch switchNotifPreview;
    private MaterialSwitch switchHideSensitiveLock;
    private MaterialSwitch switchFeatureMusic;
    private MaterialSwitch switchMusicWaveform;
    private MaterialSwitch switchFeatureCalls;
    private MaterialSwitch switchFeatureNavigation;
    private MaterialSwitch switchFeatureLiveActivities;
    private MaterialSwitch switchFeatureConnectivity;
    private MaterialSwitch switchFeatureCharging;
    private MaterialSwitch switchLowBatteryAlert;
    private MaterialSwitch switchFeatureVolume;
    private MaterialSwitch switchFeatureShortcuts;
    private MaterialSwitch switchAutoExpand;
    private MaterialSwitch switchHaptic;
    private MaterialSwitch switchAutoBoot;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        prefs = new DynaPrefs(this);
        ThemeHelper.applyActivityTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        MaterialToolbar toolbar = findViewById(R.id.toolbarSettings);
        toolbar.setNavigationOnClickListener(v -> finish());

        bindViews();
        loadValues();
        wireListeners();
        initializing = false;
    }

    private void bindViews() {
        switchEnabled = findViewById(R.id.switchSettingsEnabled);
        toggleAlignMode = findViewById(R.id.toggleAlignMode);
        sliderWidth = findViewById(R.id.sliderPillWidth);
        sliderExpandedWidth = findViewById(R.id.sliderExpandedWidth);
        sliderHeight = findViewById(R.id.sliderPillHeight);
        sliderRadius = findViewById(R.id.sliderCornerRadius);
        sliderOffsetX = findViewById(R.id.sliderOffsetX);
        sliderOffsetY = findViewById(R.id.sliderOffsetY);

        lblWidth = findViewById(R.id.lblPillWidth);
        lblExpandedWidth = findViewById(R.id.lblExpandedWidth);
        lblHeight = findViewById(R.id.lblPillHeight);
        lblRadius = findViewById(R.id.lblCornerRadius);
        lblOffsetX = findViewById(R.id.lblOffsetX);
        lblOffsetY = findViewById(R.id.lblOffsetY);

        toggleSpeed = findViewById(R.id.toggleAnimSpeed);
        toggleMotionStyle = findViewById(R.id.toggleMotionStyle);
        sliderTextSize = findViewById(R.id.sliderTextSize);
        lblTextSize = findViewById(R.id.lblTextSize);
        toggleSecondarySide = findViewById(R.id.toggleSecondarySide);
        toggleTheme = findViewById(R.id.toggleTheme);

        switchFeatureNotif = findViewById(R.id.switchFeatureNotifications);
        switchNotifPreview = findViewById(R.id.switchNotifPreview);
        switchHideSensitiveLock = findViewById(R.id.switchHideSensitiveLock);
        switchFeatureMusic = findViewById(R.id.switchFeatureMusic);
        switchMusicWaveform = findViewById(R.id.switchMusicWaveform);
        switchFeatureCalls = findViewById(R.id.switchFeatureCalls);
        switchFeatureNavigation = findViewById(R.id.switchFeatureNavigation);
        switchFeatureLiveActivities = findViewById(R.id.switchFeatureLiveActivities);
        switchFeatureConnectivity = findViewById(R.id.switchFeatureConnectivity);
        switchFeatureCharging = findViewById(R.id.switchFeatureCharging);
        switchLowBatteryAlert = findViewById(R.id.switchLowBatteryAlert);
        switchFeatureVolume = findViewById(R.id.switchFeatureVolume);
        switchFeatureShortcuts = findViewById(R.id.switchFeatureShortcuts);
        switchAutoExpand = findViewById(R.id.switchAutoExpand);
        switchHaptic = findViewById(R.id.switchHaptic);
        switchAutoBoot = findViewById(R.id.switchAutoBoot);
    }

    private void loadValues() {
        switchEnabled.setChecked(prefs.isIslandEnabled() && PermissionManager.hasEssentialOverlayPermission(this));

        String align = prefs.getCutoutAlignMode();
        toggleAlignMode.check(DynaPrefs.ALIGN_BELOW_CUTOUT.equals(align)
                ? R.id.btnAlignBelow
                : R.id.btnAlignWrap);

        int w = prefs.getPillWidthDp();
        int ew = prefs.getExpandedWidthDp();
        int h = prefs.getPillHeightDp();
        int r = prefs.getCornerRadiusDp();
        int x = prefs.getOffsetXDp();
        int y = prefs.getOffsetYDp();

        ThemeHelper.setSliderValueSafe(sliderWidth, w);
        ThemeHelper.setSliderValueSafe(sliderExpandedWidth, ew);
        ThemeHelper.setSliderValueSafe(sliderHeight, h);
        ThemeHelper.setSliderValueSafe(sliderRadius, r);
        ThemeHelper.setSliderValueSafe(sliderOffsetX, x);
        ThemeHelper.setSliderValueSafe(sliderOffsetY, y);
        updateSliderLabels(w, ew, h, r, x, y);

        float speed = prefs.getAnimSpeedMultiplier();
        if (speed >= 1.3f) {
            toggleSpeed.check(R.id.btnSpeedSlow);
        } else if (speed <= 0.55f) {
            toggleSpeed.check(R.id.btnSpeedSnappy);
        } else if (speed <= 0.8f) {
            toggleSpeed.check(R.id.btnSpeedFast);
        } else {
            toggleSpeed.check(R.id.btnSpeedNormal);
        }

        String motion = prefs.getMotionStyle();
        if (DynaPrefs.MOTION_EMPHASIZED.equals(motion)) {
            toggleMotionStyle.check(R.id.btnMotionEmphasized);
        } else if (DynaPrefs.MOTION_FLUID.equals(motion)) {
            toggleMotionStyle.check(R.id.btnMotionFluid);
        } else {
            toggleMotionStyle.check(R.id.btnMotionSpring);
        }

        int ts = prefs.getTextSizePct();
        ThemeHelper.setSliderValueSafe(sliderTextSize, ts);
        lblTextSize.setText("Typography Size: " + ts + "%");

        toggleSecondarySide.check("left".equals(prefs.getSecondarySide())
                ? R.id.btnSideLeft
                : R.id.btnSideRight);

        String theme = prefs.getAppTheme();
        if (DynaPrefs.THEME_LIGHT.equals(theme)) {
            toggleTheme.check(R.id.btnThemeLight);
        } else if (DynaPrefs.THEME_AMOLED.equals(theme)) {
            toggleTheme.check(R.id.btnThemeAmoled);
        } else {
            toggleTheme.check(R.id.btnThemeDark);
        }

        switchFeatureNotif.setChecked(prefs.isNotificationsFeatureEnabled());
        switchNotifPreview.setChecked(prefs.isNotifPreviewEnabled());
        switchHideSensitiveLock.setChecked(prefs.isHideSensitiveOnLockEnabled());
        switchFeatureMusic.setChecked(prefs.isMusicEnabled());
        switchMusicWaveform.setChecked(prefs.isMusicWaveformEnabled());
        switchFeatureCalls.setChecked(prefs.isCallsEnabled());
        switchFeatureNavigation.setChecked(prefs.isNavigationEnabled());
        switchFeatureLiveActivities.setChecked(prefs.isLiveActivitiesEnabled());
        switchFeatureConnectivity.setChecked(prefs.isConnectivityEnabled());
        switchFeatureCharging.setChecked(prefs.isChargingEnabled());
        switchLowBatteryAlert.setChecked(prefs.isLowBatteryAlertEnabled());
        switchFeatureVolume.setChecked(prefs.isVolumeEnabled());
        switchFeatureShortcuts.setChecked(prefs.isShortcutsEnabled());
        switchAutoExpand.setChecked(prefs.isAutoExpandEvents());
        switchHaptic.setChecked(prefs.isHapticEnabled());
        switchAutoBoot.setChecked(prefs.isAutoStartOnBoot());
    }

    private void wireListeners() {
        switchEnabled.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (initializing)
                return;
            if (isChecked) {
                if (!PermissionManager.hasEssentialOverlayPermission(this)) {
                    initializing = true;
                    switchEnabled.setChecked(false);
                    initializing = false;
                    Toast.makeText(this, "Overlay permission required.", Toast.LENGTH_SHORT).show();
                    startActivity(new Intent(this, PermissionsActivity.class));
                    return;
                }
                prefs.setIslandEnabled(true);
                DynamicIslandService.startSafely(this);
            } else {
                prefs.setIslandEnabled(false);
                DynamicIslandService.stopSafely(this);
            }
        });

        toggleAlignMode.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (initializing || !isChecked)
                return;
            prefs.setCutoutAlignMode(checkedId == R.id.btnAlignBelow
                    ? DynaPrefs.ALIGN_BELOW_CUTOUT
                    : DynaPrefs.ALIGN_CUTOUT_WRAP);
        });

        sliderWidth.addOnChangeListener((slider, value, fromUser) -> {
            int val = Math.round(value);
            lblWidth.setText("Collapsed Pill Width: " + val + " dp");
            if (fromUser)
                prefs.setPillWidthDp(val);
        });
        sliderExpandedWidth.addOnChangeListener((slider, value, fromUser) -> {
            int val = Math.round(value);
            lblExpandedWidth.setText("Expanded Panel Width: " + val + " dp");
            if (fromUser)
                prefs.setExpandedWidthDp(val);
        });
        sliderHeight.addOnChangeListener((slider, value, fromUser) -> {
            int val = Math.round(value);
            lblHeight.setText("Pill Height: " + val + " dp");
            if (fromUser)
                prefs.setPillHeightDp(val);
        });
        sliderRadius.addOnChangeListener((slider, value, fromUser) -> {
            int val = Math.round(value);
            lblRadius.setText("Corner Radius: " + val + " dp");
            if (fromUser)
                prefs.setCornerRadiusDp(val);
        });
        sliderOffsetX.addOnChangeListener((slider, value, fromUser) -> {
            int val = Math.round(value);
            lblOffsetX.setText("Horizontal Offset: " + val + " dp");
            if (fromUser)
                prefs.setOffsetXDp(val);
        });
        sliderOffsetY.addOnChangeListener((slider, value, fromUser) -> {
            int val = Math.round(value);
            lblOffsetY.setText("Vertical Offset: " + val + " dp");
            if (fromUser)
                prefs.setOffsetYDp(val);
        });

        findViewById(R.id.btnResetPosition).setOnClickListener(v -> {
            CutoutHelper.CutoutInfo info = CutoutHelper.detectCutout(this, getWindow().getDecorView());
            int recY = CutoutHelper.getRecommendedDefaultYDp(this, info);
            prefs.resetGeometryToDefaults(recY);
            initializing = true;
            loadValues();
            initializing = false;
            Toast.makeText(this, "Reset to recommended cutout position.", Toast.LENGTH_SHORT).show();
        });

        toggleSpeed.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (initializing || !isChecked)
                return;
            if (checkedId == R.id.btnSpeedSlow) {
                prefs.setAnimSpeedMultiplier(1.4f);
            } else if (checkedId == R.id.btnSpeedFast) {
                prefs.setAnimSpeedMultiplier(0.7f);
            } else if (checkedId == R.id.btnSpeedSnappy) {
                prefs.setAnimSpeedMultiplier(0.5f);
            } else {
                prefs.setAnimSpeedMultiplier(1.0f);
            }
        });

        toggleMotionStyle.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (initializing || !isChecked)
                return;
            if (checkedId == R.id.btnMotionEmphasized) {
                prefs.setMotionStyle(DynaPrefs.MOTION_EMPHASIZED);
            } else if (checkedId == R.id.btnMotionFluid) {
                prefs.setMotionStyle(DynaPrefs.MOTION_FLUID);
            } else {
                prefs.setMotionStyle(DynaPrefs.MOTION_SPRING);
            }
        });

        sliderTextSize.addOnChangeListener((slider, value, fromUser) -> {
            int val = Math.round(value);
            lblTextSize.setText("Typography Size: " + val + "%");
            if (fromUser)
                prefs.setTextSizePct(val);
        });

        toggleSecondarySide.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (initializing || !isChecked)
                return;
            prefs.setSecondarySide(checkedId == R.id.btnSideLeft ? "left" : "right");
        });

        toggleTheme.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (initializing || !isChecked)
                return;
            String chosen = DynaPrefs.THEME_DARK;
            if (checkedId == R.id.btnThemeLight) {
                chosen = DynaPrefs.THEME_LIGHT;
            } else if (checkedId == R.id.btnThemeAmoled) {
                chosen = DynaPrefs.THEME_AMOLED;
            }
            if (!chosen.equals(prefs.getAppTheme())) {
                prefs.setAppTheme(chosen);
                ThemeHelper.applyNightMode(this);
                recreate();
            }
        });

        switchFeatureNotif.setOnCheckedChangeListener((b, c) -> {
            if (!initializing)
                prefs.setNotificationsFeatureEnabled(c);
        });
        switchNotifPreview.setOnCheckedChangeListener((b, c) -> {
            if (!initializing)
                prefs.setNotifPreviewEnabled(c);
        });
        switchHideSensitiveLock.setOnCheckedChangeListener((b, c) -> {
            if (!initializing)
                prefs.setHideSensitiveOnLockEnabled(c);
        });
        switchFeatureMusic.setOnCheckedChangeListener((b, c) -> {
            if (!initializing)
                prefs.setMusicEnabled(c);
        });
        switchMusicWaveform.setOnCheckedChangeListener((b, c) -> {
            if (!initializing)
                prefs.setMusicWaveformEnabled(c);
        });
        switchFeatureCalls.setOnCheckedChangeListener((b, c) -> {
            if (!initializing)
                prefs.setCallsEnabled(c);
        });
        switchFeatureNavigation.setOnCheckedChangeListener((b, c) -> {
            if (!initializing)
                prefs.setNavigationEnabled(c);
        });
        switchFeatureLiveActivities.setOnCheckedChangeListener((b, c) -> {
            if (!initializing)
                prefs.setLiveActivitiesEnabled(c);
        });
        switchFeatureConnectivity.setOnCheckedChangeListener((b, c) -> {
            if (!initializing)
                prefs.setConnectivityEnabled(c);
        });
        switchFeatureCharging.setOnCheckedChangeListener((b, c) -> {
            if (!initializing)
                prefs.setChargingEnabled(c);
        });
        switchLowBatteryAlert.setOnCheckedChangeListener((b, c) -> {
            if (!initializing)
                prefs.setLowBatteryAlertEnabled(c);
        });
        switchFeatureVolume.setOnCheckedChangeListener((b, c) -> {
            if (!initializing)
                prefs.setVolumeEnabled(c);
        });
        switchFeatureShortcuts.setOnCheckedChangeListener((b, c) -> {
            if (!initializing)
                prefs.setShortcutsEnabled(c);
        });
        switchAutoExpand.setOnCheckedChangeListener((b, c) -> {
            if (!initializing)
                prefs.setAutoExpandEvents(c);
        });
        switchHaptic.setOnCheckedChangeListener((b, c) -> {
            if (!initializing)
                prefs.setHapticEnabled(c);
        });
        switchAutoBoot.setOnCheckedChangeListener((b, c) -> {
            if (!initializing)
                prefs.setAutoStartOnBoot(c);
        });

        findViewById(R.id.btnSettingsManageApps)
                .setOnClickListener(v -> startActivity(new Intent(this, AppShortcutsActivity.class)));
    }

    private void updateSliderLabels(int w, int ew, int h, int r, int x, int y) {
        lblWidth.setText("Collapsed Pill Width: " + w + " dp");
        lblExpandedWidth.setText("Expanded Panel Width: " + ew + " dp");
        lblHeight.setText("Pill Height: " + h + " dp");
        lblRadius.setText("Corner Radius: " + r + " dp");
        lblOffsetX.setText("Horizontal Offset: " + x + " dp");
        lblOffsetY.setText("Vertical Offset: " + y + " dp");
    }
}
