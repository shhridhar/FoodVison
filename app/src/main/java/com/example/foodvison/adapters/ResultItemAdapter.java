package com.example.foodvison.adapters;

import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.foodvison.R;
import com.example.foodvison.models.FoodResultItem;

import java.util.List;

/**
 * ResultItemAdapter.java — RecyclerView adapter for the Result screen.
 *
 * Each row shows one food prediction with:
 *   - Food name + delete button
 *   - Confidence percentage
 *   - Editable grams field (typing recalculates nutrients live)
 *   - Calories, protein, carbs, fat (auto-updated)
 *
 * When grams change or an item is deleted, the adapter calls
 * the OnItemChangedListener so ResultActivity can update the
 * totals card at the bottom.
 */
public class ResultItemAdapter
        extends RecyclerView.Adapter<ResultItemAdapter.ItemViewHolder> {

    // ── Callback interface ──────────────────────────────────────

    /**
     * Implemented by ResultActivity to know when to recalculate totals.
     */
    public interface OnItemChangedListener {
        /** Called when any item's grams change or an item is deleted */
        void onItemsChanged();
    }

    // ── Fields ──────────────────────────────────────────────────

    private final List<FoodResultItem>  items;
    private final OnItemChangedListener listener;

    // ── Constructor ─────────────────────────────────────────────

    public ResultItemAdapter(List<FoodResultItem> items,
                             OnItemChangedListener listener) {
        this.items    = items;
        this.listener = listener;
    }

    // ── RecyclerView overrides ──────────────────────────────────

    @NonNull
    @Override
    public ItemViewHolder onCreateViewHolder(@NonNull ViewGroup parent,
                                             int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_result_food, parent, false);
        return new ItemViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ItemViewHolder holder, int position) {
        FoodResultItem item = items.get(position);

        // ── Food name & confidence ──────────────────────────────
        holder.tvFoodName.setText(item.getDisplayName());
        holder.tvConfidence.setText(
                String.format("Confidence: %.1f%%", item.confidence * 100));

        // ── Grams field ─────────────────────────────────────────
        // Remove any previous TextWatcher to avoid infinite loops
        if (holder.gramsWatcher != null) {
            holder.etGrams.removeTextChangedListener(holder.gramsWatcher);
        }
        holder.etGrams.setText(String.format("%.0f", item.grams));

        // ── Nutrient labels ─────────────────────────────────────
        updateNutrientLabels(holder, item);

        // ── Grams TextWatcher — recalculates when user edits ────
        holder.gramsWatcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start,
                                          int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start,
                                      int before, int count) { }

            @Override
            public void afterTextChanged(Editable s) {
                String text = s.toString().trim();
                if (text.isEmpty()) return;

                try {
                    double newGrams = Double.parseDouble(text);
                    item.grams = newGrams;

                    // Update the nutrient labels in this row
                    updateNutrientLabels(holder, item);

                    // Tell the Activity to recalculate totals
                    listener.onItemsChanged();
                } catch (NumberFormatException e) {
                    // User typed something invalid – ignore
                }
            }
        };
        holder.etGrams.addTextChangedListener(holder.gramsWatcher);

        // ── Delete button ───────────────────────────────────────
        holder.btnDelete.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int pos = holder.getAdapterPosition();
                if (pos != RecyclerView.NO_POSITION && pos < items.size()) {
                    items.remove(pos);
                    notifyItemRemoved(pos);
                    notifyItemRangeChanged(pos, items.size());
                    listener.onItemsChanged();
                }
            }
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    // ── Helper: update the four nutrient labels ─────────────────

    private void updateNutrientLabels(ItemViewHolder holder,
                                      FoodResultItem item) {
        holder.tvCalories.setText(
                String.format("Cal: %.1f kcal", item.getCalories()));
        holder.tvProtein.setText(
                String.format("Prot: %.1f g", item.getProtein()));
        holder.tvCarbs.setText(
                String.format("Carbs: %.1f g", item.getCarbs()));
        holder.tvFat.setText(
                String.format("Fat: %.1f g", item.getFat()));
    }

    // ── ViewHolder ──────────────────────────────────────────────

    static class ItemViewHolder extends RecyclerView.ViewHolder {
        TextView    tvFoodName, tvConfidence;
        EditText    etGrams;
        TextView    tvCalories, tvProtein, tvCarbs, tvFat;
        ImageButton btnDelete;
        TextWatcher gramsWatcher;  // stored so we can remove it

        ItemViewHolder(@NonNull View itemView) {
            super(itemView);
            tvFoodName   = itemView.findViewById(R.id.tv_food_name);
            tvConfidence = itemView.findViewById(R.id.tv_confidence);
            etGrams      = itemView.findViewById(R.id.et_grams);
            tvCalories   = itemView.findViewById(R.id.tv_calories);
            tvProtein    = itemView.findViewById(R.id.tv_protein);
            tvCarbs      = itemView.findViewById(R.id.tv_carbs);
            tvFat        = itemView.findViewById(R.id.tv_fat);
            btnDelete    = itemView.findViewById(R.id.btn_delete);
        }
    }
}
