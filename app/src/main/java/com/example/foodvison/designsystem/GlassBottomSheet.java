package com.example.foodvison.designsystem;

import android.content.Context;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;

import androidx.core.content.ContextCompat;

import com.example.foodvison.R;

/**
 * GlassBottomSheet — container styled like a bottom sheet with a curved
 * top edge, drag handle, and small chevron indicator.
 */
public class GlassBottomSheet extends FrameLayout {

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

        // Top padding leaves room for the handle + chevron
        int topPad = (int) (28 * dp);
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
        handleLp.topMargin = (int) (8 * dp);
        addView(handle, handleLp);

        // Small chevron indicator under the handle
        ImageView chevron = new ImageView(ctx);
        chevron.setImageResource(R.drawable.ic_chevron_down);
        chevron.setColorFilter(ContextCompat.getColor(ctx, R.color.ds_text_secondary));
        int chevSize = (int) (14 * dp);
        LayoutParams chevLp = new LayoutParams(chevSize, chevSize);
        chevLp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        chevLp.topMargin = (int) (14 * dp);
        addView(chevron, chevLp);
    }
}
