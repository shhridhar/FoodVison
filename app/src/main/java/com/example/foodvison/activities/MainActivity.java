package com.example.foodvison.activities;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;

import com.example.foodvison.R;
import com.example.foodvison.designsystem.FloatingBottomNav;
import com.example.foodvison.fragments.DashboardFragment;
import com.example.foodvison.fragments.HistoryFragment;
import com.example.foodvison.fragments.ProfileFragment;
import com.example.foodvison.fragments.StatsFragment;
import com.example.foodvison.utils.EdgeToEdge;
import com.example.foodvison.utils.NotificationHelper;

/**
 * MainActivity — the main hub of the app.
 *
 * Uses FloatingBottomNav (custom dark glass bar) with 4 icon slots
 * and a glowing centre camera button.
 *
 * Icon mapping:
 *   0 = Home (Dashboard)
 *   1 = History
 *   2 = Stats  (opens History for now)
 *   3 = Profile
 *
 * Centre button → CaptureActivity.
 *
 * Edge-to-edge: status bar and navigation bar are transparent.
 * Content gets proper inset padding.
 */
public class MainActivity extends AppCompatActivity {

    private static final int REQ_NOTIFICATION_PERMISSION = 1001;

    private FloatingBottomNav floatingNav;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // ── Edge-to-edge with dark bars + light icons ───────────
        EdgeToEdge.configureSystemBars(this);

        setContentView(R.layout.activity_main);

        // ── Set up the floating bottom nav ──────────────────────
        floatingNav = findViewById(R.id.floating_nav);

        // ── Apply window insets (top bar + nav bar clearance) ───
        final android.view.View fragmentContainer =
                findViewById(R.id.fragment_container);
        final float dp = getResources().getDisplayMetrics().density;
        ViewCompat.setOnApplyWindowInsetsListener(
                fragmentContainer,
                new androidx.core.view.OnApplyWindowInsetsListener() {
                    @NonNull
                    @Override
                    public WindowInsetsCompat onApplyWindowInsets(
                            @NonNull android.view.View v,
                            @NonNull WindowInsetsCompat insets) {
                        Insets bars = insets.getInsets(
                                WindowInsetsCompat.Type.systemBars());
                        v.setPadding(bars.left, bars.top, bars.right, 0);
                        if (floatingNav != null) {
                            int padH = (int) (16 * dp);
                            int padB = bars.bottom + (int) (16 * dp);
                            floatingNav.setPadding(padH, 0, padH, padB);
                        }
                        return insets;
                    }
                });

        // ── Notification channel + permission ───────────────────
        NotificationHelper.createChannel(this);
        if (Build.VERSION.SDK_INT >= 33) {
            if (ContextCompat.checkSelfPermission(this,
                    Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{ Manifest.permission.POST_NOTIFICATIONS },
                        REQ_NOTIFICATION_PERMISSION);
            }
        }

        // Icon taps → swap fragment
        floatingNav.setOnNavItemSelectedListener(
                new FloatingBottomNav.OnNavItemSelectedListener() {
            @Override
            public void onNavItemSelected(int index) {
                Fragment selected = null;
                switch (index) {
                    case 0: selected = new DashboardFragment(); break;
                    case 1: selected = new HistoryFragment();   break;
                    case 2: selected = new StatsFragment();     break;
                    case 3: selected = new ProfileFragment();   break;
                }
                if (selected != null) {
                    getSupportFragmentManager()
                            .beginTransaction()
                            .replace(R.id.fragment_container, selected)
                            .commit();
                }
            }
        });

        // Centre FAB → CaptureActivity
        floatingNav.setOnCenterClickListener(
                new FloatingBottomNav.OnCenterClickListener() {
            @Override
            public void onCenterClick() {
                startActivity(new Intent(MainActivity.this,
                        CaptureActivity.class));
            }
        });

        // Show Dashboard by default
        if (savedInstanceState == null) {
            openTab(0);
        }
    }

    /** Switches the active bottom-nav tab and fragment cleanly. */
    public void openTab(int index) {
        Fragment selected = null;
        switch (index) {
            case 0: selected = new DashboardFragment(); break;
            case 1: selected = new HistoryFragment();   break;
            case 2: selected = new StatsFragment();     break;
            case 3: selected = new ProfileFragment();   break;
        }
        if (selected != null) {
            getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.fragment_container, selected)
                    .commit();
            if (floatingNav != null) {
                floatingNav.setActiveIndex(index);
            }
        }
    }
}
