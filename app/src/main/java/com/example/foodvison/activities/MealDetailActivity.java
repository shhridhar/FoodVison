package com.example.foodvison.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.foodvison.R;
import com.example.foodvison.utils.EdgeToEdge;
import com.google.android.material.appbar.MaterialToolbar;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * MealDetailActivity.java — full detail view of a single saved meal.
 *
 * Opened when the user taps a row in HistoryFragment.
 * Reads meal data from Intent extras and displays it.
 */
public class MealDetailActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_meal_detail);

        // ── Edge-to-edge ────────────────────────────────────────
        EdgeToEdge.apply(this, findViewById(android.R.id.content));

        // ── Toolbar with back arrow ─────────────────────────────
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        // ── Read meal data from Intent ──────────────────────────
        Intent data = getIntent();
        String foodName  = data.getStringExtra("food_name");
        double grams     = data.getDoubleExtra("grams",    0);
        double calories  = data.getDoubleExtra("calories", 0);
        double protein   = data.getDoubleExtra("protein",  0);
        double carbs     = data.getDoubleExtra("carbs",    0);
        double fat       = data.getDoubleExtra("fat",      0);
        long   tsMillis  = data.getLongExtra("timestamp",  0);

        // Format the timestamp for display
        String timeStr = "";
        if (tsMillis > 0) {
            SimpleDateFormat sdf = new SimpleDateFormat(
                    "dd MMM yyyy, hh:mm a", Locale.getDefault());
            timeStr = sdf.format(new Date(tsMillis));
        }

        // ── Bind views and populate ─────────────────────────────
        TextView tvFoodName  = findViewById(R.id.tv_food_name);
        TextView tvTimestamp = findViewById(R.id.tv_timestamp);
        TextView tvGrams     = findViewById(R.id.tv_grams);
        TextView tvCalories  = findViewById(R.id.tv_calories);
        TextView tvProtein   = findViewById(R.id.tv_protein);
        TextView tvCarbs     = findViewById(R.id.tv_carbs);
        TextView tvFat       = findViewById(R.id.tv_fat);

        String displayName = foodName != null ? foodName : "Unknown";
        tvFoodName.setText(displayName);
        tvTimestamp.setText(timeStr);
        // Hide grams if not available (new meal format stores totals only)
        if (grams > 0) {
            tvGrams.setText(String.format("Serving: %.0f g", grams));
        } else {
            tvGrams.setVisibility(View.GONE);
        }
        tvCalories.setText(String.format("Calories: %.1f kcal", calories));
        tvProtein.setText(String.format("Protein: %.1f g", protein));
        tvCarbs.setText(String.format("Carbs: %.1f g", carbs));
        tvFat.setText(String.format("Fat: %.1f g", fat));
    }
}
