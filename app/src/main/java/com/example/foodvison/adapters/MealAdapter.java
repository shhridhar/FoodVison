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
 * MealAdapter.java — RecyclerView adapter for the History list.
 *
 * Each row shows the food name, calories, and timestamp.
 * Tapping a row calls the OnMealClickListener so the fragment
 * can open MealDetailActivity.
 */
public class MealAdapter extends RecyclerView.Adapter<MealAdapter.MealViewHolder> {

    /** Callback interface – implemented by HistoryFragment */
    public interface OnMealClickListener {
        void onMealClick(Meal meal);
    }

    private final List<Meal> mealList;              // data source
    private final OnMealClickListener listener;     // click handler

    // Date formatter for displaying timestamps
    private final SimpleDateFormat sdf =
            new SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault());

    /** Constructor – takes the list and the click listener */
    public MealAdapter(List<Meal> mealList, OnMealClickListener listener) {
        this.mealList = mealList;
        this.listener = listener;
    }

    @NonNull
    @Override
    public MealViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        // Inflate the item_meal layout for each row
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_meal, parent, false);
        return new MealViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull MealViewHolder holder, int position) {
        // Get the meal at this position and bind its data to the views
        Meal meal = mealList.get(position);

        // Display food name with underscores replaced by spaces
        String displayName = meal.getFoodName() != null
                ? meal.getFoodName().replace("_", " ") : "Unknown";
        holder.tvFoodName.setText(displayName);
        holder.tvCalories.setText(String.format("%.0f kcal", meal.getCalories()));

        // Format the Date timestamp for display
        if (meal.getTimestamp() != null) {
            holder.tvTimestamp.setText(sdf.format(meal.getTimestamp()));
        } else {
            holder.tvTimestamp.setText("");
        }

        // Set click listener on the whole row
        holder.itemView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onMealClick(meal);
            }
        });
    }

    @Override
    public int getItemCount() {
        return mealList.size();
    }

    /**
     * ViewHolder – caches the views for one item_meal row.
     */
    static class MealViewHolder extends RecyclerView.ViewHolder {
        TextView tvFoodName;
        TextView tvCalories;
        TextView tvTimestamp;

        MealViewHolder(@NonNull View itemView) {
            super(itemView);
            tvFoodName  = itemView.findViewById(R.id.tv_food_name);
            tvCalories  = itemView.findViewById(R.id.tv_calories);
            tvTimestamp  = itemView.findViewById(R.id.tv_timestamp);
        }
    }
}
