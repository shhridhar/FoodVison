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

        // ── Edge-to-edge ────────────────────────────────────────
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);

        setContentView(R.layout.activity_main);

        // ── Apply window insets ─────────────────────────────────
        final android.view.View fragmentContainer =
                findViewById(R.id.fragment_container);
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
                        // Top padding = status bar height
                        v.setPadding(0, bars.top, 0, 0);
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

        // ── Set up the floating bottom nav ──────────────────────
        floatingNav = findViewById(R.id.floating_nav);

        // Icon taps → swap fragment
        floatingNav.setOnNavItemSelectedListener(
                new FloatingBottomNav.OnNavItemSelectedListener() {
            @Override
            public void onNavItemSelected(int index) {
                Fragment selected = null;
                switch (index) {
                    case 0: selected = new DashboardFragment(); break;
                    case 1: selected = new HistoryFragment();   break;
                    case 2: selected = new HistoryFragment();   break; // Stats → History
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
            getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.fragment_container,
                            new DashboardFragment())
                    .commit();
            floatingNav.setActiveIndex(0);
        }
    }
}
