package com.example.foodvison.utils;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

import androidx.core.app.NotificationCompat;

import com.example.foodvison.R;

/**
 * NotificationHelper.java — builds and shows diet-limit alerts.
 *
 * After every meal save, call checkAndNotify() with the day's
 * running totals and the user's targets.
 *
 * Rules (from PROJECT_SPEC §7):
 *   - Any nutrient >= WARNING_THRESHOLD_PERCENT of target  → warning notification
 *   - Any nutrient >= 100% of target → exceeded notification
 *   - Do NOT repeat the same alert for the same nutrient on the same day
 *
 * Uses SharedPreferences to track which alerts were already sent today.
 * The key format is "alert_<nutrient>_<threshold|100>_<yyyy-MM-dd>".
 */
public class NotificationHelper {

    // Channel ID registered with the system
    private static final String CHANNEL_ID   = "diet_alerts";
    private static final String CHANNEL_NAME = "Diet Alerts";

    // SharedPreferences file name
    private static final String PREFS_NAME = "diet_alert_prefs";

    // Base notification ID (we offset by nutrient index to avoid collisions)
    private static final int BASE_ID = 2000;

    /**
     * The warning threshold percentage.
     * When any nutrient reaches this % of the user's target, a warning
     * notification is shown.  Change this single constant to adjust the
     * threshold across the entire app.
     */
    public static final int WARNING_THRESHOLD_PERCENT = 90;

    // The four nutrients we track
    private static final String[] NUTRIENTS = {
            "Calories", "Protein", "Carbs", "Fat"
    };

    /**
     * Creates the notification channel (required for Android 8+).
     * Call this once from MainActivity.onCreate().
     */
    public static void createChannel(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
            );
            channel.setDescription(
                    "Alerts when daily nutrient limits are near or exceeded");

            NotificationManager manager =
                    context.getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    /**
     * Checks all four nutrients and fires notifications where needed.
     *
     * @param context    any Context (Activity, Fragment, etc.)
     * @param eatenCal   today's total calories eaten
     * @param eatenProt  today's total protein eaten (g)
     * @param eatenCarb  today's total carbs eaten (g)
     * @param eatenFat   today's total fat eaten (g)
     * @param targetCal  user's daily calorie target
     * @param targetProt user's daily protein target (g)
     * @param targetCarb user's daily carbs target (g)
     * @param targetFat  user's daily fat target (g)
     * @param todayStr   today's date as "yyyy-MM-dd" (used as prefs key)
     */
    public static void checkAndNotify(Context context,
                                      double eatenCal, double eatenProt,
                                      double eatenCarb, double eatenFat,
                                      int targetCal, int targetProt,
                                      int targetCarb, int targetFat,
                                      String todayStr) {

        double[] eaten   = { eatenCal,  eatenProt,  eatenCarb,  eatenFat  };
        int[]    targets = { targetCal, targetProt, targetCarb, targetFat };

        SharedPreferences prefs =
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);

        for (int i = 0; i < NUTRIENTS.length; i++) {
            if (targets[i] <= 0) continue;  // skip if target not set

            double pct = (eaten[i] / targets[i]) * 100.0;

            // ── 100% check (exceeded) ───────────────────────────
            if (pct >= 100) {
                String key = "alert_" + NUTRIENTS[i] + "_100_" + todayStr;
                if (!prefs.getBoolean(key, false)) {
                    showNotification(context,
                            "\uD83D\uDEAB " + NUTRIENTS[i] + " Limit Exceeded!",
                            "You've exceeded your daily "
                                    + NUTRIENTS[i] + " limit!",
                            BASE_ID + i * 10 + 2);
                    prefs.edit().putBoolean(key, true).apply();
                }
            }
            // ── Warning threshold check ─────────────────────────
            else if (pct >= WARNING_THRESHOLD_PERCENT) {
                String key = "alert_" + NUTRIENTS[i] + "_"
                        + WARNING_THRESHOLD_PERCENT + "_" + todayStr;
                if (!prefs.getBoolean(key, false)) {
                    showNotification(context,
                            "⚠️ " + NUTRIENTS[i] + " Warning",
                            "You've reached " + WARNING_THRESHOLD_PERCENT
                                    + "% of your daily "
                                    + NUTRIENTS[i] + " target.",
                            BASE_ID + i * 10 + 1);
                    prefs.edit().putBoolean(key, true).apply();
                }
            }
        }
    }

    /**
     * Builds and posts a single notification.
     */
    private static void showNotification(Context context,
                                          String title,
                                          String message,
                                          int notifId) {
        NotificationCompat.Builder builder = new NotificationCompat.Builder(
                context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_dashboard)  // reuse an existing icon
                .setContentTitle(title)
                .setContentText(message)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true);

        NotificationManager manager = (NotificationManager)
                context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) {
            manager.notify(notifId, builder.build());
        }
    }
}
