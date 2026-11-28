package com.example.foodvison.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.foodvison.R;
import com.example.foodvison.models.Meal;

import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Locale;

/**
 * HistoryAdapter.java — RecyclerView adapter for the History list
 * with date-group headers.
 *
 * The list contains two types of rows:
 *   TYPE_HEADER (0) — a bold date string like "Today", "Yesterday", "17 Nov 2026"
 *   TYPE_MEAL   (1) — a card showing food name, time, and calories
 *
 * The calling fragment builds the flat list of HistoryItem objects
 * (mixing headers and meals) and passes it here.
 */
public class HistoryAdapter
        extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    // ── View type constants ─────────────────────────────────────
    private static final int TYPE_HEADER = 0;
    private static final int TYPE_MEAL   = 1;

    // ── Callback interface ──────────────────────────────────────

    /** Implemented by HistoryFragment to handle meal row clicks */
    public interface OnMealClickListener {
        void onMealClick(Meal meal);
    }

    // ── Data model for one row (header or meal) ─────────────────

    /**
     * Wraps either a date-header string or a Meal object.
     * If dateHeader is non-null → it's a header row.
     * If meal is non-null      → it's a meal row.
     */
    public static class HistoryItem {
        public String dateHeader;   // non-null for headers
        public Meal   meal;         // non-null for meals

        /** Create a header item */
        public static HistoryItem header(String dateStr) {
            HistoryItem item = new HistoryItem();
            item.dateHeader = dateStr;
            return item;
        }

        /** Create a meal item */
        public static HistoryItem meal(Meal m) {
            HistoryItem item = new HistoryItem();
            item.meal = m;
            return item;
        }
    }

    // ── Fields ──────────────────────────────────────────────────

    private final List<HistoryItem>    items;
    private final OnMealClickListener  listener;

    // Formatter for the time shown on each meal row (e.g. "2:30 PM")
    private final SimpleDateFormat timeFmt =
            new SimpleDateFormat("hh:mm a", Locale.getDefault());

    // ── Constructor ─────────────────────────────────────────────

    public HistoryAdapter(List<HistoryItem> items,
                          OnMealClickListener listener) {
        this.items    = items;
        this.listener = listener;
    }

    // ── View type dispatch ──────────────────────────────────────

    @Override
    public int getItemViewType(int position) {
        return items.get(position).dateHeader != null
                ? TYPE_HEADER : TYPE_MEAL;
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    // ── ViewHolder creation ─────────────────────────────────────

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent, int viewType) {

        LayoutInflater inflater = LayoutInflater.from(parent.getContext());

        if (viewType == TYPE_HEADER) {
            // Inflate the date header layout
            View view = inflater.inflate(
                    R.layout.item_meal_date_header, parent, false);
            return new HeaderViewHolder(view);
        } else {
            // Inflate the meal card layout
            View view = inflater.inflate(
                    R.layout.item_meal, parent, false);
            return new MealViewHolder(view);
        }
    }

    // ── Binding ─────────────────────────────────────────────────

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder,
                                 int position) {
        HistoryItem item = items.get(position);

        if (holder instanceof HeaderViewHolder) {
            // ── Header row ──────────────────────────────────────
            HeaderViewHolder hh = (HeaderViewHolder) holder;
            hh.tvDateHeader.setText(item.dateHeader);

        } else if (holder instanceof MealViewHolder) {
            // ── Meal row ────────────────────────────────────────
            MealViewHolder mh = (MealViewHolder) holder;
            final Meal meal = item.meal;

            // Food name (underscores already replaced by the fragment)
            String displayName = meal.getFoodName() != null
                    ? meal.getFoodName() : "Unknown";
            mh.tvFoodName.setText(displayName);

            // Calories
            mh.tvCalories.setText(
                    String.format("%.0f kcal", meal.getCalories()));

            // Time only (the date is in the header above)
            if (meal.getTimestamp() != null) {
                mh.tvTimestamp.setText(timeFmt.format(meal.getTimestamp()));
            } else {
                mh.tvTimestamp.setText("");
            }

            // Click → open MealDetailActivity
            mh.itemView.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    listener.onMealClick(meal);
                }
            });
        }
    }

    // ── ViewHolders ─────────────────────────────────────────────

    /** ViewHolder for the date header row */
    static class HeaderViewHolder extends RecyclerView.ViewHolder {
        TextView tvDateHeader;

        HeaderViewHolder(@NonNull View itemView) {
            super(itemView);
            tvDateHeader = itemView.findViewById(R.id.tv_date_header);
        }
    }

    /** ViewHolder for a meal card row */
    static class MealViewHolder extends RecyclerView.ViewHolder {
        TextView tvFoodName;
        TextView tvCalories;
        TextView tvTimestamp;

        MealViewHolder(@NonNull View itemView) {
            super(itemView);
            tvFoodName = itemView.findViewById(R.id.tv_food_name);
            tvCalories = itemView.findViewById(R.id.tv_calories);
            tvTimestamp = itemView.findViewById(R.id.tv_timestamp);
        }
    }
}
