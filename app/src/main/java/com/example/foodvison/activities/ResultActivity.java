package com.example.foodvison.activities;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.foodvison.R;
import com.example.foodvison.adapters.ResultItemAdapter;
import com.example.foodvison.models.FoodResultItem;
import com.example.foodvison.utils.EdgeToEdge;
import com.example.foodvison.utils.NotificationHelper;
import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.QuerySnapshot;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * ResultActivity.java — displays editable analysis results.
 *
 * Shows all food predictions from the Flask API in a RecyclerView.
 * Each row has an editable grams field — changing it recalculates
 * nutrients live.  The user can delete wrong items.
 *
 * "Save Meal" writes to Firestore at users/{uid}/meals/{auto-id}:
 *   - items  : list of { name, grams, calories, protein, carbs, fat }
 *   - totalCalories, totalProtein, totalCarbs, totalFat
 *   - timestamp : serverTimestamp
 *   - (no photo stored)
 *
 * After saving, checks notification limits and goes to MainActivity.
 */
public class ResultActivity extends AppCompatActivity
        implements ResultItemAdapter.OnItemChangedListener {

    private static final String TAG = "ResultActivity";

    // The list of food items the user can edit
    private ArrayList<FoodResultItem> itemList;
    private ResultItemAdapter adapter;

    // Totals views
    private TextView tvTotalCal, tvTotalProt, tvTotalCarb, tvTotalFat;
    private RecyclerView rvItems;
    private TextView     tvEmpty;
    private LinearLayout layoutBottom;

    // Flag to prevent saving the same meal twice
    private boolean isSaving = false;

    // Firebase
    private FirebaseFirestore db;
    private FirebaseAuth      auth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_result);

        // ── Edge-to-edge ────────────────────────────────────────
        EdgeToEdge.apply(this, findViewById(android.R.id.content));

        // ── Firebase instances ───────────────────────────────────
        try {
            db   = FirebaseFirestore.getInstance();
            auth = FirebaseAuth.getInstance();
        } catch (Exception e) {
            Log.w(TAG, "Firebase not configured: " + e.getMessage());
            db   = null;
            auth = null;
        }

        // ── Toolbar with back arrow ─────────────────────────────
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        // ── Bind totals views ───────────────────────────────────
        tvTotalCal  = findViewById(R.id.tv_total_calories);
        tvTotalProt = findViewById(R.id.tv_total_protein);
        tvTotalCarb = findViewById(R.id.tv_total_carbs);
        tvTotalFat  = findViewById(R.id.tv_total_fat);
        rvItems     = findViewById(R.id.rv_items);
        tvEmpty     = findViewById(R.id.tv_empty);
        layoutBottom = findViewById(R.id.layout_bottom);

        // ── Read the items from Intent ──────────────────────────
        @SuppressWarnings("unchecked")
        ArrayList<FoodResultItem> received =
                (ArrayList<FoodResultItem>) getIntent()
                        .getSerializableExtra("food_items");

        if (received != null && !received.isEmpty()) {
            itemList = received;
        } else {
            itemList = new ArrayList<>();
        }

        // ── Set up RecyclerView ─────────────────────────────────
        adapter = new ResultItemAdapter(itemList, this);
        rvItems.setLayoutManager(new LinearLayoutManager(this));
        rvItems.setAdapter(adapter);

        // ── Initial totals ──────────────────────────────────────
        updateTotals();

        // ── Save Meal button ────────────────────────────────────
        MaterialButton btnSave = findViewById(R.id.btn_save_meal);
        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveMealToFirestore();
            }
        });
    }

    // ════════════════════════════════════════════════════════════
    //  Callback from the adapter
    // ════════════════════════════════════════════════════════════

    /**
     * Called whenever grams are edited or an item is deleted.
     * Recalculates and refreshes the totals card.
     */
    @Override
    public void onItemsChanged() {
        updateTotals();
    }

    // ════════════════════════════════════════════════════════════
    //  Totals calculation
    // ════════════════════════════════════════════════════════════

    /**
     * Sums all items and updates the totals card.
     * Also hides/shows the empty state.
     */
    private void updateTotals() {
        if (itemList.isEmpty()) {
            rvItems.setVisibility(View.GONE);
            tvEmpty.setVisibility(View.VISIBLE);
            layoutBottom.setVisibility(View.GONE);
            return;
        }

        rvItems.setVisibility(View.VISIBLE);
        tvEmpty.setVisibility(View.GONE);
        layoutBottom.setVisibility(View.VISIBLE);

        double totalCal  = 0;
        double totalProt = 0;
        double totalCarb = 0;
        double totalFat  = 0;

        for (FoodResultItem item : itemList) {
            totalCal  += item.getCalories();
            totalProt += item.getProtein();
            totalCarb += item.getCarbs();
            totalFat  += item.getFat();
        }

        tvTotalCal.setText(String.format("Cal: %.1f kcal", totalCal));
        tvTotalProt.setText(String.format("Prot: %.1f g",  totalProt));
        tvTotalCarb.setText(String.format("Carbs: %.1f g", totalCarb));
        tvTotalFat.setText(String.format("Fat: %.1f g",    totalFat));
    }

    // ════════════════════════════════════════════════════════════
    //  Save to Firestore: users/{uid}/meals/{auto-id}
    // ════════════════════════════════════════════════════════════

    /**
     * Writes the meal document with an items array and totals.
     * Path: users/{uid}/meals/{auto-id}
     */
    private void saveMealToFirestore() {
        // Guard: prevent double-tapping the Save button
        if (isSaving) return;

        if (itemList.isEmpty()) {
            Toast.makeText(this,
                    "No items to save — go back and analyze again",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        // If Firebase isn't configured, skip with a toast
        if (db == null || auth == null || auth.getCurrentUser() == null) {
            Toast.makeText(this,
                    "Firebase not configured – meal not saved",
                    Toast.LENGTH_LONG).show();
            goToMain();
            return;
        }

        FirebaseUser user = auth.getCurrentUser();
        String uid = user.getUid();

        // ── Build the items array ───────────────────────────────
        List<Map<String, Object>> itemsArray = new ArrayList<>();
        double totalCal  = 0;
        double totalProt = 0;
        double totalCarb = 0;
        double totalFat  = 0;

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

        // ── Build the meal document ─────────────────────────────
        Map<String, Object> meal = new HashMap<>();
        meal.put("items",         itemsArray);
        meal.put("totalCalories", totalCal);
        meal.put("totalProtein",  totalProt);
        meal.put("totalCarbs",    totalCarb);
        meal.put("totalFat",      totalFat);
        meal.put("timestamp",     FieldValue.serverTimestamp());

        // ── Disable button while saving ─────────────────────────
        isSaving = true;
        final MaterialButton btnSave = findViewById(R.id.btn_save_meal);
        btnSave.setEnabled(false);
        btnSave.setText("Saving…");

        // ── Write to Firestore: users/{uid}/meals ───────────────
        db.collection("users").document(uid)
            .collection("meals").add(meal)
            .addOnSuccessListener(new OnSuccessListener<DocumentReference>() {
                @Override
                public void onSuccess(DocumentReference docRef) {
                    Toast.makeText(ResultActivity.this,
                            "Meal saved!", Toast.LENGTH_SHORT).show();
                    checkNotificationLimits();
                }
            })
            .addOnFailureListener(new OnFailureListener() {
                @Override
                public void onFailure(@NonNull Exception e) {
                    Toast.makeText(ResultActivity.this,
                            "Error saving: " + e.getMessage(),
                            Toast.LENGTH_LONG).show();
                    isSaving = false;
                    btnSave.setEnabled(true);
                    btnSave.setText(R.string.btn_save_meal);
                }
            });
    }

    // ════════════════════════════════════════════════════════════
    //  Notification check after saving
    // ════════════════════════════════════════════════════════════

    /**
     * Queries today's meals from users/{uid}/meals, sums nutrients,
     * loads user targets, then calls NotificationHelper.
     */
    private void checkNotificationLimits() {
        final FirebaseUser user = auth.getCurrentUser();
        if (user == null) { goToMain(); return; }

        final String uid = user.getUid();

        // Start and end of today (midnight to midnight)
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        Date startOfToday = cal.getTime();

        cal.add(Calendar.DAY_OF_MONTH, 1);
        Date startOfTomorrow = cal.getTime();

        final String todayStr = new SimpleDateFormat("yyyy-MM-dd",
                Locale.getDefault()).format(new Date());

        // Query today's meals from the subcollection
        db.collection("users").document(uid).collection("meals")
            .whereGreaterThanOrEqualTo("timestamp", startOfToday)
            .whereLessThan("timestamp", startOfTomorrow)
            .get()
            .addOnSuccessListener(new OnSuccessListener<QuerySnapshot>() {
                @Override
                public void onSuccess(QuerySnapshot snapshots) {
                    double tCal  = 0;
                    double tProt = 0;
                    double tCarb = 0;
                    double tFat  = 0;

                    for (QueryDocumentSnapshot doc : snapshots) {
                        Double c  = doc.getDouble("totalCalories");
                        Double p  = doc.getDouble("totalProtein");
                        Double cb = doc.getDouble("totalCarbs");
                        Double f  = doc.getDouble("totalFat");

                        if (c  != null) tCal  += c;
                        if (p  != null) tProt += p;
                        if (cb != null) tCarb += cb;
                        if (f  != null) tFat  += f;
                    }

                    loadTargetsAndNotify(tCal, tProt, tCarb, tFat, todayStr);
                }
            })
            .addOnFailureListener(new OnFailureListener() {
                @Override
                public void onFailure(@NonNull Exception e) {
                    Log.e(TAG, "Failed to query meals for notification", e);
                    goToMain();
                }
            });
    }

    /**
     * Loads user targets from Firestore, fires notifications if any
     * nutrient is ≥ 90% or ≥ 100%.
     */
    private void loadTargetsAndNotify(final double totalCal,
                                      final double totalProt,
                                      final double totalCarb,
                                      final double totalFat,
                                      final String todayStr) {
        // Guard: user may have signed out between save and callback
        if (auth == null || auth.getCurrentUser() == null) {
            goToMain();
            return;
        }
        String uid = auth.getCurrentUser().getUid();

        db.collection("users").document(uid).get()
            .addOnSuccessListener(new OnSuccessListener<DocumentSnapshot>() {
                @Override
                public void onSuccess(DocumentSnapshot doc) {
                    int targetCal  = 2000;
                    int targetProt = 60;
                    int targetCarb = 250;
                    int targetFat  = 65;

                    if (doc.exists()) {
                        if (doc.getLong("calorieTarget") != null)
                            targetCal = doc.getLong("calorieTarget").intValue();
                        if (doc.getLong("proteinTarget") != null)
                            targetProt = doc.getLong("proteinTarget").intValue();
                        if (doc.getLong("carbsTarget") != null)
                            targetCarb = doc.getLong("carbsTarget").intValue();
                        if (doc.getLong("fatTarget") != null)
                            targetFat = doc.getLong("fatTarget").intValue();
                    }

                    NotificationHelper.checkAndNotify(
                            ResultActivity.this,
                            totalCal, totalProt, totalCarb, totalFat,
                            targetCal, targetProt, targetCarb, targetFat,
                            todayStr);

                    goToMain();
                }
            })
            .addOnFailureListener(new OnFailureListener() {
                @Override
                public void onFailure(@NonNull Exception e) {
                    Log.e(TAG, "Failed to load targets", e);
                    goToMain();
                }
            });
    }

    /** Navigates to MainActivity and clears the back stack. */
    private void goToMain() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP
                      | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
        finish();
    }
}
