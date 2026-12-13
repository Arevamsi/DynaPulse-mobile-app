package com.dynapulse.island.ui.activities;

import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.dynapulse.island.R;
import com.dynapulse.island.util.ThemeHelper;
import com.google.android.material.appbar.MaterialToolbar;

/**
 * Displays DynaPulse's transparent, offline-first privacy policy inside the app.
 */
public class PrivacyPolicyActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeHelper.applyActivityTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_privacy_policy);

        MaterialToolbar toolbar = findViewById(R.id.toolbarPrivacy);
        toolbar.setNavigationOnClickListener(v -> finish());

        TextView content = findViewById(R.id.txtPrivacyContent);
        content.setText(
                "DynaPulse Privacy Policy\n\n"
                        + "1. Offline & Local-Only Processing\n"
                        + "DynaPulse does not request the INTERNET permission and does not contain analytics, ad SDKs, or telemetry trackers. All processing occurs strictly on your device.\n\n"
                        + "2. Notification Access & Privacy\n"
                        + "When you grant Notification Access, DynaPulse reads active notifications and media playback metadata in volatile memory (RAM) solely to render the Dynamic Island pill. Notification content is never written to disk, logged, or transmitted. Sensitive and lock-screen notifications are redacted automatically, and you can disable previews anytime in Settings.\n\n"
                        + "3. Camera Cutout Interaction\n"
                        + "DynaPulse never requests camera permission and never activates the front or rear camera hardware. Cutout alignment relies solely on Android's DisplayCutout geometric bounds and touch events on the floating overlay view.\n\n"
                        + "4. Local Preferences\n"
                        + "Your visual customization settings (pill dimensions, theme, toggles) are stored locally in Android SharedPreferences.\n\n"
                        + "5. User Control\n"
                        + "You may disable the overlay, revoke Notification Access, or uninstall DynaPulse at any time from Android Settings.\n\n"
                        + "6. Author & Publisher\n"
                        + "Published and authored by Are Vamsikrishna."
        );
    }
}
