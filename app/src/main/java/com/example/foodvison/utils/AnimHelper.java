package com.example.foodvison.utils;

import android.animation.ValueAnimator;
import android.content.Context;
import android.os.Build;
import android.provider.Settings;

/**
 * AnimHelper — checks whether system animations are enabled
 * ("Remove animations" accessibility toggle / animator duration scale).
 */
public final class AnimHelper {

    private AnimHelper() { }

    public static boolean areAnimationsEnabled(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return ValueAnimator.areAnimatorsEnabled();
        }
        if (context == null) return true;
        float scale = Settings.Global.getFloat(
                context.getContentResolver(),
                Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
        return scale > 0f;
    }
}
