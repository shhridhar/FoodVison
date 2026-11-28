package com.example.foodvison.designsystem;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

import androidx.core.content.ContextCompat;

import com.example.foodvison.R;

/**
 * AvatarStack — draws a row of overlapping coloured circles (avatar
 * placeholders).  Each circle has a thin dark-background-coloured
 * border ring to separate them visually.
 *
 * In a real app you would draw Bitmap avatars here; this version
 * uses colours to demonstrate the layout.
 */
public class AvatarStack extends View {

    // Default placeholder colours (blue, green, orange, purple, pink)
    private static final int[] PLACEHOLDER_COLORS = {
            0xFF4F8BFF, 0xFF3ED16B, 0xFFFF9A2E, 0xFF9B59FF, 0xFFFF3B5C
    };

    private float avatarSize;
    private float overlapOffset;
    private float borderWidth;
    private int   maxAvatars;
    private int   avatarCount = 5;

    private final Paint circlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint   = new Paint(Paint.ANTI_ALIAS_FLAG);

    private int bgColor;

    // ── Constructors ────────────────────────────────────────────

    public AvatarStack(Context ctx) {
        super(ctx);
        init(ctx, null);
    }

    public AvatarStack(Context ctx, AttributeSet attrs) {
        super(ctx, attrs);
        init(ctx, attrs);
    }

    public AvatarStack(Context ctx, AttributeSet attrs, int defStyle) {
        super(ctx, attrs, defStyle);
        init(ctx, attrs);
    }

    private void init(Context ctx, AttributeSet attrs) {
        avatarSize    = ctx.getResources().getDimension(R.dimen.ds_avatar_size);
        overlapOffset = ctx.getResources().getDimension(R.dimen.ds_avatar_overlap);
        borderWidth   = ctx.getResources().getDimension(R.dimen.ds_avatar_border);
        maxAvatars    = 5;

        bgColor = ContextCompat.getColor(ctx, R.color.ds_bg);
        borderPaint.setColor(bgColor);
        borderPaint.setStyle(Paint.Style.FILL);

        textPaint.setColor(0xFFFFFFFF);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(avatarSize * 0.35f);

        if (attrs != null) {
            TypedArray ta = ctx.obtainStyledAttributes(attrs,
                    R.styleable.AvatarStack);
            avatarSize    = ta.getDimension(
                    R.styleable.AvatarStack_ds_avatarSize, avatarSize);
            overlapOffset = ta.getDimension(
                    R.styleable.AvatarStack_ds_overlapOffset, overlapOffset);
            maxAvatars    = ta.getInt(
                    R.styleable.AvatarStack_ds_maxAvatars, maxAvatars);
            ta.recycle();
        }
    }

    // ── Public API ──────────────────────────────────────────────

    /** Set how many avatars to show (capped at maxAvatars) */
    public void setCount(int count) {
        this.avatarCount = count;
        requestLayout();
        invalidate();
    }

    // ── Measurement ─────────────────────────────────────────────

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int visible = Math.min(avatarCount, maxAvatars);
        // Each avatar is offset by (avatarSize - overlapOffset)
        float totalW = visible > 0
                ? avatarSize + (visible - 1) * (avatarSize - overlapOffset)
                : 0;
        setMeasuredDimension(
                resolveSize((int) totalW, wSpec),
                resolveSize((int) avatarSize, hSpec));
    }

    // ── Drawing ─────────────────────────────────────────────────

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        int visible = Math.min(avatarCount, maxAvatars);
        float radius = avatarSize / 2f;
        float step   = avatarSize - overlapOffset;

        // Draw right-to-left so leftmost circle is on top
        for (int i = visible - 1; i >= 0; i--) {
            float cx = radius + i * step;
            float cy = radius;

            int colorIdx = i % PLACEHOLDER_COLORS.length;

            // Border ring (slightly larger circle in bg colour)
            canvas.drawCircle(cx, cy, radius, borderPaint);

            // Coloured circle
            circlePaint.setColor(PLACEHOLDER_COLORS[colorIdx]);
            canvas.drawCircle(cx, cy, radius - borderWidth, circlePaint);

            // If this is the last visible and there are more, show "+N"
            if (i == visible - 1 && avatarCount > maxAvatars) {
                int extra = avatarCount - maxAvatars;
                // Dim overlay
                circlePaint.setColor(0x99000000);
                canvas.drawCircle(cx, cy, radius - borderWidth, circlePaint);
                // "+N" text
                float textY = cy - (textPaint.descent() + textPaint.ascent()) / 2f;
                canvas.drawText("+" + extra, cx, textY, textPaint);
            }
        }
    }
}
