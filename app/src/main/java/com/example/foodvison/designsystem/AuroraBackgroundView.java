package com.example.foodvison.designsystem;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

/**
 * AuroraBackgroundView — draws 4 large bright radial-gradient colour
 * blobs on a near-black canvas.  They drift very slowly so the
 * background feels alive without distracting the user.
 *
 * Blob colours at 30-40 % alpha so the glow is clearly visible
 * on the dark #0D0F14 background.
 */
public class AuroraBackgroundView extends View {

    // ── Blob definitions ────────────────────────────────────────
    private static final int BLOB_COUNT = 4;

    // Blob colours at ~30-40 % opacity (ARGB)
    // Blue, Violet, Red/coral, Teal
    private static final int[] BLOB_COLORS = {
            0x663B6CFF,   // blue    ~40 %
            0x557A4DFF,   // violet  ~33 %
            0x55FF4D6D,   // coral   ~33 %
            0x4D1FC8B8    // teal    ~30 %
    };

    // Near-black background
    private static final int BG_COLOR = 0xFF0D0F14;

    // Current centre positions (normalised 0-1)
    private final float[] cx = { 0.15f, 0.85f, 0.70f, 0.25f };
    private final float[] cy = { 0.10f, 0.25f, 0.80f, 0.55f };

    // Movement direction per blob (radians)
    private final float[] angle = { 0.3f, 1.8f, 3.5f, 5.1f };

    // Speed in normalised units per animation frame
    private static final float SPEED = 0.00010f;

    // Radius multiplier relative to view width
    private static final float RADIUS_FACTOR = 0.60f;

    private final Paint blobPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private ValueAnimator driftAnimator;

    // ── Constructors ────────────────────────────────────────────

    public AuroraBackgroundView(Context ctx) {
        super(ctx);
        init();
    }

    public AuroraBackgroundView(Context ctx, android.util.AttributeSet attrs) {
        super(ctx, attrs);
        init();
    }

    public AuroraBackgroundView(Context ctx, android.util.AttributeSet attrs, int d) {
        super(ctx, attrs, d);
        init();
    }

    private void init() {
        // Start the slow drift animation (infinite, ~60 fps)
        driftAnimator = ValueAnimator.ofFloat(0f, 1f);
        driftAnimator.setDuration(20000);               // one cycle = 20 s
        driftAnimator.setRepeatCount(ValueAnimator.INFINITE);
        driftAnimator.setRepeatMode(ValueAnimator.RESTART);
        driftAnimator.setInterpolator(new LinearInterpolator());
        driftAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator anim) {
                updatePositions();
                invalidate();
            }
        });
    }

    // ── Lifecycle ───────────────────────────────────────────────

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (driftAnimator != null && !driftAnimator.isStarted()) {
            driftAnimator.start();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (driftAnimator != null) {
            driftAnimator.cancel();
        }
    }

    // ── Position update ─────────────────────────────────────────

    private void updatePositions() {
        for (int i = 0; i < BLOB_COUNT; i++) {
            cx[i] += (float) Math.cos(angle[i]) * SPEED;
            cy[i] += (float) Math.sin(angle[i]) * SPEED;

            // Bounce softly when a blob drifts near the edge
            if (cx[i] < -0.1f || cx[i] > 1.1f) {
                angle[i] = (float) (Math.PI - angle[i]);
            }
            if (cy[i] < -0.1f || cy[i] > 1.1f) {
                angle[i] = -angle[i];
            }
        }
    }

    // ── Drawing ─────────────────────────────────────────────────

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        int w = getWidth();
        int h = getHeight();
        if (w == 0 || h == 0) return;

        // Fill the dark background
        canvas.drawColor(BG_COLOR);

        float radius = w * RADIUS_FACTOR;

        // Draw each blob as a radial gradient circle
        for (int i = 0; i < BLOB_COUNT; i++) {
            float px = cx[i] * w;
            float py = cy[i] * h;

            // Radial gradient: blob colour at centre → transparent at edge
            RadialGradient gradient = new RadialGradient(
                    px, py, radius,
                    BLOB_COLORS[i],    // centre (30-40 % alpha)
                    0x00000000,        // edge: fully transparent
                    Shader.TileMode.CLAMP
            );
            blobPaint.setShader(gradient);
            canvas.drawCircle(px, py, radius, blobPaint);
        }
    }
}
