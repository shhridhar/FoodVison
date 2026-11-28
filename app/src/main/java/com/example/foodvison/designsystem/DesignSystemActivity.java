package com.example.foodvison.designsystem;

import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.foodvison.R;
import com.example.foodvison.utils.EdgeToEdge;

/**
 * DesignSystemActivity — debug-only screen that showcases every
 * component in the dark glassmorphic design system over the
 * animated aurora background.
 *
 * HOW TO OPEN:
 *   From any Activity that is already running:
 *     startActivity(new Intent(this, DesignSystemActivity.class));
 *
 *   Or via ADB (no code change needed):
 *     adb shell am start -n com.example.foodvison/.designsystem.DesignSystemActivity
 *
 * This activity is declared in AndroidManifest.xml but is NOT
 * reachable from the normal user flow.  It is meant only for
 * developers to review the design system.
 */
public class DesignSystemActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_design_system);

        // ── Edge-to-edge ────────────────────────────────────────
        EdgeToEdge.apply(this, findViewById(android.R.id.content));

        // ── AvatarStack demos ───────────────────────────────────
        AvatarStack stack3 = findViewById(R.id.avatar_stack_3);
        if (stack3 != null) stack3.setCount(5);

        AvatarStack stack8 = findViewById(R.id.avatar_stack_8);
        if (stack8 != null) stack8.setCount(8);

        // ── GlowFab click demo ──────────────────────────────────
        GlowFab fab = findViewById(R.id.demo_fab);
        if (fab != null) {
            fab.setOnClickListener(new android.view.View.OnClickListener() {
                @Override
                public void onClick(android.view.View v) {
                    Toast.makeText(DesignSystemActivity.this,
                            "FAB tapped!", Toast.LENGTH_SHORT).show();
                }
            });
        }

        // ── FloatingBottomNav click demos ───────────────────────
        FloatingBottomNav nav = findViewById(R.id.bottom_nav);
        if (nav != null) {
            // Icon tap
            nav.setOnNavItemSelectedListener(
                new FloatingBottomNav.OnNavItemSelectedListener() {
                    @Override
                    public void onNavItemSelected(int index) {
                        String[] names = {"Home", "History", "Stats", "Profile"};
                        String label = (index >= 0 && index < names.length)
                                ? names[index] : "Unknown";
                        Toast.makeText(DesignSystemActivity.this,
                                label + " tapped",
                                Toast.LENGTH_SHORT).show();
                    }
                });

            // Centre button tap
            nav.setOnCenterClickListener(
                new FloatingBottomNav.OnCenterClickListener() {
                    @Override
                    public void onCenterClick() {
                        Toast.makeText(DesignSystemActivity.this,
                                "Centre FAB tapped!",
                                Toast.LENGTH_SHORT).show();
                    }
                });
        }
    }
}
