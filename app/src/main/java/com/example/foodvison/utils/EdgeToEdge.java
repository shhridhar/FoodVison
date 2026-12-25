package com.example.foodvison.utils;

import android.graphics.Color;
import android.view.View;
import android.view.Window;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

/**
 * EdgeToEdge — configures dark transparent system bars with light icons
 * and applies system-bar insets as padding on the root view.
 */
public final class EdgeToEdge {

    private EdgeToEdge() { }

    /**
     * Enables edge-to-edge with transparent dark bars and light icons
     * without adding automatic padding (for custom inset handling).
     */
    public static void configureSystemBars(AppCompatActivity activity) {
        Window window = activity.getWindow();
        WindowCompat.setDecorFitsSystemWindows(window, false);
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(Color.TRANSPARENT);

        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(window, window.getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(false);
            controller.setAppearanceLightNavigationBars(false);
        }
    }

    /**
     * Makes the activity edge-to-edge with light icons on dark bars
     * and applies system-bar insets as padding on the root view.
     */
    public static void apply(AppCompatActivity activity, View root) {
        configureSystemBars(activity);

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
