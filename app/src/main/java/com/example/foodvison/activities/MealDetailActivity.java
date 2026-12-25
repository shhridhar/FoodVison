package com.example.foodvison.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.foodvison.R;
import com.example.foodvison.adapters.ResultItemAdapter;
import com.example.foodvison.models.FoodResultItem;
import com.example.foodvison.utils.EdgeToEdge;
import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * MealDetailActivity — view, edit grams, swipe-remove items (with Undo),
 * save updates back to Firestore, or delete the whole meal.
 */
public class MealDetailActivity extends AppCompatActivity
        implements ResultItemAdapter.OnItemChangedListener {

    private String docId;
    private final ArrayList<FoodResultItem> itemList = new ArrayList<>();
    private ResultItemAdapter adapter;

    private TextView tvFoodName, tvTimestamp, tvGrams, tvCalories, tvProtein, tvCarbs, tvFat;
    private RecyclerView rvItems;
    private MaterialButton btnSaveChanges, btnDeleteMeal;

    private FirebaseAuth      auth;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_meal_detail);
        EdgeToEdge.apply(this, findViewById(android.R.id.content));

        try {
            auth = FirebaseAuth.getInstance();
            db   = FirebaseFirestore.getInstance();
        } catch (Exception e) {
            auth = null;
            db   = null;
        }

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        bindViews();
        loadFromIntent();
        setupRecyclerView();
        refreshHeaderTotals();
        setupActions();
    }

    private void bindViews() {
        tvFoodName     = findViewById(R.id.tv_food_name);
        tvTimestamp    = findViewById(R.id.tv_timestamp);
        tvGrams        = findViewById(R.id.tv_grams);
        tvCalories     = findViewById(R.id.tv_calories);
        tvProtein      = findViewById(R.id.tv_protein);
        tvCarbs        = findViewById(R.id.tv_carbs);
        tvFat          = findViewById(R.id.tv_fat);
        rvItems        = findViewById(R.id.rv_detail_items);
        btnSaveChanges = findViewById(R.id.btn_save_changes);
        btnDeleteMeal  = findViewById(R.id.btn_delete_meal);
    }

    private void loadFromIntent() {
        Intent data = getIntent();
        docId           = data.getStringExtra("doc_id");
        String foodName = data.getStringExtra("food_name");
        double grams    = data.getDoubleExtra("grams",    0);
        double calories = data.getDoubleExtra("calories", 0);
        double protein  = data.getDoubleExtra("protein",  0);
        double carbs    = data.getDoubleExtra("carbs",    0);
        double fat      = data.getDoubleExtra("fat",      0);
        long   tsMillis = data.getLongExtra("timestamp",  0);
        String itemsJson = data.getStringExtra("items_json");

        tvFoodName.setText(foodName != null ? foodName : "Meal");

        if (tsMillis > 0) {
            SimpleDateFormat sdf = new SimpleDateFormat(
                    "EEE, dd MMM yyyy • hh:mm a", Locale.getDefault());
            tvTimestamp.setText(sdf.format(new Date(tsMillis)));
        }

        itemList.clear();
        if (itemsJson != null && !itemsJson.isEmpty()) {
            try {
                JSONArray arr = new JSONArray(itemsJson);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    double g = o.optDouble("grams", 100);
                    itemList.add(new FoodResultItem(
                            o.optString("name", "food"),
                            1.0,
                            g > 0 ? g : 100,
                            o.optDouble("calories", 0),
                            o.optDouble("protein", 0),
                            o.optDouble("carbs", 0),
                            o.optDouble("fat", 0)
                    ));
                }
            } catch (Exception ignored) { }
        }

        if (itemList.isEmpty()) {
            itemList.add(new FoodResultItem(
                    foodName != null ? foodName : "Meal",
                    1.0,
                    grams > 0 ? grams : 150,
                    calories, protein, carbs, fat
            ));
        }

        boolean canEditFirestore = (docId != null && auth != null
                && auth.getCurrentUser() != null && db != null);
        if (!canEditFirestore) {
            btnSaveChanges.setEnabled(false);
            btnDeleteMeal.setEnabled(false);
        }
    }

    private void setupRecyclerView() {
        adapter = new ResultItemAdapter(itemList, this);
        rvItems.setLayoutManager(new LinearLayoutManager(this));
        rvItems.setAdapter(adapter);

        ItemTouchHelper.SimpleCallback swipe = new ItemTouchHelper.SimpleCallback(
                0, ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT) {
            @Override
            public boolean onMove(@NonNull RecyclerView rv,
                                  @NonNull RecyclerView.ViewHolder vh,
                                  @NonNull RecyclerView.ViewHolder target) {
                return false;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder vh, int direction) {
                final int pos = vh.getAdapterPosition();
                if (pos == RecyclerView.NO_POSITION || pos >= itemList.size()) return;
                final FoodResultItem removed = itemList.remove(pos);
                adapter.notifyItemRemoved(pos);
                refreshHeaderTotals();

                Snackbar sb = Snackbar.make(rvItems,
                        "Removed " + removed.getDisplayName(), Snackbar.LENGTH_LONG);
                sb.setActionTextColor(
                        ContextCompat.getColor(MealDetailActivity.this, R.color.ds_accent_start));
                sb.setAction("UNDO", new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        int insertAt = Math.min(pos, itemList.size());
                        itemList.add(insertAt, removed);
                        adapter.notifyItemInserted(insertAt);
                        refreshHeaderTotals();
                    }
                });
                sb.show();
            }
        };
        new ItemTouchHelper(swipe).attachToRecyclerView(rvItems);
    }

    @Override
    public void onItemsChanged() {
        refreshHeaderTotals();
    }

    private void refreshHeaderTotals() {
        double g = 0, cal = 0, prot = 0, carb = 0, fat = 0;
        for (FoodResultItem item : itemList) {
            g    += item.grams;
            cal  += item.getCalories();
            prot += item.getProtein();
            carb += item.getCarbs();
            fat  += item.getFat();
        }
        tvGrams.setText(String.format(Locale.getDefault(), "Total weight: %.0f g", g));
        tvCalories.setText(String.format(Locale.getDefault(), "Calories: %.0f kcal", cal));
        tvProtein.setText(String.format(Locale.getDefault(), "Prot: %.1f g", prot));
        tvCarbs.setText(String.format(Locale.getDefault(), "Carbs: %.1f g", carb));
        tvFat.setText(String.format(Locale.getDefault(), "Fat: %.1f g", fat));
    }

    private void setupActions() {
        btnSaveChanges.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveUpdatedMeal();
            }
        });

        btnDeleteMeal.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                deleteEntireMeal();
            }
        });
    }

    private void saveUpdatedMeal() {
        if (docId == null || auth == null || auth.getCurrentUser() == null || db == null) {
            finish();
            return;
        }
        if (itemList.isEmpty()) {
            deleteEntireMeal();
            return;
        }

        String uid = auth.getCurrentUser().getUid();
        List<Map<String, Object>> itemsArray = new ArrayList<>();
        double totalCal = 0, totalProt = 0, totalCarb = 0, totalFat = 0;

        for (FoodResultItem item : itemList) {
            Map<String, Object> m = new HashMap<>();
            m.put("name",     item.name);
            m.put("grams",    item.grams);
            m.put("calories", item.getCalories());
            m.put("protein",  item.getProtein());
            m.put("carbs",    item.getCarbs());
            m.put("fat",      item.getFat());
            itemsArray.add(m);

            totalCal  += item.getCalories();
            totalProt += item.getProtein();
            totalCarb += item.getCarbs();
            totalFat  += item.getFat();
        }

        Map<String, Object> updates = new HashMap<>();
        updates.put("items",         itemsArray);
        updates.put("totalCalories", totalCal);
        updates.put("totalProtein",  totalProt);
        updates.put("totalCarbs",    totalCarb);
        updates.put("totalFat",      totalFat);

        btnSaveChanges.setEnabled(false);
        db.collection("users").document(uid).collection("meals").document(docId)
            .update(updates)
            .addOnSuccessListener(new OnSuccessListener<Void>() {
                @Override
                public void onSuccess(Void unused) {
                    Toast.makeText(MealDetailActivity.this,
                            "Meal updated", Toast.LENGTH_SHORT).show();
                    finish();
                }
            })
            .addOnFailureListener(new OnFailureListener() {
                @Override
                public void onFailure(@NonNull Exception e) {
                    btnSaveChanges.setEnabled(true);
                    Toast.makeText(MealDetailActivity.this,
                            "Update failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                }
            });
    }

    private void deleteEntireMeal() {
        if (docId == null || auth == null || auth.getCurrentUser() == null || db == null) {
            finish();
            return;
        }
        String uid = auth.getCurrentUser().getUid();
        btnDeleteMeal.setEnabled(false);

        db.collection("users").document(uid).collection("meals").document(docId)
            .delete()
            .addOnSuccessListener(new OnSuccessListener<Void>() {
                @Override
                public void onSuccess(Void unused) {
                    Toast.makeText(MealDetailActivity.this,
                            "Meal deleted", Toast.LENGTH_SHORT).show();
                    finish();
                }
            })
            .addOnFailureListener(new OnFailureListener() {
                @Override
                public void onFailure(@NonNull Exception e) {
                    btnDeleteMeal.setEnabled(true);
                    Toast.makeText(MealDetailActivity.this,
                            "Delete failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                }
            });
    }
}
