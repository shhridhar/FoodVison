package com.example.foodvison.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.foodvison.R;
import com.example.foodvison.activities.MealDetailActivity;
import com.example.foodvison.adapters.HistoryAdapter;
import com.example.foodvison.adapters.HistoryAdapter.HistoryItem;
import com.example.foodvison.models.Meal;
import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.QuerySnapshot;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * HistoryFragment.java — second tab: list of past meals grouped by date.
 *
 * Queries the Firestore subcollection users/{uid}/meals, ordered by
 * timestamp descending (newest first).  Meals are grouped under date
 * headers ("Today", "Yesterday", "17 Nov 2026", etc.).
 *
 * Tapping a meal opens MealDetailActivity with all the details.
 * Shows an "empty state" message when there are no meals yet.
 */
public class HistoryFragment extends Fragment {

    private static final String TAG = "HistoryFragment";

    private RecyclerView    recyclerView;
    private TextView        tvEmpty;
    private HistoryAdapter  adapter;
    private List<HistoryItem> displayList;   // mixed headers + meals

    // Firebase (nullable if not configured)
    private FirebaseAuth      auth;
    private FirebaseFirestore db;

    // Date formatters for grouping
    private final SimpleDateFormat dateKeyFmt =
            new SimpleDateFormat("yyyyMMdd", Locale.getDefault());
    private final SimpleDateFormat dateDisplayFmt =
            new SimpleDateFormat("dd MMM yyyy", Locale.getDefault());

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_history,
                                     container, false);

        // ── Firebase instances (with try-catch safety) ──────────
        try {
            auth = FirebaseAuth.getInstance();
            db   = FirebaseFirestore.getInstance();
        } catch (Exception e) {
            Log.w(TAG, "Firebase not configured: " + e.getMessage());
            auth = null;
            db   = null;
        }

        // ── Bind views ──────────────────────────────────────────
        recyclerView = view.findViewById(R.id.rv_meals);
        tvEmpty      = view.findViewById(R.id.tv_empty);

        // ── Set up RecyclerView with the grouped adapter ────────
        displayList = new ArrayList<>();
        adapter = new HistoryAdapter(displayList,
                new HistoryAdapter.OnMealClickListener() {
            @Override
            public void onMealClick(Meal meal) {
                // Open MealDetailActivity with this meal's data
                Intent intent = new Intent(getActivity(),
                        MealDetailActivity.class);
                intent.putExtra("food_name", meal.getFoodName());
                intent.putExtra("grams",     meal.getGrams());
                intent.putExtra("calories",  meal.getCalories());
                intent.putExtra("protein",   meal.getProtein());
                intent.putExtra("carbs",     meal.getCarbs());
                intent.putExtra("fat",       meal.getFat());
                intent.putExtra("timestamp", meal.getTimestamp() != null
                        ? meal.getTimestamp().getTime() : 0L);
                startActivity(intent);
            }
        });

        recyclerView.setLayoutManager(
                new LinearLayoutManager(getActivity()));
        recyclerView.setAdapter(adapter);

        return view;
    }

    /**
     * Called every time the fragment becomes visible.
     * Re-queries Firestore to pick up newly saved meals.
     */
    @Override
    public void onResume() {
        super.onResume();
        loadMeals();
    }

    // ────────────────────────────────────────────────────────────
    //  Data loading
    // ────────────────────────────────────────────────────────────

    /**
     * Queries the meals subcollection for the current user,
     * ordered by timestamp descending, groups them by date,
     * and refreshes the list.
     */
    private void loadMeals() {
        // If Firebase not configured, show empty state
        if (auth == null || db == null) {
            tvEmpty.setVisibility(View.VISIBLE);
            recyclerView.setVisibility(View.GONE);
            return;
        }

        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            tvEmpty.setVisibility(View.VISIBLE);
            recyclerView.setVisibility(View.GONE);
            return;
        }

        String uid = user.getUid();

        db.collection("users").document(uid).collection("meals")
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .get()
            .addOnSuccessListener(new OnSuccessListener<QuerySnapshot>() {
                @Override
                public void onSuccess(QuerySnapshot snapshots) {
                    // Build a flat list of Meal objects first
                    List<Meal> allMeals = new ArrayList<>();

                    for (QueryDocumentSnapshot doc : snapshots) {
                        Meal meal = parseMealDoc(doc);
                        allMeals.add(meal);
                    }

                    // Group meals by date and build the display list
                    buildGroupedList(allMeals);

                    // Toggle empty state vs list
                    if (allMeals.isEmpty()) {
                        tvEmpty.setVisibility(View.VISIBLE);
                        recyclerView.setVisibility(View.GONE);
                    } else {
                        tvEmpty.setVisibility(View.GONE);
                        recyclerView.setVisibility(View.VISIBLE);
                    }

                    adapter.notifyDataSetChanged();
                }
            })
            .addOnFailureListener(new OnFailureListener() {
                @Override
                public void onFailure(@NonNull Exception e) {
                    Log.e(TAG, "Failed to load meals", e);
                    if (getActivity() != null) {
                        Toast.makeText(getActivity(),
                                "Could not load meal history",
                                Toast.LENGTH_SHORT).show();
                    }
                }
            });
    }

    // ────────────────────────────────────────────────────────────
    //  Helpers
    // ────────────────────────────────────────────────────────────

    /**
     * Parses a Firestore document into a Meal object.
     * Builds a display name from the items array
     * ("chicken curry + 2 more").
     */
    private Meal parseMealDoc(QueryDocumentSnapshot doc) {
        Meal meal = new Meal();

        // Build display name from the items array
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items =
                (List<Map<String, Object>>) doc.get("items");
        if (items != null && !items.isEmpty()) {
            String firstName = (String) items.get(0).get("name");
            if (firstName != null) {
                firstName = firstName.replace("_", " ");
            } else {
                firstName = "Unknown";
            }
            if (items.size() > 1) {
                meal.setFoodName(firstName
                        + " + " + (items.size() - 1) + " more");
            } else {
                meal.setFoodName(firstName);
            }
        } else {
            meal.setFoodName("Unknown meal");
        }

        // Read totals
        Double c  = doc.getDouble("totalCalories");
        Double p  = doc.getDouble("totalProtein");
        Double cb = doc.getDouble("totalCarbs");
        Double f  = doc.getDouble("totalFat");

        meal.setGrams(0);  // not stored at top level
        meal.setCalories(c  != null ? c  : 0);
        meal.setProtein(p   != null ? p  : 0);
        meal.setCarbs(cb    != null ? cb : 0);
        meal.setFat(f       != null ? f  : 0);

        // Firestore Timestamp → java.util.Date
        com.google.firebase.Timestamp ts = doc.getTimestamp("timestamp");
        if (ts != null) {
            meal.setTimestamp(ts.toDate());
        } else {
            meal.setTimestamp(new Date());
        }

        return meal;
    }

    /**
     * Takes a time-sorted list of meals and builds the grouped
     * display list with date headers inserted between groups.
     *
     * "Today", "Yesterday", or "dd MMM yyyy" for older dates.
     */
    private void buildGroupedList(List<Meal> meals) {
        displayList.clear();

        // Compute today's and yesterday's date keys for labelling
        Calendar cal = Calendar.getInstance();
        String todayKey = dateKeyFmt.format(cal.getTime());

        cal.add(Calendar.DAY_OF_MONTH, -1);
        String yesterdayKey = dateKeyFmt.format(cal.getTime());

        String lastDateKey = "";  // tracks when the date group changes

        for (Meal meal : meals) {
            Date ts = meal.getTimestamp();
            if (ts == null) continue;

            String dateKey = dateKeyFmt.format(ts);

            // Insert a header when the date changes
            if (!dateKey.equals(lastDateKey)) {
                String label;
                if (dateKey.equals(todayKey)) {
                    label = "Today";
                } else if (dateKey.equals(yesterdayKey)) {
                    label = "Yesterday";
                } else {
                    label = dateDisplayFmt.format(ts);
                }
                displayList.add(HistoryItem.header(label));
                lastDateKey = dateKey;
            }

            // Add the meal row
            displayList.add(HistoryItem.meal(meal));
        }
    }
}
