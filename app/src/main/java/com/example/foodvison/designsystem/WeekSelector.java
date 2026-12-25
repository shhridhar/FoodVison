package com.example.foodvison.designsystem;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.example.foodvison.R;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/**
 * WeekSelector — horizontal row of {@link DayPill}s with each day's
 * calorie total rendered directly underneath.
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

    private int       selectedIndex = 0;
    private boolean   showWeekdays  = true;  // true = Mon-Fri, false = 7 days
    private DayPill[] pills;
    private TextView[] totalViews;
    private String[]  dateKeys;              // yyyy-MM-dd for each slot
    private String[]  readableDates;         // e.g. "Mon, Dec 5"
    private int       todayIndex = -1;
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
        pills         = new DayPill[count];
        totalViews    = new TextView[count];
        dateKeys      = new String[count];
        readableDates = new String[count];

        SimpleDateFormat keyFmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        SimpleDateFormat dispFmt = new SimpleDateFormat("EEE, MMM d", Locale.getDefault());
        String todayKey = keyFmt.format(Calendar.getInstance().getTime());

        // Determine the starting date of the current week
        Calendar cal = Calendar.getInstance();
        int dayOfWeek = cal.get(Calendar.DAY_OF_WEEK);  // 1=SUN

        int offset;
        if (showWeekdays) {
            offset = -(dayOfWeek - Calendar.MONDAY);
            if (dayOfWeek == Calendar.SUNDAY) offset = -6;
        } else {
            offset = -(dayOfWeek - Calendar.SUNDAY);
        }
        cal.add(Calendar.DAY_OF_MONTH, offset);

        float density = ctx.getResources().getDisplayMetrics().density;
        int spacing = (int) (6 * density);
        int pillH   = (int) (64 * density);

        for (int i = 0; i < count; i++) {
            final int idx = i;

            // Column holding DayPill + daily calorie total label below it
            LinearLayout col = new LinearLayout(ctx);
            col.setOrientation(VERTICAL);
            col.setGravity(Gravity.CENTER_HORIZONTAL);
            LayoutParams colLp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            if (i < count - 1) {
                colLp.setMarginEnd(spacing);
            }
            col.setLayoutParams(colLp);

            dateKeys[i]      = keyFmt.format(cal.getTime());
            readableDates[i] = dispFmt.format(cal.getTime());
            if (dateKeys[i].equals(todayKey)) {
                todayIndex = i;
            }

            DayPill pill = new DayPill(ctx);
            int dayNum = cal.get(Calendar.DAY_OF_MONTH);
            pill.setDay(labels[i], dayNum, i == selectedIndex);
            LayoutParams pillLp = new LayoutParams(LayoutParams.MATCH_PARENT, pillH);
            pill.setLayoutParams(pillLp);

            TextView tvTotal = new TextView(ctx);
            tvTotal.setText("0");
            tvTotal.setTextSize(10f);
            tvTotal.setGravity(Gravity.CENTER);
            tvTotal.setTextColor(ContextCompat.getColor(ctx,
                    i == selectedIndex ? R.color.ds_accent_start : R.color.ds_text_secondary));
            LayoutParams totLp = new LayoutParams(
                    LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            totLp.topMargin = (int) (4 * density);
            tvTotal.setLayoutParams(totLp);

            cal.add(Calendar.DAY_OF_MONTH, 1);

            col.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(android.view.View v) {
                    selectPill(idx);
                }
            });

            col.addView(pill);
            col.addView(tvTotal);
            pills[i]      = pill;
            totalViews[i] = tvTotal;
            addView(col);
        }
    }

    // ── Selection & Totals ──────────────────────────────────────

    private void selectPill(int index) {
        if (index < 0 || index >= pills.length) return;
        if (index == selectedIndex) return;

        // Deselect old
        if (selectedIndex >= 0 && selectedIndex < pills.length) {
            pills[selectedIndex].setSelected(false);
            totalViews[selectedIndex].setTextColor(
                    ContextCompat.getColor(getContext(), R.color.ds_text_secondary));
        }

        // Select new
        selectedIndex = index;
        pills[selectedIndex].setSelected(true);
        totalViews[selectedIndex].setTextColor(
                ContextCompat.getColor(getContext(), R.color.ds_accent_start));

        if (listener != null) {
            listener.onDaySelected(index, readableDates[index], 0);
        }
    }

    /** Set the initial selected index (0-based) */
    public void setSelectedIndex(int index) {
        if (index < 0 || index >= pills.length) return;
        for (int i = 0; i < pills.length; i++) {
            boolean sel = (i == index);
            pills[i].setSelected(sel);
            totalViews[i].setTextColor(ContextCompat.getColor(getContext(),
                    sel ? R.color.ds_accent_start : R.color.ds_text_secondary));
        }
        selectedIndex = index;
    }

    /** Selects today's pill if present in the current week, returns index. */
    public int selectToday() {
        int target = todayIndex >= 0 ? todayIndex : 0;
        setSelectedIndex(target);
        return target;
    }

    /** Updates the calorie total shown underneath day `index`. */
    public void setDailyTotal(int index, int calories) {
        if (index < 0 || index >= totalViews.length) return;
        String text;
        if (calories >= 1000) {
            text = String.format(Locale.US, "%.1fk", calories / 1000f);
        } else {
            text = String.valueOf(calories);
        }
        totalViews[index].setText(text);
    }

    public int getDayCount() { return dateKeys.length; }

    public int getSelectedIndex() { return selectedIndex; }

    public int getTodayIndex() { return todayIndex; }

    public String getDateKey(int index) {
        return (index >= 0 && index < dateKeys.length) ? dateKeys[index] : "";
    }

    public String getReadableDate(int index) {
        return (index >= 0 && index < readableDates.length) ? readableDates[index] : "Today";
    }

    public Calendar getWeekStartCalendar() {
        Calendar cal = Calendar.getInstance();
        int dayOfWeek = cal.get(Calendar.DAY_OF_WEEK);
        int offset = showWeekdays
                ? (dayOfWeek == Calendar.SUNDAY ? -6 : -(dayOfWeek - Calendar.MONDAY))
                : -(dayOfWeek - Calendar.SUNDAY);
        cal.add(Calendar.DAY_OF_MONTH, offset);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal;
    }

    /** Register a listener for day selection events */
    public void setOnDaySelectedListener(OnDaySelectedListener l) {
        this.listener = l;
    }
}
