package com.example.foodvison.utils;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.example.foodvison.R;

/**
 * NotificationHelper.java — builds and shows diet-limit alerts.
 *
 * Uses design-system accent blue icon, concise title/text,
 * single WARNING_THRESHOLD_PERCENT constant, and Profile toggle setting.
 */
public class NotificationHelper {

    private static final String CHANNEL_ID   = "diet_alerts";
    private static final String CHANNEL_NAME = "Diet Alerts";

    public static final String PREFS_NAME = "diet_alert_prefs";
    public static final String KEY_NOTIFICATIONS_ENABLED = "notifications_enabled";

    private static final int BASE_ID = 2000;

    /** Single source of truth for the near-limit percentage threshold. */
    public static final int WARNING_THRESHOLD_PERCENT = 90;

    private static final String[] NUTRIENTS = {
            "Calories", "Protein", "Carbs", "Fat"
    };

    public static void createChannel(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
            );
            channel.setDescription("Alerts when daily nutrient limits are near or crossed");

            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    public static boolean isNotificationsEnabled(Context context) {
        SharedPreferences prefs =
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        return prefs.getBoolean(KEY_NOTIFICATIONS_ENABLED, true);
    }

    public static void setNotificationsEnabled(Context context, boolean enabled) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_NOTIFICATIONS_ENABLED, enabled)
                .apply();
    }

    public static void checkAndNotify(Context context,
                                      double eatenCal, double eatenProt,
                                      double eatenCarb, double eatenFat,
                                      int targetCal, int targetProt,
                                      int targetCarb, int targetFat,
                                      String todayStr) {
        SharedPreferences prefs =
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        if (!prefs.getBoolean(KEY_NOTIFICATIONS_ENABLED, true)) {
            return;
        }

        double[] eaten   = { eatenCal,  eatenProt,  eatenCarb,  eatenFat  };
        int[]    targets = { targetCal, targetProt, targetCarb, targetFat };

        for (int i = 0; i < NUTRIENTS.length; i++) {
            if (targets[i] <= 0) continue;

            double pct = (eaten[i] / targets[i]) * 100.0;

            if (pct >= 100.0) {
                String key = "alert_" + NUTRIENTS[i] + "_100_" + todayStr;
                if (!prefs.getBoolean(key, false)) {
                    showNotification(context,
                            NUTRIENTS[i] + " limit crossed",
                            "Over 100% of today's target.",
                            BASE_ID + i * 10 + 2);
                    prefs.edit().putBoolean(key, true).apply();
                }
            } else if (pct >= WARNING_THRESHOLD_PERCENT) {
                String key = "alert_" + NUTRIENTS[i] + "_"
                        + WARNING_THRESHOLD_PERCENT + "_" + todayStr;
                if (!prefs.getBoolean(key, false)) {
                    showNotification(context,
                            "Near " + NUTRIENTS[i] + " limit",
                            WARNING_THRESHOLD_PERCENT + "% of today's target used.",
                            BASE_ID + i * 10 + 1);
                    prefs.edit().putBoolean(key, true).apply();
                }
            }
        }
    }

    private static void showNotification(Context context,
                                         String title,
                                         String message,
                                         int notifId) {
        int accentBlue = ContextCompat.getColor(context, R.color.ds_accent_start);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(
                context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notif_food)
                .setColor(accentBlue)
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
