package com.example.foodvison.designsystem;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.OvershootInterpolator;

import androidx.core.content.ContextCompat;

import com.example.foodvison.R;

/**
 * GlowFab — round blue-gradient button with a white icon, an outer
 * blue glow, and a press-scale animation.
 *
 * The glow is painted as a larger RadialGradient circle behind the
 * main button — cheap, no bitmap blur needed.
 */
public class GlowFab extends View {

    private final Paint glowPaint   = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint circlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private int   accentStart, accentEnd, glowColor;
    private float fabRadius;
    private float glowExtra;
    private Drawable icon;

    // ── Constructors ────────────────────────────────────────────

    public GlowFab(Context ctx) {
        super(ctx);
        init(ctx);
    }

    public GlowFab(Context ctx, AttributeSet attrs) {
        super(ctx, attrs);
        init(ctx);
    }

    public GlowFab(Context ctx, AttributeSet attrs, int defStyle) {
        super(ctx, attrs, defStyle);
        init(ctx);
    }

    private void init(Context ctx) {
        accentStart = ContextCompat.getColor(ctx, R.color.ds_accent_start);
        accentEnd   = ContextCompat.getColor(ctx, R.color.ds_accent_end);
        glowColor   = ContextCompat.getColor(ctx, R.color.ds_accent_glow);

        glowExtra = ctx.getResources()
                .getDimension(R.dimen.ds_fab_glow_extra);

        icon = ContextCompat.getDrawable(ctx, R.drawable.ic_plus_ds);
        if (icon != null) {
            icon.setTint(0xFFFFFFFF);
        }

        // Clickable
        setClickable(true);
        setFocusable(true);
    }

    // ── Measurement ─────────────────────────────────────────────

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int size = (int) getContext().getResources()
                .getDimension(R.dimen.ds_fab_size);
        // Add glow bleed
        int total = size + (int) (glowExtra * 2);
        setMeasuredDimension(total, total);
    }

    // ── Drawing ─────────────────────────────────────────────────

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        float cx = getWidth()  / 2f;
        float cy = getHeight() / 2f;
        fabRadius = (getWidth() - glowExtra * 2) / 2f;

        // 1. Outer glow
        glowPaint.setShader(new RadialGradient(
                cx, cy, fabRadius + glowExtra,
                glowColor, 0x00000000,
                Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, fabRadius + glowExtra, glowPaint);

        // 2. Gradient circle
        circlePaint.setShader(new LinearGradient(
                cx - fabRadius, cy - fabRadius,
                cx + fabRadius, cy + fabRadius,
                accentStart, accentEnd,
                Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, fabRadius, circlePaint);

        // 3. Icon centred
        if (icon != null) {
            int iconSize = (int) (24 * getContext().getResources()
                    .getDisplayMetrics().density);
            int left = (int) (cx - iconSize / 2f);
            int top  = (int) (cy - iconSize / 2f);
            icon.setBounds(left, top, left + iconSize, top + iconSize);
            icon.draw(canvas);
        }
    }

    // ── Press animation ─────────────────────────────────────────

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                animateScale(0.88f, 100);
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                animateScale(1.0f, 250);
                break;
        }
        return super.onTouchEvent(event);
    }

    private void animateScale(float target, int duration) {
        ObjectAnimator sx = ObjectAnimator.ofFloat(this, "scaleX", target);
        ObjectAnimator sy = ObjectAnimator.ofFloat(this, "scaleY", target);
        AnimatorSet set = new AnimatorSet();
        set.playTogether(sx, sy);
        set.setDuration(duration);
        if (target >= 1.0f) {
            set.setInterpolator(new OvershootInterpolator(2f));
        }
        set.start();
    }
}
