package com.dynapulse.island.ui.activities;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.splashscreen.SplashScreen;

import com.dynapulse.island.R;
import com.dynapulse.island.prefs.DynaPrefs;
import com.dynapulse.island.util.ThemeHelper;

/**
 * Branded splash screen routing to Onboarding on first launch or MainActivity thereafter.
 */
@SuppressLint("CustomSplashScreen")
public class SplashActivity extends AppCompatActivity {

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable routeRunnable = this::navigateNext;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        SplashScreen.installSplashScreen(this);
        ThemeHelper.applyActivityTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        View logoGroup = findViewById(R.id.splashLogoGroup);
        logoGroup.setAlpha(0f);
        logoGroup.setScaleX(0.92f);
        logoGroup.setScaleY(0.92f);
        logoGroup.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(420L)
                .start();

        View footer = findViewById(R.id.splashPrivacyFooter);
        if (footer != null) {
            footer.setAlpha(0f);
            footer.animate().alpha(1f).setDuration(420L).start();
        }

        handler.postDelayed(routeRunnable, 1100L);
    }

    private void navigateNext() {
        DynaPrefs prefs = new DynaPrefs(this);
        Class<?> next = prefs.isOnboardingCompleted() ? MainActivity.class : OnboardingActivity.class;
        startActivity(new Intent(this, next));
        finish();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(routeRunnable);
        super.onDestroy();
    }
}
