package com.example.foodvison.designsystem;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

import androidx.core.content.ContextCompat;

import com.example.foodvison.R;

/**
 * DayPill — a single rounded pill showing a day label (MON) and
 * a large date number.
 *
 * When selected the pill uses the blue accent gradient with a soft
 * outer glow; unselected pills are dark with muted text.
 */
public class DayPill extends View {

    private String dayLabel  = "MON";
    private int    dayNumber = 1;
    private boolean selected = false;

    private final Paint bgPaint    = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint  = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint numPaint   = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF pillRect   = new RectF();

    private int accentStart, accentEnd, pillBg;
    private int textPrimary, textSecondary, selectedText;
    private int glowColor;
    private float cornerRadius;
    private float density;

    // ── Constructors ────────────────────────────────────────────

    public DayPill(Context ctx) {
        super(ctx);
        init(ctx, null);
    }

    public DayPill(Context ctx, AttributeSet attrs) {
        super(ctx, attrs);
        init(ctx, attrs);
    }

    public DayPill(Context ctx, AttributeSet attrs, int defStyle) {
        super(ctx, attrs, defStyle);
        init(ctx, attrs);
    }

    private void init(Context ctx, AttributeSet attrs) {
        density = ctx.getResources().getDisplayMetrics().density;
        cornerRadius = ctx.getResources().getDimension(R.dimen.ds_corner_pill);

        accentStart   = ContextCompat.getColor(ctx, R.color.ds_accent_start);
        accentEnd     = ContextCompat.getColor(ctx, R.color.ds_accent_end);
        pillBg        = ContextCompat.getColor(ctx, R.color.ds_pill_bg);
        textPrimary   = ContextCompat.getColor(ctx, R.color.ds_text_primary);
        textSecondary = ContextCompat.getColor(ctx, R.color.ds_text_secondary);
        selectedText  = ContextCompat.getColor(ctx, R.color.ds_pill_selected_text);
        glowColor     = ContextCompat.getColor(ctx, R.color.ds_accent_glow);

        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setTextSize(11 * density);
        numPaint.setTextAlign(Paint.Align.CENTER);
        numPaint.setTextSize(20 * density);

        if (attrs != null) {
            TypedArray ta = ctx.obtainStyledAttributes(attrs,
                    R.styleable.DayPill);
            String label = ta.getString(R.styleable.DayPill_ds_dayLabel);
            if (label != null) dayLabel = label;
            dayNumber = ta.getInt(R.styleable.DayPill_ds_dayNumber, 1);
            selected  = ta.getBoolean(R.styleable.DayPill_ds_pillSelected, false);
            ta.recycle();
        }
    }

    // ── Public API ──────────────────────────────────────────────

    /** Set the day data and selection state programmatically */
    public void setDay(String label, int number, boolean isSelected) {
        this.dayLabel  = label;
        this.dayNumber = number;
        this.selected  = isSelected;
        invalidate();
    }

    public boolean isSelected() { return selected; }

    public void setSelected(boolean sel) {
        this.selected = sel;
        invalidate();
    }

    // ── Drawing ─────────────────────────────────────────────────

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        int w = getWidth();
        int h = getHeight();
        pillRect.set(0, 0, w, h);

        if (selected) {
            // Soft glow behind the pill
            float glowExtra = 6 * density;
            RectF glowRect = new RectF(-glowExtra, -glowExtra,
                    w + glowExtra, h + glowExtra);
            glowPaint.setShader(new RadialGradient(
                    w / 2f, h / 2f, w * 0.8f,
                    glowColor, 0x00000000,
                    Shader.TileMode.CLAMP));
            canvas.drawRoundRect(glowRect, cornerRadius + glowExtra,
                    cornerRadius + glowExtra, glowPaint);

            // Gradient fill
            bgPaint.setShader(new LinearGradient(
                    0, 0, 0, h,
                    accentStart, accentEnd,
                    Shader.TileMode.CLAMP));
            canvas.drawRoundRect(pillRect, cornerRadius, cornerRadius,
                    bgPaint);

            labelPaint.setColor(selectedText);
            numPaint.setColor(selectedText);
        } else {
            // Dark solid fill
            bgPaint.setShader(null);
            bgPaint.setColor(pillBg);
            canvas.drawRoundRect(pillRect, cornerRadius, cornerRadius,
                    bgPaint);

            labelPaint.setColor(textSecondary);
            numPaint.setColor(textPrimary);
        }

        // Draw the day label (e.g. "MON")
        float labelY = h * 0.35f;
        canvas.drawText(dayLabel.toUpperCase(), w / 2f, labelY, labelPaint);

        // Draw the day number (e.g. "15")
        float numY = h * 0.72f;
        canvas.drawText(String.valueOf(dayNumber), w / 2f, numY, numPaint);
    }

    // ── Measurement ─────────────────────────────────────────────

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int desiredW = (int) getContext().getResources()
                .getDimension(R.dimen.ds_pill_width);
        int desiredH = (int) getContext().getResources()
                .getDimension(R.dimen.ds_pill_height);

        int w = resolveSize(desiredW, widthSpec);
        int h = resolveSize(desiredH, heightSpec);
        setMeasuredDimension(w, h);
    }
}
