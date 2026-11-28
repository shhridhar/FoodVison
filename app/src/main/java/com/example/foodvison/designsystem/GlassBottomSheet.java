package com.example.foodvison.designsystem;

import android.content.Context;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;

import androidx.core.content.ContextCompat;

import com.example.foodvison.R;

/**
 * GlassBottomSheet — a container styled like a bottom sheet with a
 * curved top edge and a small chevron/handle bar.
 *
 * Uses the glass sheet background (top corners rounded, translucent
 * surface, 1 px border).  The handle bar is centred at the top.
 *
 * This is purely a visual wrapper; it does not implement drag/dismiss
 * behaviour (use BottomSheetBehavior from Material for that).
 */
public class GlassBottomSheet extends FrameLayout {

    // ── Constructors ────────────────────────────────────────────

    public GlassBottomSheet(Context ctx) {
        super(ctx);
        init(ctx);
    }

    public GlassBottomSheet(Context ctx, AttributeSet attrs) {
        super(ctx, attrs);
        init(ctx);
    }

    public GlassBottomSheet(Context ctx, AttributeSet attrs, int defStyle) {
        super(ctx, attrs, defStyle);
        init(ctx);
    }

    private void init(Context ctx) {
        float dp = ctx.getResources().getDisplayMetrics().density;

        // Sheet background (top rounded corners, translucent surface)
        setBackground(ContextCompat.getDrawable(ctx,
                R.drawable.bg_glass_sheet));

        // Top padding to leave room for the handle
        int topPad = (int) (24 * dp);
        setPadding(getPaddingLeft(), topPad,
                getPaddingRight(), getPaddingBottom());

        // Handle bar
        View handle = new View(ctx);
        handle.setBackground(ContextCompat.getDrawable(ctx,
                R.drawable.bg_handle));

        int handleW = (int) ctx.getResources()
                .getDimension(R.dimen.ds_handle_width);
        int handleH = (int) ctx.getResources()
                .getDimension(R.dimen.ds_handle_height);
        LayoutParams handleLp = new LayoutParams(handleW, handleH);
        handleLp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        handleLp.topMargin = (int) (10 * dp);
        addView(handle, handleLp);
    }
}
