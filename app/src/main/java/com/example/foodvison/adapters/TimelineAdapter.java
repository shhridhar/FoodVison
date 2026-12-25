package com.example.foodvison.adapters;

import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.foodvison.R;
import com.example.foodvison.designsystem.SoftCard;
import com.example.foodvison.models.Meal;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * TimelineAdapter — vertical day timeline mixing logged meal SoftCards
 * and a blue "current time" marker line when viewing today.
 */
public class TimelineAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    public static final int TYPE_MEAL = 0;
    public static final int TYPE_NOW  = 1;

    public interface OnMealClickListener {
        void onMealClick(Meal meal);
    }

    public static class TimelineEntry {
        public final int    type;
        public final Meal   meal;
        public final int    accentColor;
        public final String nowLabel;

        private TimelineEntry(int type, Meal meal, int accentColor, String nowLabel) {
            this.type        = type;
            this.meal        = meal;
            this.accentColor = accentColor;
            this.nowLabel    = nowLabel;
        }

        public static TimelineEntry meal(Meal m, int color) {
            return new TimelineEntry(TYPE_MEAL, m, color, null);
        }

        public static TimelineEntry nowMarker(String label) {
            return new TimelineEntry(TYPE_NOW, null, 0, label);
        }
    }

    private final List<TimelineEntry> entries;
    private final OnMealClickListener listener;
    private final SimpleDateFormat hourFmt =
            new SimpleDateFormat("h a", Locale.getDefault());
    private final SimpleDateFormat exactFmt =
            new SimpleDateFormat("h:mm a", Locale.getDefault());

    public TimelineAdapter(List<TimelineEntry> entries, OnMealClickListener listener) {
        this.entries  = entries;
        this.listener = listener;
    }

    @Override
    public int getItemViewType(int position) {
        return entries.get(position).type;
    }

    public TimelineEntry getEntry(int position) {
        return entries.get(position);
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inf = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_NOW) {
            return new NowVH(inf.inflate(R.layout.item_timeline_now, parent, false));
        }
        return new MealVH(inf.inflate(R.layout.item_timeline_meal, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        final TimelineEntry entry = entries.get(position);
        if (holder instanceof NowVH) {
            ((NowVH) holder).tvNowPill.setText(entry.nowLabel);
            return;
        }

        MealVH vh = (MealVH) holder;
        final Meal meal = entry.meal;
        Date ts = meal.getTimestamp() != null ? meal.getTimestamp() : new Date();

        vh.tvTimeSlot.setText(hourFmt.format(ts).toLowerCase(Locale.getDefault()));
        vh.viewDot.setBackgroundTintList(ColorStateList.valueOf(entry.accentColor));
        vh.card.setAccentBarColor(entry.accentColor);

        String name = meal.getFoodName() != null ? meal.getFoodName() : "Meal";
        vh.tvFoodName.setText(name);
        vh.tvCalories.setText(String.format(Locale.getDefault(),
                "%.0f kcal", meal.getCalories()));

        int count = Math.max(1, meal.getItemCount());
        vh.tvItemsCount.setText(count == 1 ? "1 item" : count + " items");
        vh.tvExactTime.setText(exactFmt.format(ts));

        View.OnClickListener click = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (listener != null) {
                    listener.onMealClick(meal);
                }
            }
        };
        vh.card.setOnClickListener(click);
        vh.card.setOnMenuClickListener(click);
    }

    @Override
    public int getItemCount() {
        return entries.size();
    }

    static class MealVH extends RecyclerView.ViewHolder {
        SoftCard card;
        View     viewDot;
        TextView tvTimeSlot, tvFoodName, tvCalories, tvItemsCount, tvExactTime;

        MealVH(@NonNull View v) {
            super(v);
            card         = v.findViewById(R.id.card_timeline_meal);
            viewDot      = v.findViewById(R.id.view_dot);
            tvTimeSlot   = v.findViewById(R.id.tv_time_slot);
            tvFoodName   = v.findViewById(R.id.tv_food_name);
            tvCalories   = v.findViewById(R.id.tv_calories);
            tvItemsCount = v.findViewById(R.id.tv_items_count);
            tvExactTime  = v.findViewById(R.id.tv_exact_time);
        }
    }

    static class NowVH extends RecyclerView.ViewHolder {
        TextView tvNowPill;

        NowVH(@NonNull View v) {
            super(v);
            tvNowPill = v.findViewById(R.id.tv_now_pill);
        }
    }
}
