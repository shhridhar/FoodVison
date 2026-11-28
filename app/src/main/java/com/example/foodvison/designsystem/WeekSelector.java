package com.example.foodvison.designsystem;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.widget.LinearLayout;

import com.example.foodvison.R;

import java.util.Calendar;

/**
 * WeekSelector — a horizontal row of {@link DayPill}s.
 *
 * Shows Mon–Fri (5 days) or the full week (7 days) depending on
 * ds_showWeekdays.  Automatically fills labels and numbers from
 * the current calendar week.  Tapping a pill selects it and
 * deselects the others.
 */
public class WeekSelector extends LinearLayout {

    /** Callback when the user taps a day */
    public interface OnDaySelectedListener {
        void onDaySelected(int index, String label, int dayNumber);
    }

    private static final String[] LABELS_7 =
            { "SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT" };
    private static final String[] LABELS_5 =
            { "MON", "TUE", "WED", "THU", "FRI" };

    private int selectedIndex = 0;
    private boolean showWeekdays = true;  // true = Mon-Fri, false = 7 days
    private DayPill[] pills;
    private OnDaySelectedListener listener;

    // ── Constructors ────────────────────────────────────────────

    public WeekSelector(Context ctx) {
        super(ctx);
        init(ctx, null);
    }

    public WeekSelector(Context ctx, AttributeSet attrs) {
        super(ctx, attrs);
        init(ctx, attrs);
    }

    public WeekSelector(Context ctx, AttributeSet attrs, int defStyle) {
        super(ctx, attrs, defStyle);
        init(ctx, attrs);
    }

    private void init(Context ctx, AttributeSet attrs) {
        setOrientation(HORIZONTAL);

        if (attrs != null) {
            TypedArray ta = ctx.obtainStyledAttributes(attrs,
                    R.styleable.WeekSelector);
            showWeekdays = ta.getBoolean(
                    R.styleable.WeekSelector_ds_showWeekdays, true);
            selectedIndex = ta.getInt(
                    R.styleable.WeekSelector_ds_selectedIndex, 0);
            ta.recycle();
        }

        buildPills(ctx);
    }

    // ── Build pills ─────────────────────────────────────────────

    private void buildPills(Context ctx) {
        removeAllViews();

        String[] labels = showWeekdays ? LABELS_5 : LABELS_7;
        int count = labels.length;
        pills = new DayPill[count];

        // Determine the starting date of the current week
        Calendar cal = Calendar.getInstance();
        int dayOfWeek = cal.get(Calendar.DAY_OF_WEEK);  // 1=SUN

        int offset;
        if (showWeekdays) {
            // Start on Monday
            offset = -(dayOfWeek - Calendar.MONDAY);
            if (dayOfWeek == Calendar.SUNDAY) offset = -6;
        } else {
            // Start on Sunday
            offset = -(dayOfWeek - Calendar.SUNDAY);
        }
        cal.add(Calendar.DAY_OF_MONTH, offset);

        float density = ctx.getResources().getDisplayMetrics().density;
        int spacing = (int) ctx.getResources()
                .getDimension(R.dimen.ds_pill_spacing);

        for (int i = 0; i < count; i++) {
            final int idx = i;
            DayPill pill = new DayPill(ctx);

            int dayNum = cal.get(Calendar.DAY_OF_MONTH);
            pill.setDay(labels[i], dayNum, i == selectedIndex);
            cal.add(Calendar.DAY_OF_MONTH, 1);

            // Layout params with spacing
            LayoutParams lp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            if (i < count - 1) {
                lp.setMarginEnd(spacing);
            }
            pill.setLayoutParams(lp);

            pill.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(android.view.View v) {
                    selectPill(idx);
                }
            });

            pills[i] = pill;
            addView(pill);
        }
    }

    // ── Selection ───────────────────────────────────────────────

    private void selectPill(int index) {
        if (index == selectedIndex) return;

        // Deselect old
        if (selectedIndex >= 0 && selectedIndex < pills.length) {
            pills[selectedIndex].setSelected(false);
        }

        // Select new
        selectedIndex = index;
        pills[selectedIndex].setSelected(true);

        if (listener != null) {
            DayPill p = pills[index];
            listener.onDaySelected(index, "", 0);
        }
    }

    /** Set the initial selected index (0-based) */
    public void setSelectedIndex(int index) {
        selectPill(index);
    }

    /** Register a listener for day selection events */
    public void setOnDaySelectedListener(OnDaySelectedListener l) {
        this.listener = l;
    }
}
