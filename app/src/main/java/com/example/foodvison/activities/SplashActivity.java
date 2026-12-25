package com.example.foodvison.activities;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import androidx.appcompat.app.AppCompatActivity;

import com.example.foodvison.R;
import com.example.foodvison.utils.AnimHelper;
import com.example.foodvison.utils.EdgeToEdge;
import com.google.firebase.auth.FirebaseAuth;

/**
 * SplashActivity — the first screen the user sees.
 *
 * Animation sequence:
 *   1. Aurora fades in automatically (AuroraBackgroundView).
 *   2. App name fades in + slides up.
 *   3. Subtitle fades in.
 *   4. Blue glow pulses once.
 *   5. Navigate to Onboarding, Login, or Main based on state.
 *
 * Navigation logic:
 *   - First launch → OnboardingActivity
 *   - Already signed in → MainActivity
 *   - Otherwise → LoginActivity
 */
public class SplashActivity extends AppCompatActivity {

    /** SharedPreferences file name */
    private static final String PREFS = "foodvision_prefs";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        // Edge-to-edge immersive
        EdgeToEdge.apply(this, findViewById(android.R.id.content));

        // ── References to animated views ────────────────────────
        final View glow       = findViewById(R.id.glow);
        final View tvAppName  = findViewById(R.id.tv_app_name);
        final View tvSubtitle = findViewById(R.id.tv_subtitle);

        // Respect system "remove animations" setting
        if (!AnimHelper.areAnimationsEnabled(this)) {
            glow.setAlpha(0.5f);
            tvAppName.setAlpha(1f);
            tvAppName.setTranslationY(0f);
            tvSubtitle.setAlpha(1f);
            tvAppName.postDelayed(new Runnable() {
                @Override
                public void run() {
                    navigateNext();
                }
            }, 400);
            return;
        }

        // ── Start animation after 300 ms ────────────────────────
        tvAppName.postDelayed(new Runnable() {
            @Override
            public void run() {
                animateIn(glow, tvAppName, tvSubtitle);
            }
        }, 300);
    }

    /**
     * Runs the splash animations in sequence, then navigates.
     */
    private void animateIn(final View glow,
                           final View tvName,
                           final View tvSub) {

        // 1. App name: fade in + slide up (800 ms)
        tvName.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(800)
                .setInterpolator(new DecelerateInterpolator())
                .start();

        // 2. Subtitle: fade in after 500 ms (600 ms duration)
        tvSub.postDelayed(new Runnable() {
            @Override
            public void run() {
                tvSub.animate()
                        .alpha(1f)
                        .setDuration(600)
                        .start();
            }
        }, 500);

        // 3. Glow: fade in after 700 ms, then pulse once
        glow.postDelayed(new Runnable() {
            @Override
            public void run() {
                glow.animate()
                        .alpha(0.6f)
                        .setDuration(600)
                        .withEndAction(new Runnable() {
                            @Override
                            public void run() {
                                // Pulse: dim then brighten
                                glow.animate()
                                        .alpha(0.25f)
                                        .setDuration(400)
                                        .withEndAction(new Runnable() {
                                            @Override
                                            public void run() {
                                                glow.animate()
                                                        .alpha(0.5f)
                                                        .setDuration(400)
                                                        .withEndAction(new Runnable() {
                                                            @Override
                                                            public void run() {
                                                                navigateNext();
                                                            }
                                                        })
                                                        .start();
                                            }
                                        })
                                        .start();
                            }
                        })
                        .start();
            }
        }, 700);
    }

    /**
     * Decides where to go next and starts that activity.
     */
    private void navigateNext() {
        SharedPreferences prefs =
                getSharedPreferences(PREFS, MODE_PRIVATE);
        boolean onboardingDone =
                prefs.getBoolean("onboarding_complete", false);

        Intent target;

        if (!onboardingDone) {
            // First launch → show onboarding
            target = new Intent(this, OnboardingActivity.class);
        } else {
            // Check if the user is already signed in
            FirebaseAuth auth;
            try {
                auth = FirebaseAuth.getInstance();
            } catch (Exception e) {
                auth = null;
            }

            if (auth != null && auth.getCurrentUser() != null) {
                // Signed in → go to main screen
                target = new Intent(this, MainActivity.class);
            } else {
                // Not signed in → show login
                target = new Intent(this, LoginActivity.class);
            }
        }

        startActivity(target);
        finish(); // Remove splash from back stack
    }
}
