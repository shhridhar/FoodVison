package com.example.foodvison.activities;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.viewpager2.widget.ViewPager2;

import com.example.foodvison.R;
import com.example.foodvison.adapters.OnboardingAdapter;
import com.example.foodvison.utils.EdgeToEdge;

/**
 * OnboardingActivity — 3-page introduction shown on first launch.
 *
 * Features:
 *   - ViewPager2 with parallax (glass panel moves slower)
 *   - Pill-shaped page indicator (stretches for active page)
 *   - Skip button and Next / Get Started button
 *
 * Saves "onboarding_complete" in SharedPreferences when done.
 */
public class OnboardingActivity extends AppCompatActivity {

    private static final String PREFS = "foodvision_prefs";
    private static final int PAGE_COUNT = 3;

    private ViewPager2    viewPager;
    private LinearLayout  indicatorContainer;
    private TextView      btnSkip;
    private TextView      btnNext;

    /** The 3 indicator dot views */
    private View[] dots;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_onboarding);

        // Edge-to-edge
        EdgeToEdge.apply(this, findViewById(android.R.id.content));

        // ── Bind views ──────────────────────────────────────────
        viewPager          = findViewById(R.id.view_pager);
        indicatorContainer = findViewById(R.id.indicator_container);
        btnSkip            = findViewById(R.id.btn_skip);
        btnNext            = findViewById(R.id.btn_next);

        // ── Set up the pager adapter ────────────────────────────
        int[] illustrations = {
            R.drawable.bg_onboarding_illustration_1,
            R.drawable.bg_onboarding_illustration_2,
            R.drawable.bg_onboarding_illustration_3
        };
        String[] headlines = {
            "Scan Your Food",
            "Track Nutrition",
            "Achieve Your Goals"
        };
        String[] bodies = {
            "Point your camera at any meal and\nlet AI identify it instantly.",
            "Monitor calories, protein, carbs and\nfat against your daily goals.",
            "Get smart alerts when you\u2019re close\nto your targets."
        };

        OnboardingAdapter adapter =
                new OnboardingAdapter(illustrations, headlines, bodies);
        viewPager.setAdapter(adapter);

        // ── Parallax page transformer ───────────────────────────
        // The glass panel moves at 70% speed (slower than the text)
        viewPager.setPageTransformer(
                new ViewPager2.PageTransformer() {
            @Override
            public void transformPage(@NonNull View page, float position) {
                View glass = page.findViewWithTag("glass_panel");
                if (glass != null) {
                    glass.setTranslationX(
                            -position * page.getWidth() * 0.3f);
                }
            }
        });

        // ── Build page indicators ───────────────────────────────
        buildIndicators();

        // ── Page change listener ────────────────────────────────
        viewPager.registerOnPageChangeCallback(
                new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                updateIndicators(position);
                // Change button text on last page
                if (position == PAGE_COUNT - 1) {
                    btnNext.setText("Get Started");
                } else {
                    btnNext.setText("Next");
                }
            }
        });

        // ── Button clicks ───────────────────────────────────────
        btnNext.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int current = viewPager.getCurrentItem();
                if (current < PAGE_COUNT - 1) {
                    // Go to next page
                    viewPager.setCurrentItem(current + 1);
                } else {
                    // Last page → finish onboarding
                    finishOnboarding();
                }
            }
        });

        btnSkip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finishOnboarding();
            }
        });
    }

    /**
     * Creates 3 small dot views inside the indicator container.
     * The first one starts as active (wider pill).
     */
    private void buildIndicators() {
        dots = new View[PAGE_COUNT];
        int dotSize = dpToPx(8);
        int activeWidth = dpToPx(24);
        int margin = dpToPx(4);

        for (int i = 0; i < PAGE_COUNT; i++) {
            View dot = new View(this);
            LinearLayout.LayoutParams params;

            if (i == 0) {
                // Active: wider pill
                params = new LinearLayout.LayoutParams(
                        activeWidth, dotSize);
                dot.setBackgroundResource(R.drawable.bg_indicator_active);
            } else {
                // Inactive: small circle
                params = new LinearLayout.LayoutParams(dotSize, dotSize);
                dot.setBackgroundResource(R.drawable.bg_indicator_inactive);
            }

            params.setMargins(margin, 0, margin, 0);
            dot.setLayoutParams(params);
            indicatorContainer.addView(dot);
            dots[i] = dot;
        }
    }

    /**
     * Updates the indicators: active becomes a wider pill,
     * inactive ones become small circles.
     */
    private void updateIndicators(int activeIndex) {
        int dotSize = dpToPx(8);
        int activeWidth = dpToPx(24);

        for (int i = 0; i < PAGE_COUNT; i++) {
            ViewGroup.LayoutParams params = dots[i].getLayoutParams();

            if (i == activeIndex) {
                params.width = activeWidth;
                dots[i].setBackgroundResource(
                        R.drawable.bg_indicator_active);
            } else {
                params.width = dotSize;
                dots[i].setBackgroundResource(
                        R.drawable.bg_indicator_inactive);
            }

            dots[i].setLayoutParams(params);
        }
    }

    /**
     * Marks onboarding complete and navigates to LoginActivity.
     */
    private void finishOnboarding() {
        // Save flag
        SharedPreferences prefs =
                getSharedPreferences(PREFS, MODE_PRIVATE);
        prefs.edit()
                .putBoolean("onboarding_complete", true)
                .apply();

        // Go to login
        startActivity(new Intent(this, LoginActivity.class));
        finish();
    }

    /** Converts dp to pixels. */
    private int dpToPx(int dp) {
        float density = getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }
}
