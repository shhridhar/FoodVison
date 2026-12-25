package com.example.foodvison.designsystem;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

import com.example.foodvison.utils.AnimHelper;

/**
 * AuroraBackgroundView — pre-renders 4 soft radial-gradient blobs into
 * small offscreen bitmaps once and draws them with zero per-frame allocations
 * (~30 fps cap). Respects the system "Remove animations" setting.
 */
public class AuroraBackgroundView extends View {

    private static final int   BLOB_COUNT    = 4;
    private static final int   BLOB_TEX_SIZE = 128;
    private static final int   BG_COLOR      = 0xFF0D0F14;
    private static final float SPEED         = 0.00018f;
    private static final float RADIUS_FACTOR = 0.62f;
    private static final long  FRAME_MS      = 33L; // ~30 fps for mid-range battery/smoothness

    private static final int[] BLOB_COLORS = {
            0x663B6CFF,   // blue
            0x557A4DFF,   // violet
            0x55FF4D6D,   // coral
            0x4D1FC8B8    // teal
    };

    private final float[] cx    = { 0.15f, 0.85f, 0.70f, 0.25f };
    private final float[] cy    = { 0.10f, 0.25f, 0.80f, 0.55f };
    private final float[] angle = { 0.3f,  1.8f,  3.5f,  5.1f };

    private final Bitmap[] blobTextures = new Bitmap[BLOB_COUNT];
    private final Paint    bitmapPaint  = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Matrix   drawMatrix   = new Matrix();

    private ValueAnimator driftAnimator;
    private long lastTickMs = 0L;

    public AuroraBackgroundView(Context ctx) {
        super(ctx);
        init();
    }

    public AuroraBackgroundView(Context ctx, AttributeSet attrs) {
        super(ctx, attrs);
        init();
    }

    public AuroraBackgroundView(Context ctx, AttributeSet attrs, int d) {
        super(ctx, attrs, d);
        init();
    }

    private void init() {
        // Pre-bake each radial gradient into a 128x128 bitmap once (zero GC in onDraw)
        float half = BLOB_TEX_SIZE / 2f;
        Paint bakePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        for (int i = 0; i < BLOB_COUNT; i++) {
            Bitmap bmp = Bitmap.createBitmap(
                    BLOB_TEX_SIZE, BLOB_TEX_SIZE, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            bakePaint.setShader(new RadialGradient(
                    half, half, half,
                    BLOB_COLORS[i], 0x00000000, Shader.TileMode.CLAMP));
            c.drawCircle(half, half, half, bakePaint);
            blobTextures[i] = bmp;
        }

        driftAnimator = ValueAnimator.ofFloat(0f, 1f);
        driftAnimator.setDuration(20000);
        driftAnimator.setRepeatCount(ValueAnimator.INFINITE);
        driftAnimator.setRepeatMode(ValueAnimator.RESTART);
        driftAnimator.setInterpolator(new LinearInterpolator());
        driftAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator anim) {
                long now = android.os.SystemClock.uptimeMillis();
                if (now - lastTickMs < FRAME_MS) return;
                lastTickMs = now;
                updatePositions();
                invalidate();
            }
        });
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        startIfAllowed();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (driftAnimator != null) {
            driftAnimator.cancel();
        }
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == VISIBLE) {
            startIfAllowed();
        } else if (driftAnimator != null) {
            driftAnimator.cancel();
        }
    }

    private void startIfAllowed() {
        if (!AnimHelper.areAnimationsEnabled(getContext())) {
            if (driftAnimator != null) driftAnimator.cancel();
            return;
        }
        if (driftAnimator != null && !driftAnimator.isStarted()) {
            driftAnimator.start();
        }
    }

    private void updatePositions() {
        for (int i = 0; i < BLOB_COUNT; i++) {
            cx[i] += (float) Math.cos(angle[i]) * SPEED;
            cy[i] += (float) Math.sin(angle[i]) * SPEED;

            if (cx[i] < -0.1f || cx[i] > 1.1f) {
                angle[i] = (float) (Math.PI - angle[i]);
            }
            if (cy[i] < -0.1f || cy[i] > 1.1f) {
                angle[i] = -angle[i];
            }
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        int w = getWidth();
        int h = getHeight();
        if (w == 0 || h == 0) return;

        canvas.drawColor(BG_COLOR);

        float diameter = w * RADIUS_FACTOR * 2f;
        float scale = diameter / BLOB_TEX_SIZE;
        float halfScaled = diameter / 2f;

        for (int i = 0; i < BLOB_COUNT; i++) {
            Bitmap bmp = blobTextures[i];
            if (bmp == null) continue;
            drawMatrix.reset();
            drawMatrix.postScale(scale, scale);
            drawMatrix.postTranslate(cx[i] * w - halfScaled, cy[i] * h - halfScaled);
            canvas.drawBitmap(bmp, drawMatrix, bitmapPaint);
        }
    }
}
