package com.example.foodvison.designsystem;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageButton;

import androidx.core.content.ContextCompat;

import com.example.foodvison.R;

/**
 * SoftCard — raised card with subtle gradient surface, 1 px border,
 * no hard shadow.
 *
 * Optional features (set via XML attrs):
 *   ds_showAccentBar  — coloured 4 dp left bar
 *   ds_accentBarColor — colour of the bar (red/orange/green/yellow)
 *   ds_showMenuIcon   — "…" overflow icon in the top-right corner
 */
public class SoftCard extends FrameLayout {

    private final Paint gradientPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint   = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint accentPaint   = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect          = new RectF();
    private final RectF accentRect    = new RectF();

    private float cornerRadius;
    private boolean showAccentBar;
    private boolean showMenuIcon;
    private float accentBarWidth;

    private int gradientStart, gradientEnd, borderColor;

    private ImageButton menuIcon;

    // Listener for the "..." menu icon
    private OnClickListener menuClickListener;

    // ── Constructors ────────────────────────────────────────────

    public SoftCard(Context ctx) {
        super(ctx);
        init(ctx, null);
    }

    public SoftCard(Context ctx, AttributeSet attrs) {
        super(ctx, attrs);
        init(ctx, attrs);
    }

    public SoftCard(Context ctx, AttributeSet attrs, int defStyle) {
        super(ctx, attrs, defStyle);
        init(ctx, attrs);
    }

    private void init(Context ctx, AttributeSet attrs) {
        setWillNotDraw(false);

        cornerRadius   = ctx.getResources().getDimension(R.dimen.ds_corner_card);
        accentBarWidth = ctx.getResources().getDimension(R.dimen.ds_accent_bar_width);

        gradientStart = ContextCompat.getColor(ctx, R.color.ds_card_gradient_start);
        gradientEnd   = ContextCompat.getColor(ctx, R.color.ds_card_gradient_end);
        borderColor   = ContextCompat.getColor(ctx, R.color.ds_card_border);

        // Defaults
        showAccentBar = false;
        showMenuIcon  = false;
        int accentColor = ContextCompat.getColor(ctx, R.color.ds_danger);

        if (attrs != null) {
            TypedArray ta = ctx.obtainStyledAttributes(attrs,
                    R.styleable.SoftCard);
            showAccentBar = ta.getBoolean(
                    R.styleable.SoftCard_ds_showAccentBar, false);
            showMenuIcon = ta.getBoolean(
                    R.styleable.SoftCard_ds_showMenuIcon, false);
            accentColor = ta.getColor(
                    R.styleable.SoftCard_ds_accentBarColor, accentColor);
            ta.recycle();
        }

        accentPaint.setColor(accentColor);
        accentPaint.setStyle(Paint.Style.FILL);

        borderPaint.setColor(borderColor);
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(
                ctx.getResources().getDimension(R.dimen.ds_border_width));

        gradientPaint.setStyle(Paint.Style.FILL);

        // Padding so child content doesn't overlap the accent bar
        if (showAccentBar) {
            int barPx = (int) accentBarWidth + (int) (4 * ctx.getResources()
                    .getDisplayMetrics().density);
            setPadding(barPx + getPaddingLeft(), getPaddingTop(),
                    getPaddingRight(), getPaddingBottom());
        }

        // Add the "..." icon if requested
        if (showMenuIcon) {
            menuIcon = new ImageButton(ctx);
            menuIcon.setImageResource(R.drawable.ic_more_ds);
            menuIcon.setBackground(null);
            menuIcon.setColorFilter(
                    ContextCompat.getColor(ctx, R.color.ds_text_secondary));

            int iconSizePx = (int) (28 * ctx.getResources()
                    .getDisplayMetrics().density);
            LayoutParams lp = new LayoutParams(iconSizePx, iconSizePx);
            lp.gravity = android.view.Gravity.TOP | android.view.Gravity.END;
            int margin = (int) (8 * ctx.getResources()
                    .getDisplayMetrics().density);
            lp.setMargins(0, margin, margin, 0);
            addView(menuIcon, lp);

            menuIcon.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (menuClickListener != null) {
                        menuClickListener.onClick(v);
                    }
                }
            });
        }
    }

    // ── Public API ──────────────────────────────────────────────

    /** Sets the accent bar colour programmatically */
    public void setAccentBarColor(int color) {
        accentPaint.setColor(color);
        showAccentBar = true;
        invalidate();
    }

    /** Sets a click listener for the "..." menu icon */
    public void setOnMenuClickListener(OnClickListener listener) {
        this.menuClickListener = listener;
    }

    // ── Drawing ─────────────────────────────────────────────────

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        rect.set(0, 0, w, h);

        // Gradient fill (top-left to bottom-right)
        gradientPaint.setShader(new LinearGradient(
                0, 0, w, h,
                gradientStart, gradientEnd,
                Shader.TileMode.CLAMP));
        canvas.drawRoundRect(rect, cornerRadius, cornerRadius,
                gradientPaint);

        // 1 px border
        canvas.drawRoundRect(rect, cornerRadius, cornerRadius,
                borderPaint);

        // Optional accent bar on the left edge
        if (showAccentBar) {
            float barInset = cornerRadius * 0.3f;
            accentRect.set(0, barInset, accentBarWidth, h - barInset);
            float barCorner = accentBarWidth / 2f;
            canvas.drawRoundRect(accentRect, barCorner, barCorner,
                    accentPaint);
        }

        super.onDraw(canvas);
    }
}
