package com.example.foodvison.utils;

import android.view.View;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

/**
 * EdgeToEdge — helper to make an activity draw behind system bars.
 *
 * Call {@link #apply(AppCompatActivity, View)} in onCreate after
 * setContentView.  The given root view receives top and bottom
 * padding equal to the status bar and navigation bar heights.
 */
public final class EdgeToEdge {

    private EdgeToEdge() { } // utility class

    /**
     * Makes the activity edge-to-edge and applies system-bar
     * insets as padding on the root view.
     */
    public static void apply(AppCompatActivity activity, View root) {
        // Let the app draw behind status and nav bars
        WindowCompat.setDecorFitsSystemWindows(
                activity.getWindow(), false);

        // Apply insets as padding
        ViewCompat.setOnApplyWindowInsetsListener(root,
                new androidx.core.view.OnApplyWindowInsetsListener() {
                    @NonNull
                    @Override
                    public WindowInsetsCompat onApplyWindowInsets(
                            @NonNull View v,
                            @NonNull WindowInsetsCompat insets) {
                        Insets bars = insets.getInsets(
                                WindowInsetsCompat.Type.systemBars());
                        v.setPadding(
                                bars.left, bars.top,
                                bars.right, bars.bottom);
                        return insets;
                    }
                });
    }
}
