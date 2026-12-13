package com.dynapulse.island.ui.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.dynapulse.island.R;
import com.dynapulse.island.prefs.DynaPrefs;
import com.dynapulse.island.util.ThemeHelper;
import com.google.android.material.button.MaterialButton;

/**
 * 3-step onboarding & upfront permission disclosure screen.
 */
public class OnboardingActivity extends AppCompatActivity {

    private int step = 0;

    private TextView titleView;
    private TextView bodyView;
    private TextView stepIndicator;
    private View disclosureCard;
    private MaterialButton btnNext;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeHelper.applyActivityTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_onboarding);

        titleView = findViewById(R.id.onboardingTitle);
        bodyView = findViewById(R.id.onboardingBody);
        stepIndicator = findViewById(R.id.onboardingStepIndicator);
        disclosureCard = findViewById(R.id.onboardingDisclosureCard);
        btnNext = findViewById(R.id.btnOnboardingNext);

        findViewById(R.id.btnSkipOnboarding).setOnClickListener(v -> finishOnboarding());
        findViewById(R.id.btnOnboardingGrantOverlay).setOnClickListener(v ->
                startActivity(new Intent(this, PermissionsActivity.class))
        );
        btnNext.setOnClickListener(v -> {
            if (step < 2) {
                step++;
                renderStep();
            } else {
                finishOnboarding();
            }
        });

        renderStep();
    }

    private void renderStep() {
        if (step == 0) {
            titleView.setText(R.string.onboarding_welcome_title);
            bodyView.setText(R.string.onboarding_welcome_body);
            stepIndicator.setText("Step 1 of 3");
            disclosureCard.setVisibility(View.GONE);
            btnNext.setText(R.string.get_started);
        } else if (step == 1) {
            titleView.setText(R.string.onboarding_privacy_title);
            bodyView.setText(R.string.onboarding_privacy_body);
            stepIndicator.setText("Step 2 of 3");
            disclosureCard.setVisibility(View.VISIBLE);
            btnNext.setText(R.string.get_started);
        } else {
            titleView.setText(R.string.onboarding_ready_title);
            bodyView.setText(R.string.onboarding_ready_body);
            stepIndicator.setText("Step 3 of 3");
            disclosureCard.setVisibility(View.VISIBLE);
            btnNext.setText(R.string.launch_dynapulse);
        }
    }

    private void finishOnboarding() {
        new DynaPrefs(this).setOnboardingCompleted(true);
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }
}
