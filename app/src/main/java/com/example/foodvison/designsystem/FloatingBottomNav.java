package com.example.foodvison.designsystem;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;

import androidx.core.content.ContextCompat;

import com.example.foodvison.R;

/**
 * FloatingBottomNav — a rounded dark glass bar floating above the
 * bottom edge with 4 icon slots and a glowing centre button.
 *
 * Layout:  [Home]  [History]  (CenterFab)  [Stats]  [Profile]
 *
 * The centre button is a 56dp blue gradient circle with a white
 * camera icon and a blue glow.  It overlaps the top of the bar.
 *
 * Active icon = white with a small blue glow dot behind it.
 * Inactive icon = #6F7683.
 */
public class FloatingBottomNav extends FrameLayout {

    /** Callback when an icon slot is tapped (index 0-3). */
    public interface OnNavItemSelectedListener {
        void onNavItemSelected(int index);
    }

    /** Callback when the centre FAB is tapped. */
    public interface OnCenterClickListener {
        void onCenterClick();
    }

    // Icons: 0=Home, 1=History, 2=clock(stats), 3=Profile
    private static final int[] ICON_RES = {
            R.drawable.ic_home_ds,     // Home
            R.drawable.ic_clock_ds,    // History
            R.drawable.ic_home_ds,     // placeholder (unused — centre)
            R.drawable.ic_clock_ds,    // Stats (reuse clock)
            R.drawable.ic_person_ds    // Profile
    };

    // Actual 4 icon drawables used (skipping centre)
    private static final int[] NAV_ICONS = {
            R.drawable.ic_home_ds,
            R.drawable.ic_clock_ds,
            R.drawable.ic_stats_ds,
            R.drawable.ic_person_ds
    };

    private int activeIndex = 0;
    private OnNavItemSelectedListener navListener;
    private OnCenterClickListener centerListener;

    private final ImageView[] icons = new ImageView[4];
    private final View[] glowDots   = new View[4];

    private static final int COLOR_ACTIVE   = 0xFFF1F3F7;
    private static final int COLOR_INACTIVE = 0xFF6F7683;
    private static final int GLOW_DOT_COLOR = 0x664F8BFF;  // blue at 40 %

    // ── Constructors ────────────────────────────────────────────

    public FloatingBottomNav(Context ctx) {
        super(ctx);
        init(ctx, null);
    }

    public FloatingBottomNav(Context ctx, AttributeSet attrs) {
        super(ctx, attrs);
        init(ctx, attrs);
    }

    public FloatingBottomNav(Context ctx, AttributeSet attrs, int def) {
        super(ctx, attrs, def);
        init(ctx, attrs);
    }

