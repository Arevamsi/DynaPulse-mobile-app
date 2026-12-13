package com.dynapulse.island.ui.activities;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.dynapulse.island.R;
import com.dynapulse.island.permission.PermissionManager;
import com.dynapulse.island.util.ThemeHelper;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;

/**
 * Permission disclosure and Android Settings launcher screen.
 */
public class PermissionsActivity extends AppCompatActivity {

    private TextView statusOverlay;
    private TextView statusNotifListener;
    private TextView statusPostNotif;
    private TextView statusBatteryOpt;
    private TextView statusAccessibility;
    private MaterialButton btnGrantPostNotif;

    private final ActivityResultLauncher<String> postNotifLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (!granted) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                            && !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
                        Toast.makeText(
                                this,
                                "Please enable Notifications in App Notification Settings.",
                                Toast.LENGTH_LONG
                        ).show();
                        launchSafely(PermissionManager.getAppNotificationSettingsIntent(this),
                                PermissionManager.getAppDetailsSettingsIntent(this));
                    } else {
                        Toast.makeText(
                                this,
                                "Notification permission denied. Tap Allow Notifications again or enable in App Info.",
                                Toast.LENGTH_LONG
                        ).show();
                    }
                }
                refreshPermissionStatuses();
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeHelper.applyActivityTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_permissions);

        MaterialToolbar toolbar = findViewById(R.id.toolbarPermissions);
        toolbar.setNavigationOnClickListener(v -> finish());

        statusOverlay = findViewById(R.id.statusOverlay);
        statusNotifListener = findViewById(R.id.statusNotifListener);
        statusPostNotif = findViewById(R.id.statusPostNotif);
        statusBatteryOpt = findViewById(R.id.statusBatteryOpt);
        statusAccessibility = findViewById(R.id.statusAccessibility);
        btnGrantPostNotif = findViewById(R.id.btnGrantPostNotif);

        findViewById(R.id.btnGrantOverlay).setOnClickListener(v ->
                launchSafely(PermissionManager.getOverlaySettingsIntent(this),
                        PermissionManager.getAppDetailsSettingsIntent(this)));

        findViewById(R.id.btnGrantNotifListener).setOnClickListener(v ->
                launchSafely(PermissionManager.getNotificationListenerSettingsIntent(),
                        PermissionManager.getAppDetailsSettingsIntent(this)));

        findViewById(R.id.btnUnlockRestricted).setOnClickListener(v -> {
            Toast.makeText(
                    this,
                    "Tap ⋮ (top right) → 'Allow restricted settings', then return and enable Notification Access.",
                    Toast.LENGTH_LONG
            ).show();
            launchSafely(PermissionManager.getAppDetailsSettingsIntent(this), null);
        });

        btnGrantPostNotif.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (PermissionManager.hasPostNotificationsPermission(this)) {
                    Toast.makeText(this, "Notifications already allowed.", Toast.LENGTH_SHORT).show();
                } else {
                    postNotifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
                }
            } else {
                Toast.makeText(this, "Automatically granted on this Android version.", Toast.LENGTH_SHORT).show();
            }
        });

        findViewById(R.id.btnBatterySettings).setOnClickListener(v ->
                launchSafely(PermissionManager.getBatteryOptimizationSettingsIntent(this),
                        PermissionManager.getAppDetailsSettingsIntent(this)));

        findViewById(R.id.btnAppInfo).setOnClickListener(v ->
                launchSafely(PermissionManager.getAppDetailsSettingsIntent(this), null));

        findViewById(R.id.btnGrantAccessibility).setOnClickListener(v -> {
            Toast.makeText(
                    this,
                    "Open Downloaded Apps → DynaPulse Full Camera-Area Island Touch → Turn On.",
                    Toast.LENGTH_LONG
            ).show();
            launchSafely(PermissionManager.getAccessibilitySettingsIntent(),
                    PermissionManager.getAppDetailsSettingsIntent(this));
        });

        findViewById(R.id.btnUnlockAccessibilityRestricted).setOnClickListener(v -> {
            Toast.makeText(
                    this,
                    "Tap ⋮ (top right) → 'Allow restricted settings', then enable Accessibility.",
                    Toast.LENGTH_LONG
            ).show();
            launchSafely(PermissionManager.getAppDetailsSettingsIntent(this), null);
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshPermissionStatuses();
    }

    private void refreshPermissionStatuses() {
        applyBadge(statusOverlay, PermissionManager.canDrawOverlays(this), "Granted", "Required");
        applyBadge(statusNotifListener, PermissionManager.isNotificationListenerEnabled(this), "Granted", "Needed for Media/Notifs");
        applyBadge(statusPostNotif, PermissionManager.hasPostNotificationsPermission(this), "Granted", "Recommended");
        applyBadge(statusBatteryOpt, PermissionManager.isIgnoringBatteryOptimizations(this), "Unrestricted", "Optimized");
        applyBadge(statusAccessibility, PermissionManager.isAccessibilityOverlayEnabled(this), "Active (Full Pill Touch)", "Recommended");

        if (PermissionManager.hasPostNotificationsPermission(this)) {
            btnGrantPostNotif.setText("Allowed");
        } else {
            btnGrantPostNotif.setText("Allow Notifications");
        }
    }

    private void applyBadge(TextView view, boolean ok, String okText, String missingText) {
        view.setText(ok ? okText : missingText);
        view.setTextColor(ContextCompat.getColor(this, ok ? R.color.dyna_emerald : R.color.dyna_amber));
    }

    private void launchSafely(Intent primary, Intent fallback) {
        try {
            startActivity(primary);
        } catch (ActivityNotFoundException e) {
            if (fallback != null) {
                try {
                    startActivity(fallback);
                    return;
                } catch (ActivityNotFoundException ignored) {
                }
            }
            Toast.makeText(this, "Could not open system settings screen.", Toast.LENGTH_SHORT).show();
        }
    }
}
