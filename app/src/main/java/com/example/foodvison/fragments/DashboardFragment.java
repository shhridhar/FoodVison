package com.example.foodvison.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.foodvison.R;
import com.example.foodvison.activities.CaptureActivity;
import com.example.foodvison.activities.MealDetailActivity;
import com.example.foodvison.adapters.MealAdapter;
import com.example.foodvison.models.Meal;
import com.example.foodvison.utils.NotificationHelper;
import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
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
 * DashboardFragment — first tab: today's nutrient summary + meals list.
 *
 * Redesigned layout:
 *   - Header: avatar, greeting, user name, settings button
 *   - Glass panel: calorie headline + 3 slim progress bars
 *   - SoftCard empty state or RecyclerView of today's meals
 *
 * No FAB here — the centre button in FloatingBottomNav handles capture.
 */
public class DashboardFragment extends Fragment {

    private static final String TAG = "DashboardFragment";

    // Today's eaten totals
    private int eatenCal  = 0;
    private int eatenProt = 0;
    private int eatenCarb = 0;
    private int eatenFat  = 0;

    // Firebase
    private FirebaseAuth      firebaseAuth;
    private FirebaseFirestore firestore;

    // Today's meals
    private List<Meal>    todayMealList;
    private MealAdapter   mealAdapter;
    private RecyclerView  rvTodayMeals;
    private View          tvNoMeals;  // SoftCard (View, not TextView)

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_dashboard,
                                     container, false);

        // ── Greeting text ───────────────────────────────────────
        TextView tvDate = view.findViewById(R.id.tv_date);
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        String greeting;
        if (hour < 12)      greeting = "Good morning ☀️";
        else if (hour < 17) greeting = "Good afternoon 👋";
        else                greeting = "Good evening 🌙";
        tvDate.setText(greeting);

        // ── Firebase instances ──────────────────────────────────
        try {
            firebaseAuth = FirebaseAuth.getInstance();
            firestore    = FirebaseFirestore.getInstance();
        } catch (Exception e) {
            Log.w(TAG, "Firebase not configured: " + e.getMessage());
            firebaseAuth = null;
            firestore    = null;
        }

        // ── Load user name ──────────────────────────────────────
        loadUserName(view);

        // ── Set up Today's Meals RecyclerView ───────────────────
        rvTodayMeals = view.findViewById(R.id.rv_today_meals);
        tvNoMeals    = view.findViewById(R.id.tv_no_meals);

        todayMealList = new ArrayList<>();

        mealAdapter = new MealAdapter(todayMealList,
                new MealAdapter.OnMealClickListener() {
            @Override
            public void onMealClick(Meal meal) {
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

        rvTodayMeals.setLayoutManager(
                new LinearLayoutManager(getActivity()));
        rvTodayMeals.setAdapter(mealAdapter);

        // ── Settings button ─────────────────────────────────────
        View btnSettings = view.findViewById(R.id.btn_settings);
        if (btnSettings != null) {
            btnSettings.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    // Could open profile or settings — for now just toast
                    Toast.makeText(getActivity(), "Settings",
                            Toast.LENGTH_SHORT).show();
                }
            });
        }

        // ── Load data ───────────────────────────────────────────
        loadTodaysMealsAndTargets(view);

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        View view = getView();
        if (view != null) {
            loadTodaysMealsAndTargets(view);
        }
    }

    // ────────────────────────────────────────────────────────────
    //  Load user name from Firestore
    // ────────────────────────────────────────────────────────────

    private void loadUserName(final View view) {
        if (firebaseAuth == null || firestore == null) return;
        FirebaseUser user = firebaseAuth.getCurrentUser();
        if (user == null) return;

        final TextView tvName = view.findViewById(R.id.tv_user_name);

        // Try display name first
        if (user.getDisplayName() != null
                && !user.getDisplayName().isEmpty()) {
            tvName.setText(user.getDisplayName());
            return;
        }

        // Fall back to Firestore document
        firestore.collection("users").document(user.getUid()).get()
            .addOnSuccessListener(new OnSuccessListener<DocumentSnapshot>() {
                @Override
                public void onSuccess(DocumentSnapshot doc) {
                    if (doc.exists() && doc.getString("name") != null) {
                        tvName.setText(doc.getString("name"));
                    }
                }
            });
    }

    // ────────────────────────────────────────────────────────────
    //  Data loading
    // ────────────────────────────────────────────────────────────

    private void loadTodaysMealsAndTargets(final View view) {
        if (firebaseAuth == null || firestore == null) {
            showBars(view, 2000, 60, 250, 65);
            showEmptyState();
            return;
        }

        FirebaseUser user = firebaseAuth.getCurrentUser();
        if (user == null) {
            showBars(view, 2000, 60, 250, 65);
            showEmptyState();
            return;
        }

        final String uid = user.getUid();

        // Start and end of today
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        Date startOfToday = cal.getTime();

        cal.add(Calendar.DAY_OF_MONTH, 1);
        Date startOfTomorrow = cal.getTime();

        firestore.collection("users").document(uid).collection("meals")
            .whereGreaterThanOrEqualTo("timestamp", startOfToday)
            .whereLessThan("timestamp", startOfTomorrow)
            .get()
            .addOnSuccessListener(new OnSuccessListener<QuerySnapshot>() {
                @Override
                public void onSuccess(QuerySnapshot snapshots) {
                    eatenCal  = 0;
                    eatenProt = 0;
                    eatenCarb = 0;
                    eatenFat  = 0;
                    todayMealList.clear();

                    for (QueryDocumentSnapshot doc : snapshots) {
                        Double c  = doc.getDouble("totalCalories");
                        Double p  = doc.getDouble("totalProtein");
                        Double cb = doc.getDouble("totalCarbs");
                        Double f  = doc.getDouble("totalFat");

                        if (c  != null) eatenCal  += (int) Math.round(c);
                        if (p  != null) eatenProt += (int) Math.round(p);
                        if (cb != null) eatenCarb += (int) Math.round(cb);
                        if (f  != null) eatenFat  += (int) Math.round(f);

                        Meal meal = new Meal();

                        @SuppressWarnings("unchecked")
                        List<Map<String, Object>> items =
                                (List<Map<String, Object>>) doc.get("items");
                        if (items != null && !items.isEmpty()) {
                            String firstName =
                                    (String) items.get(0).get("name");
                            if (firstName != null) {
                                firstName = firstName.replace("_", " ");
                            } else {
                                firstName = "Unknown";
                            }
                            if (items.size() > 1) {
                                meal.setFoodName(firstName
                                        + " + " + (items.size() - 1)
                                        + " more");
                            } else {
                                meal.setFoodName(firstName);
                            }
                        } else {
                            meal.setFoodName("Unknown meal");
                        }

                        meal.setGrams(0);
                        meal.setCalories(c  != null ? c  : 0);
                        meal.setProtein(p   != null ? p  : 0);
                        meal.setCarbs(cb    != null ? cb : 0);
                        meal.setFat(f       != null ? f  : 0);

                        com.google.firebase.Timestamp ts =
                                doc.getTimestamp("timestamp");
                        if (ts != null) {
                            meal.setTimestamp(ts.toDate());
                        } else {
                            meal.setTimestamp(new Date());
                        }

                        todayMealList.add(meal);
                    }

                    if (todayMealList.isEmpty()) {
                        showEmptyState();
                    } else {
                        tvNoMeals.setVisibility(View.GONE);
                        rvTodayMeals.setVisibility(View.VISIBLE);
                    }
                    mealAdapter.notifyDataSetChanged();

                    loadTargetsAndDisplay(view);
                }
            })
            .addOnFailureListener(new OnFailureListener() {
                @Override
                public void onFailure(@NonNull Exception e) {
                    Log.e(TAG, "Failed to query meals", e);
                    if (getActivity() != null) {
                        Toast.makeText(getActivity(),
                                "Could not load meals",
                                Toast.LENGTH_SHORT).show();
                    }
                    showBars(view, 2000, 60, 250, 65);
                    showEmptyState();
                }
            });
    }

    private void loadTargetsAndDisplay(final View view) {
        FirebaseUser user = firebaseAuth.getCurrentUser();
        if (user == null) {
            showBars(view, 2000, 60, 250, 65);
            return;
        }

        firestore.collection("users").document(user.getUid()).get()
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

                    showBars(view, targetCal, targetProt, targetCarb, targetFat);

                    if (getActivity() != null) {
                        String todayStr = new SimpleDateFormat(
                                "yyyy-MM-dd", Locale.getDefault())
                                .format(new Date());
                        NotificationHelper.checkAndNotify(
                                getActivity(),
                                eatenCal, eatenProt, eatenCarb, eatenFat,
                                targetCal, targetProt, targetCarb, targetFat,
                                todayStr);
                    }
                }
            })
            .addOnFailureListener(new OnFailureListener() {
                @Override
                public void onFailure(@NonNull Exception e) {
                    if (getActivity() != null) {
                        Toast.makeText(getActivity(),
                                "Could not load targets",
                                Toast.LENGTH_SHORT).show();
                    }
                    showBars(view, 2000, 60, 250, 65);
                }
            });
    }

    // ────────────────────────────────────────────────────────────
    //  UI helpers
    // ────────────────────────────────────────────────────────────

    /**
     * Updates the calorie headline and three slim progress bars.
     */
    private void showBars(View view, int targetCal, int targetProt,
                          int targetCarb, int targetFat) {

        // Calorie headline (large text)
        TextView tvCalHeadline = view.findViewById(R.id.tv_cal_headline);
        if (tvCalHeadline != null) {
            tvCalHeadline.setText(String.format(Locale.getDefault(),
                    "%d / %d kcal", eatenCal, targetCal));
        }

        // Protein
        ProgressBar progProt = view.findViewById(R.id.progress_protein);
        TextView tvProtVal   = view.findViewById(R.id.tv_protein_val);
        if (progProt != null) {
            progProt.setProgress(percent(eatenProt, targetProt));
        }
        if (tvProtVal != null) {
            tvProtVal.setText(String.format(Locale.getDefault(),
                    "%d / %d g", eatenProt, targetProt));
        }

        // Carbs
        ProgressBar progCarb = view.findViewById(R.id.progress_carbs);
        TextView tvCarbVal   = view.findViewById(R.id.tv_carbs_val);
        if (progCarb != null) {
            progCarb.setProgress(percent(eatenCarb, targetCarb));
        }
        if (tvCarbVal != null) {
            tvCarbVal.setText(String.format(Locale.getDefault(),
                    "%d / %d g", eatenCarb, targetCarb));
        }

        // Fat
        ProgressBar progFat = view.findViewById(R.id.progress_fat);
        TextView tvFatVal   = view.findViewById(R.id.tv_fat_val);
        if (progFat != null) {
            progFat.setProgress(percent(eatenFat, targetFat));
        }
        if (tvFatVal != null) {
            tvFatVal.setText(String.format(Locale.getDefault(),
                    "%d / %d g", eatenFat, targetFat));
        }
    }

    private void showEmptyState() {
        if (tvNoMeals != null) {
            tvNoMeals.setVisibility(View.VISIBLE);
        }
        if (rvTodayMeals != null) {
            rvTodayMeals.setVisibility(View.GONE);
        }
    }

    private int percent(int eaten, int target) {
        if (target <= 0) return 0;
        int pct = (int) ((eaten / (float) target) * 100);
        return Math.min(pct, 100);
    }
}