    private void init(Context ctx, AttributeSet attrs) {
        float dp = ctx.getResources().getDisplayMetrics().density;

        if (attrs != null) {
            TypedArray ta = ctx.obtainStyledAttributes(attrs,
                    R.styleable.FloatingBottomNav);
            activeIndex = ta.getInt(
                    R.styleable.FloatingBottomNav_ds_activeIndex, 0);
            ta.recycle();
        }

        // ── Outer padding (floating margins) ────────────────────
        int marginH = (int) (16 * dp);
        int marginB = (int) (16 * dp);
        setPadding(marginH, 0, marginH, marginB);
        setClipToPadding(false);
        setClipChildren(false);

        // ── The bar itself ──────────────────────────────────────
        FrameLayout bar = new FrameLayout(ctx);
        bar.setClipChildren(false);

        // Dark glass bar background (rounded)
        GradientDrawable barBg = new GradientDrawable();
        barBg.setShape(GradientDrawable.RECTANGLE);
        barBg.setColor(0xE6171A21);  // ~90 % opacity dark surface
        barBg.setCornerRadius(32 * dp);
        barBg.setStroke((int) (1 * dp), 0x14FFFFFF);
        bar.setBackground(barBg);

        int barH = (int) (64 * dp);

        // ── Icon row inside the bar ─────────────────────────────
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        int iconSize = (int) (22 * dp);

        for (int slot = 0; slot < 5; slot++) {
            if (slot == 2) {
                // Centre spacer — the FAB floats over this
                View spacer = new View(ctx);
                LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(
                        0, 1, 1.2f);
                row.addView(spacer, spLp);
                continue;
            }

            // Map slot to icon index: 0,1 → 0,1 and 3,4 → 2,3
            final int iconIdx = slot < 2 ? slot : slot - 1;

            FrameLayout slotFrame = new FrameLayout(ctx);

            // Glow dot behind active icon
            View dot = new View(ctx);
            GradientDrawable dotBg = new GradientDrawable();
            dotBg.setShape(GradientDrawable.OVAL);
            dotBg.setColor(GLOW_DOT_COLOR);
            dot.setBackground(dotBg);
            int dotSize = (int) (32 * dp);
            FrameLayout.LayoutParams dotLp = new FrameLayout.LayoutParams(
                    dotSize, dotSize, Gravity.CENTER);
            slotFrame.addView(dot, dotLp);
            dot.setVisibility(iconIdx == activeIndex ? VISIBLE : INVISIBLE);
            glowDots[iconIdx] = dot;

            // Icon
            ImageView iv = new ImageView(ctx);
            iv.setImageResource(NAV_ICONS[iconIdx]);
            iv.setColorFilter(iconIdx == activeIndex
                    ? COLOR_ACTIVE : COLOR_INACTIVE);
            FrameLayout.LayoutParams ivLp = new FrameLayout.LayoutParams(
                    iconSize, iconSize, Gravity.CENTER);
            slotFrame.addView(iv, ivLp);
            icons[iconIdx] = iv;

            // Touch handling with scale animation
            slotFrame.setClickable(true);
            slotFrame.setFocusable(true);
            slotFrame.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    setActiveIndex(iconIdx);
                    if (navListener != null) {
                        navListener.onNavItemSelected(iconIdx);
                    }
                }
            });
            slotFrame.setOnTouchListener(new OnTouchListener() {
                @Override
                public boolean onTouch(View v, MotionEvent event) {
                    if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                        v.animate().scaleX(0.85f).scaleY(0.85f)
                                .setDuration(80).start();
                    } else if (event.getActionMasked() == MotionEvent.ACTION_UP
                            || event.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                        v.animate().scaleX(1f).scaleY(1f)
                                .setDuration(200)
                                .setInterpolator(new OvershootInterpolator(2f))
                                .start();
                    }
                    return false; // let onClick fire
                }
            });

            int slotPad = (int) (12 * dp);
            slotFrame.setPadding(slotPad, slotPad, slotPad, slotPad);

            LinearLayout.LayoutParams slotLp = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
            slotLp.gravity = Gravity.CENTER;
            row.addView(slotFrame, slotLp);
        }

        FrameLayout.LayoutParams rowLp = new FrameLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, barH);
        bar.addView(row, rowLp);

        // ── Centre FAB (overlaps bar top) ───────────────────────
        int fabSize = (int) (56 * dp);
        int glowBleed = (int) (12 * dp);
        int totalFab = fabSize + glowBleed * 2;

        CenterFab fab = new CenterFab(ctx);
        FrameLayout.LayoutParams fabLp = new FrameLayout.LayoutParams(
                totalFab, totalFab, Gravity.CENTER_HORIZONTAL | Gravity.TOP);
        fabLp.topMargin = -(int) (12 * dp); // overlap top of bar
        bar.addView(fab, fabLp);

        fab.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (centerListener != null) {
                    centerListener.onCenterClick();
                }
            }
        });

        // Add bar to this FrameLayout
        LayoutParams barLp = new LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        addView(bar, barLp);
    }

    // ── Public API ──────────────────────────────────────────────

    /** Set the active icon index (0-3). */
    public void setActiveIndex(int index) {
        activeIndex = index;
        for (int i = 0; i < 4; i++) {
            if (icons[i] != null) {
                icons[i].setColorFilter(
                        i == index ? COLOR_ACTIVE : COLOR_INACTIVE);
            }
            if (glowDots[i] != null) {
                glowDots[i].setVisibility(
                        i == index ? VISIBLE : INVISIBLE);
            }
        }
    }

    /** Register a listener for icon taps. */
    public void setOnNavItemSelectedListener(OnNavItemSelectedListener l) {
        navListener = l;
    }

    /** Register a listener for the centre FAB. */
    public void setOnCenterClickListener(OnCenterClickListener l) {
        centerListener = l;
    }

    // ── Inner class: glowing centre button ──────────────────────

    /**
     * A round blue gradient button with outer glow and press animation.
     * Draws a camera icon in white.
     */
    private static class CenterFab extends View {

        private final Paint glowPaint   = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint circlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        private static final int ACCENT_START = 0xFF4F8BFF;
        private static final int ACCENT_END   = 0xFF2F5BFF;
        private static final int GLOW_COLOR   = 0x664F8BFF; // 40 %

        private android.graphics.drawable.Drawable cameraIcon;

        CenterFab(Context ctx) {
            super(ctx);
            setClickable(true);
            setFocusable(true);
            cameraIcon = ContextCompat.getDrawable(ctx, R.drawable.ic_camera);
            if (cameraIcon != null) {
                cameraIcon.setTint(0xFFFFFFFF);
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            float dp = getContext().getResources().getDisplayMetrics().density;
            float fabR = 28 * dp; // 56dp / 2
            float glowR = fabR + 12 * dp;

            // 1. Outer glow
            glowPaint.setShader(new RadialGradient(
                    cx, cy, glowR,
                    GLOW_COLOR, 0x00000000,
                    Shader.TileMode.CLAMP));
            canvas.drawCircle(cx, cy, glowR, glowPaint);

            // 2. Gradient circle
            circlePaint.setShader(new LinearGradient(
                    cx - fabR, cy - fabR,
                    cx + fabR, cy + fabR,
                    ACCENT_START, ACCENT_END,
                    Shader.TileMode.CLAMP));
            canvas.drawCircle(cx, cy, fabR, circlePaint);

            // 3. Camera icon
            if (cameraIcon != null) {
                int iconSz = (int) (22 * dp);
                int l = (int) (cx - iconSz / 2f);
                int t = (int) (cy - iconSz / 2f);
                cameraIcon.setBounds(l, t, l + iconSz, t + iconSz);
                cameraIcon.draw(canvas);
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    animate().scaleX(0.85f).scaleY(0.85f)
                            .setDuration(80).start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    animate().scaleX(1f).scaleY(1f)
                            .setDuration(250)
                            .setInterpolator(new OvershootInterpolator(2f))
                            .start();
                    break;
            }
            return super.onTouchEvent(event);
        }
    }
}
