package com.example.foodvison.designsystem;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

import androidx.core.content.ContextCompat;

import com.example.foodvison.R;

import java.util.Locale;

/**
 * WeeklyBarChartView — custom weekly calorie bar chart drawn with slim
 * rounded bars inside a GlassPanel.
 *
 * Today is highlighted in accent blue; over-limit days are danger red.
 */
public class WeeklyBarChartView extends View {

    private static final String[] DAY_LABELS = { "S", "M", "T", "W", "T", "F", "S" };

    private final int[] values = new int[7];
    private int targetValue = 2000;
    private int todayIndex  = 0;

    private final Paint barPaint    = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint   = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint  = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valPaint    = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint targetPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect        = new RectF();

    private int accentStart, accentEnd, dangerColor, mutedBar, textSecondary, textPrimary, glowColor;
    private float density;

    public WeeklyBarChartView(Context ctx) {
        super(ctx);
        init(ctx);
    }

    public WeeklyBarChartView(Context ctx, AttributeSet attrs) {
        super(ctx, attrs);
        init(ctx);
    }

    public WeeklyBarChartView(Context ctx, AttributeSet attrs, int defStyle) {
        super(ctx, attrs, defStyle);
        init(ctx);
    }

    private void init(Context ctx) {
        density       = ctx.getResources().getDisplayMetrics().density;
        accentStart   = ContextCompat.getColor(ctx, R.color.ds_accent_start);
        accentEnd     = ContextCompat.getColor(ctx, R.color.ds_accent_end);
        dangerColor   = ContextCompat.getColor(ctx, R.color.ds_danger);
        mutedBar      = ContextCompat.getColor(ctx, R.color.ds_surface_raised);
        textSecondary = ContextCompat.getColor(ctx, R.color.ds_text_secondary);
        textPrimary   = ContextCompat.getColor(ctx, R.color.ds_text_primary);
        glowColor     = ContextCompat.getColor(ctx, R.color.ds_accent_glow);

        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setTextSize(11 * density);

        valPaint.setTextAlign(Paint.Align.CENTER);
        valPaint.setTextSize(10 * density);

        targetPaint.setColor(0x44F1F3F7);
        targetPaint.setStyle(Paint.Style.STROKE);
        targetPaint.setStrokeWidth(1.2f * density);
        targetPaint.setPathEffect(new DashPathEffect(new float[]{6 * density, 5 * density}, 0));
    }

    public void setData(int[] dayCalories, int dailyTarget, int todayIdx) {
        for (int i = 0; i < 7; i++) {
            values[i] = (dayCalories != null && i < dayCalories.length) ? dayCalories[i] : 0;
        }
        this.targetValue = Math.max(1, dailyTarget);
        this.todayIndex  = todayIdx;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float topPad    = 22 * density;
        float bottomPad = 24 * density;
        float chartH    = h - topPad - bottomPad;
        if (chartH <= 0) return;

        int maxVal = targetValue;
        for (int v : values) {
            if (v > maxVal) maxVal = v;
        }
        maxVal = Math.max(maxVal, 100);

        // Draw target reference dashed line
        float targetY = topPad + chartH * (1f - (targetValue / (float) maxVal));
        canvas.drawLine(0, targetY, w, targetY, targetPaint);

        float colW    = w / 7f;
        float barW    = Math.min(16 * density, colW * 0.4f);
        float radius  = barW / 2f;
        float baseY   = topPad + chartH;

        for (int i = 0; i < 7; i++) {
            float cx = colW * i + colW / 2f;
            int val  = values[i];
            float ratio = Math.min(1f, val / (float) maxVal);
            float barH  = val > 0 ? Math.max(8 * density, chartH * ratio) : 4 * density;
            float topY  = baseY - barH;

            rect.set(cx - barW / 2f, topY, cx + barW / 2f, baseY);

            boolean isOver  = val > targetValue;
            boolean isToday = (i == todayIndex);

            if (isOver) {
                barPaint.setShader(null);
                barPaint.setColor(dangerColor);
            } else if (isToday) {
                glowPaint.setColor(glowColor);
                canvas.drawRoundRect(
                        rect.left - 3 * density, rect.top - 3 * density,
                        rect.right + 3 * density, rect.bottom + 3 * density,
                        radius + 3 * density, radius + 3 * density, glowPaint);

                barPaint.setShader(new LinearGradient(
                        cx, topY, cx, baseY, accentStart, accentEnd, Shader.TileMode.CLAMP));
            } else {
                barPaint.setShader(null);
                barPaint.setColor(mutedBar);
            }

            canvas.drawRoundRect(rect, radius, radius, barPaint);

            // Value above bar
            if (val > 0) {
                valPaint.setColor(isOver ? dangerColor : (isToday ? accentStart : textSecondary));
                String vStr = val >= 1000
                        ? String.format(Locale.US, "%.1fk", val / 1000f)
                        : String.valueOf(val);
                canvas.drawText(vStr, cx, topY - 6 * density, valPaint);
            }

            // Day letter below bar
            labelPaint.setColor(isToday ? textPrimary : textSecondary);
            canvas.drawText(DAY_LABELS[i], cx, h - 6 * density, labelPaint);
        }
    }
}
