package com.example.foodvison.designsystem;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.widget.FrameLayout;

import com.example.foodvison.R;

/**
 * GlassPanel — translucent frosted-glass container.
 *
 * Visual recipe (NO RenderEffect — children stay perfectly sharp):
 *   1. Gradient fill: slightly lighter at the top, darker at the bottom,
 *      at ~75 % opacity so the aurora shows through faintly.
 *   2. 1 px top-left border highlight (white at ~8 %).
 *   3. Faint inner highlight line near the top.
 *   4. 24 dp rounded corners.
 *
 * Child views (text, icons) are NEVER blurred.
 */
public class GlassPanel extends FrameLayout {

    // Paints
    private final Paint fillPaint      = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint    = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint highlightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect           = new RectF();
    private final RectF insetRect      = new RectF();

    private float cornerRadius;

    // Colours (hardcoded for reliability — match ds tokens)
    private static final int FILL_TOP    = 0xC0232732; // slightly lighter, ~75 % alpha
    private static final int FILL_BOTTOM = 0xC0171A21; // darker bottom, ~75 % alpha
    private static final int BORDER      = 0x14FFFFFF;  // white at ~8 %
    private static final int HIGHLIGHT   = 0x0AFFFFFF;  // inner glow at ~4 %

    // ── Constructors ────────────────────────────────────────────

    public GlassPanel(Context ctx) {
        super(ctx);
        init(ctx, null);
    }

    public GlassPanel(Context ctx, AttributeSet attrs) {
        super(ctx, attrs);
        init(ctx, attrs);
    }

    public GlassPanel(Context ctx, AttributeSet attrs, int defStyle) {
        super(ctx, attrs, defStyle);
        init(ctx, attrs);
    }

    private void init(Context ctx, AttributeSet attrs) {
        // Allow drawing below children on a ViewGroup
        setWillNotDraw(false);

        cornerRadius = ctx.getResources()
                .getDimension(R.dimen.ds_corner_card); // 24dp

        // Consume the ds_blurRadius attr so old XML doesn't crash
        if (attrs != null) {
            TypedArray ta = ctx.obtainStyledAttributes(attrs,
                    R.styleable.GlassPanel);
            ta.recycle();
        }

        // Fill paint — gradient is set in onSizeChanged
        fillPaint.setStyle(Paint.Style.FILL);

        // Border paint — thin white stroke
        borderPaint.setColor(BORDER);
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(
                ctx.getResources().getDimension(R.dimen.ds_border_width));

        // Inner highlight — a thinner, softer stroke inset slightly
        highlightPaint.setColor(HIGHLIGHT);
        highlightPaint.setStyle(Paint.Style.STROKE);
        highlightPaint.setStrokeWidth(
                ctx.getResources().getDimension(R.dimen.ds_border_width));
    }

    // ── Size change — rebuild gradient ──────────────────────────

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        if (w > 0 && h > 0) {
            // Top-to-bottom gradient fill
            fillPaint.setShader(new LinearGradient(
                    0, 0, 0, h,
                    FILL_TOP, FILL_BOTTOM,
                    Shader.TileMode.CLAMP));
        }
    }

    // ── Drawing ─────────────────────────────────────────────────

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        rect.set(0, 0, w, h);

        // 1. Translucent gradient fill
        canvas.drawRoundRect(rect, cornerRadius, cornerRadius, fillPaint);

        // 2. Outer border (1px)
        canvas.drawRoundRect(rect, cornerRadius, cornerRadius, borderPaint);

        // 3. Inner highlight — inset by 1px so it's inside the border
        float inset = borderPaint.getStrokeWidth() + 1f;
        insetRect.set(inset, inset, w - inset, h - inset);
        canvas.drawRoundRect(insetRect, cornerRadius - 1,
                cornerRadius - 1, highlightPaint);

        // Children (text, icons) draw AFTER this — always sharp
        super.onDraw(canvas);
    }
}
