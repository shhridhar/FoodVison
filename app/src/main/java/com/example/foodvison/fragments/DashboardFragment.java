package com.example.foodvison.fragments;

import android.animation.ValueAnimator;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.foodvison.R;
import com.example.foodvison.activities.CaptureActivity;
import com.example.foodvison.activities.MainActivity;
import com.example.foodvison.activities.MealDetailActivity;
import com.example.foodvison.activities.ResultActivity;
import com.example.foodvison.activities.SetTargetsActivity;
import com.example.foodvison.adapters.HomeMealAdapter;
import com.example.foodvison.designsystem.WeekSelector;
import com.example.foodvison.models.HomeMealCard;
import com.example.foodvison.models.Meal;
import com.example.foodvison.utils.AnimHelper;
import com.example.foodvison.utils.MealParseHelper;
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
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * DashboardFragment — Home screen with header, glass search bar,
 * horizontal Meals carousel (Breakfast, Lunch, Dinner, Snacks), and
 * pinned GlassBottomSheet ("Today's progress") with WeekSelector & macro bars.
 */
public class DashboardFragment extends Fragment {

    private static final String TAG = "DashboardFragment";

    // Firebase
    private FirebaseAuth      firebaseAuth;
    private FirebaseFirestore firestore;

    // Views
    private WeekSelector    weekSelector;
    private RecyclerView    rvTodayMeals;
    private View            tvNoMeals;
    private View            progressSheet;
    private TextView        tvProgressSection;
    private TextView        tvCalHeadline, tvCalSubtitle, tvCalStatus;
    private ProgressBar     progProt, progCarb, progFat;
    private TextView        tvProtVal, tvCarbVal, tvFatVal;
    private TextView        tvProtStatus, tvCarbStatus, tvFatStatus;

    // Carousel data
    private final List<HomeMealCard> mealCards = new ArrayList<>();
    private HomeMealAdapter          homeMealAdapter;

    // Week data keyed by "yyyy-MM-dd"
    private final Map<String, DaySummary> weekMap = new HashMap<>();
    private final Map<Meal, Integer>      itemCountByMeal = new HashMap<>();

    // Daily targets (loaded from Firestore users/{uid})
    private int targetCal  = 2000;
    private int targetProt = 60;
    private int targetCarb = 250;
    private int targetFat  = 65;

    // Currently shown animated values (so day switching animates from old -> new)
    private int displayedCal  = 0;
    private int displayedProt = 0;
    private int displayedCarb = 0;
    private int displayedFat  = 0;
    private int selectedDayIndex = -1;
    private boolean hasPlayedSheetEntrance = false;

    /** Holds totals and meals list for one calendar day. */
    private static class DaySummary {
        int cal = 0, prot = 0, carb = 0, fat = 0;
        final List<Meal> meals = new ArrayList<>();
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_dashboard, container, false);

        if (savedInstanceState != null) {
            selectedDayIndex = savedInstanceState.getInt("selected_day", -1);
            hasPlayedSheetEntrance = true;
        }

        bindViews(view);
        initFirebase();
        setupCarousel();
        setupWeekSelector();
        setupClicks(view);
        loadUserName(view);

        // Slide-up entrance for the progress sheet (respects system remove-animations)
        if (!hasPlayedSheetEntrance && progressSheet != null
                && AnimHelper.areAnimationsEnabled(getContext())) {
            hasPlayedSheetEntrance = true;
            progressSheet.setAlpha(0f);
            progressSheet.setTranslationY(140f);
            progressSheet.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(420L)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        }

        loadWeekMealsAndTargets();
        return view;
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("selected_day", selectedDayIndex);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (getView() != null) {
            loadWeekMealsAndTargets();
        }
    }

    private void bindViews(View view) {
        TextView tvDate = view.findViewById(R.id.tv_date);
        tvDate.setText("Good day");

        weekSelector      = view.findViewById(R.id.week_selector);
        rvTodayMeals      = view.findViewById(R.id.rv_today_meals);
        tvNoMeals         = view.findViewById(R.id.tv_no_meals);
        progressSheet     = view.findViewById(R.id.progress_sheet);
        tvProgressSection = view.findViewById(R.id.tv_progress_section);
        tvCalHeadline     = view.findViewById(R.id.tv_cal_headline);
        tvCalSubtitle     = view.findViewById(R.id.tv_cal_subtitle);
        tvCalStatus       = view.findViewById(R.id.tv_cal_status);
        progProt          = view.findViewById(R.id.progress_protein);
        progCarb          = view.findViewById(R.id.progress_carbs);
        progFat           = view.findViewById(R.id.progress_fat);
        tvProtVal         = view.findViewById(R.id.tv_protein_val);
        tvCarbVal         = view.findViewById(R.id.tv_carbs_val);
        tvFatVal          = view.findViewById(R.id.tv_fat_val);
        tvProtStatus      = view.findViewById(R.id.tv_protein_status);
        tvCarbStatus      = view.findViewById(R.id.tv_carbs_status);
        tvFatStatus       = view.findViewById(R.id.tv_fat_status);
    }

    private void initFirebase() {
        try {
            firebaseAuth = FirebaseAuth.getInstance();
            firestore    = FirebaseFirestore.getInstance();
        } catch (Exception e) {
            Log.w(TAG, "Firebase not configured: " + e.getMessage());
            firebaseAuth = null;
            firestore    = null;
        }
    }

    private void setupCarousel() {
        homeMealAdapter = new HomeMealAdapter(mealCards,
                new HomeMealAdapter.OnCardClickListener() {
            @Override
            public void onCardClick(HomeMealCard card) {
                if (getActivity() == null) return;
                if (card.latestMeal != null) {
                    startActivity(MealParseHelper.buildDetailIntent(
                            getActivity(), card.latestMeal));
                } else {
                    startActivity(new Intent(getActivity(), CaptureActivity.class));
                }
            }
        });

        rvTodayMeals.setLayoutManager(new LinearLayoutManager(
                getActivity(), LinearLayoutManager.HORIZONTAL, false));
        rvTodayMeals.setAdapter(homeMealAdapter);
    }

    private void setupWeekSelector() {
        if (selectedDayIndex >= 0 && selectedDayIndex < weekSelector.getDayCount()) {
            weekSelector.setSelectedIndex(selectedDayIndex);
        } else {
            selectedDayIndex = weekSelector.selectToday();
        }
        weekSelector.setOnDaySelectedListener(new WeekSelector.OnDaySelectedListener() {
            @Override
            public void onDaySelected(int index, String label, int dayNumber) {
                selectedDayIndex = index;
                displaySelectedDay(true);
            }
        });
    }

    private void setupClicks(View view) {
        // Glass search bar → opens manual food search in ResultActivity
        View searchBar = view.findViewById(R.id.search_bar);
        if (searchBar != null) {
            searchBar.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (getActivity() == null) return;
                    Intent intent = new Intent(getActivity(), ResultActivity.class);
                    intent.putExtra("open_search", true);
                    startActivity(intent);
                }
            });
        }

        // "See all" → History tab
        View tvSeeAll = view.findViewById(R.id.tv_see_all);
        if (tvSeeAll != null) {
            tvSeeAll.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (getActivity() instanceof MainActivity) {
                        ((MainActivity) getActivity()).openTab(1);
                    }
                }
            });
        }

        // Settings button → Profile tab (or SetTargetsActivity fallback)
        View btnSettings = view.findViewById(R.id.btn_settings);
        if (btnSettings != null) {
            btnSettings.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (getActivity() instanceof MainActivity) {
                        ((MainActivity) getActivity()).openTab(3);
                    } else if (getActivity() != null) {
                        startActivity(new Intent(getActivity(), SetTargetsActivity.class));
                    }
                }
            });
        }

        // Empty state card → CaptureActivity
        if (tvNoMeals != null) {
            tvNoMeals.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (getActivity() != null) {
                        startActivity(new Intent(getActivity(), CaptureActivity.class));
                    }
                }
            });
        }
    }

    // ────────────────────────────────────────────────────────────
    //  Firestore data loading (unchanged schema & collections)
    // ────────────────────────────────────────────────────────────

    private void loadUserName(final View view) {
        if (firebaseAuth == null || firestore == null) return;
        FirebaseUser user = firebaseAuth.getCurrentUser();
        if (user == null) return;

        final TextView tvName = view.findViewById(R.id.tv_user_name);

        if (user.getDisplayName() != null && !user.getDisplayName().isEmpty()) {
            tvName.setText(user.getDisplayName());
            return;
        }

        firestore.collection("users").document(user.getUid()).get()
            .addOnSuccessListener(new OnSuccessListener<DocumentSnapshot>() {
                @Override
                public void onSuccess(DocumentSnapshot doc) {
                    if (isAdded() && doc.exists() && doc.getString("name") != null) {
                        tvName.setText(doc.getString("name"));
                    }
                }
            });
    }

    private void loadWeekMealsAndTargets() {
        if (firebaseAuth == null || firestore == null
                || firebaseAuth.getCurrentUser() == null) {
            updateWeekTotals();
            displaySelectedDay(false);
            return;
        }

        String uid = firebaseAuth.getCurrentUser().getUid();

        Calendar startCal = weekSelector.getWeekStartCalendar();
        Date startOfWeek = startCal.getTime();
        startCal.add(Calendar.DAY_OF_MONTH, weekSelector.getDayCount());
        Date endOfWeek = startCal.getTime();

        final SimpleDateFormat keyFmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);

        firestore.collection("users").document(uid).collection("meals")
            .whereGreaterThanOrEqualTo("timestamp", startOfWeek)
            .whereLessThan("timestamp", endOfWeek)
            .get()
            .addOnSuccessListener(new OnSuccessListener<QuerySnapshot>() {
                @Override
                public void onSuccess(QuerySnapshot snapshots) {
                    if (!isAdded()) return;
                    weekMap.clear();
                    itemCountByMeal.clear();

                    for (QueryDocumentSnapshot doc : snapshots) {
                        Double c  = doc.getDouble("totalCalories");
                        Double p  = doc.getDouble("totalProtein");
                        Double cb = doc.getDouble("totalCarbs");
                        Double f  = doc.getDouble("totalFat");

                        com.google.firebase.Timestamp ts = doc.getTimestamp("timestamp");
                        Date date = ts != null ? ts.toDate() : new Date();
                        String dayKey = keyFmt.format(date);

                        DaySummary summary = weekMap.get(dayKey);
                        if (summary == null) {
                            summary = new DaySummary();
                            weekMap.put(dayKey, summary);
                        }

                        if (c  != null) summary.cal  += (int) Math.round(c);
                        if (p  != null) summary.prot += (int) Math.round(p);
                        if (cb != null) summary.carb += (int) Math.round(cb);
                        if (f  != null) summary.fat  += (int) Math.round(f);

                        Meal meal = MealParseHelper.parseMealDocument(doc);
                        itemCountByMeal.put(meal, meal.getItemCount());
                        summary.meals.add(meal);
                    }

                    updateWeekTotals();
                    loadTargetsAndDisplay();
                }
            })
            .addOnFailureListener(new OnFailureListener() {
                @Override
                public void onFailure(@NonNull Exception e) {
                    Log.e(TAG, "Failed to query week meals", e);
                    if (isAdded() && getActivity() != null) {
                        Toast.makeText(getActivity(), "Could not load meals",
                                Toast.LENGTH_SHORT).show();
                    }
                    displaySelectedDay(false);
                }
            });
    }

    private Meal parseMealDocument(QueryDocumentSnapshot doc, Date date,
                                   Double c, Double p, Double cb, Double f) {
        Meal meal = new Meal();
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items =
                (List<Map<String, Object>>) doc.get("items");

        int count = 1;
        if (items != null && !items.isEmpty()) {
            count = items.size();
            String firstName = (String) items.get(0).get("name");
            firstName = firstName != null ? firstName.replace("_", " ") : "Unknown";
            if (items.size() > 1) {
                meal.setFoodName(firstName + " + " + (items.size() - 1) + " more");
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
        meal.setTimestamp(date);

        itemCountByMeal.put(meal, count);
        return meal;
    }

    private void loadTargetsAndDisplay() {
        FirebaseUser user = firebaseAuth != null ? firebaseAuth.getCurrentUser() : null;
        if (user == null) {
            displaySelectedDay(true);
            return;
        }

        firestore.collection("users").document(user.getUid()).get()
            .addOnSuccessListener(new OnSuccessListener<DocumentSnapshot>() {
                @Override
                public void onSuccess(DocumentSnapshot doc) {
                    if (!isAdded()) return;
                    targetCal  = 2000;
                    targetProt = 60;
                    targetCarb = 250;
                    targetFat  = 65;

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

                    displaySelectedDay(true);

                    // Fire limit alerts strictly for today's totals
                    int todayIdx = weekSelector.getTodayIndex();
                    if (getActivity() != null && todayIdx >= 0) {
                        DaySummary today = weekMap.get(weekSelector.getDateKey(todayIdx));
                        if (today != null) {
                            String todayStr = weekSelector.getDateKey(todayIdx);
                            NotificationHelper.checkAndNotify(
                                    getActivity(),
                                    today.cal, today.prot, today.carb, today.fat,
                                    targetCal, targetProt, targetCarb, targetFat,
                                    todayStr);
                        }
                    }
                }
            })
            .addOnFailureListener(new OnFailureListener() {
                @Override
                public void onFailure(@NonNull Exception e) {
                    if (isAdded()) {
                        displaySelectedDay(true);
                    }
                }
            });
    }

    // ────────────────────────────────────────────────────────────
    //  UI Updates & Animations
    // ────────────────────────────────────────────────────────────

    private void updateWeekTotals() {
        for (int i = 0; i < weekSelector.getDayCount(); i++) {
            DaySummary s = weekMap.get(weekSelector.getDateKey(i));
            weekSelector.setDailyTotal(i, s != null ? s.cal : 0);
        }
    }

    private void displaySelectedDay(boolean animate) {
        if (!isAdded() || getContext() == null) return;

        String dayKey = weekSelector.getDateKey(selectedDayIndex);
        DaySummary summary = weekMap.get(dayKey);
        if (summary == null) summary = new DaySummary();

        boolean isToday = (selectedDayIndex == weekSelector.getTodayIndex());
        tvProgressSection.setText(isToday
                ? "TODAY'S PROGRESS"
                : weekSelector.getReadableDate(selectedDayIndex).toUpperCase(Locale.US));

        updateMealCarousel(summary);
        animateProgressValues(summary, animate);
    }

    private void updateMealCarousel(DaySummary summary) {
        if (summary.meals.isEmpty()) {
            rvTodayMeals.setVisibility(View.GONE);
            tvNoMeals.setVisibility(View.VISIBLE);
            if (AnimHelper.areAnimationsEnabled(getContext())) {
                tvNoMeals.setAlpha(0f);
                tvNoMeals.setTranslationY(24f);
                tvNoMeals.animate().alpha(1f).translationY(0f).setDuration(300L).start();
            } else {
                tvNoMeals.setAlpha(1f);
                tvNoMeals.setTranslationY(0f);
            }
            return;
        }

        tvNoMeals.setVisibility(View.GONE);
        rvTodayMeals.setVisibility(View.VISIBLE);

        // Group day's meals into Breakfast, Lunch, Dinner, Snacks
        String[] titles = { "Breakfast", "Lunch", "Dinner", "Snacks" };
        int[] colors = {
                ContextCompat.getColor(requireContext(), R.color.ds_accent_start),
                ContextCompat.getColor(requireContext(), R.color.ds_success),
                ContextCompat.getColor(requireContext(), R.color.ds_warning),
                0xFF9B59FF
        };

        int[] calSum      = new int[4];
        int[] countSum    = new int[4];
        Meal[] latestMeal = new Meal[4];

        Calendar cal = Calendar.getInstance();
        SimpleDateFormat timeFmt = new SimpleDateFormat("h:mm a", Locale.getDefault());

        for (Meal meal : summary.meals) {
            cal.setTime(meal.getTimestamp() != null ? meal.getTimestamp() : new Date());
            int hour = cal.get(Calendar.HOUR_OF_DAY);
            int slot;
            if (hour >= 5 && hour < 11)       slot = 0; // Breakfast
            else if (hour >= 11 && hour < 16) slot = 1; // Lunch
            else if (hour >= 16 && hour < 19) slot = 3; // Snacks
            else                              slot = 2; // Dinner

            calSum[slot] += (int) Math.round(meal.getCalories());
            Integer itemsInMeal = itemCountByMeal.get(meal);
            countSum[slot] += itemsInMeal != null ? itemsInMeal : 1;

            if (latestMeal[slot] == null || (meal.getTimestamp() != null
                    && latestMeal[slot].getTimestamp() != null
                    && meal.getTimestamp().after(latestMeal[slot].getTimestamp()))) {
                latestMeal[slot] = meal;
            }
        }

        mealCards.clear();
        for (int i = 0; i < 4; i++) {
            String timeLabel = latestMeal[i] != null && latestMeal[i].getTimestamp() != null
                    ? timeFmt.format(latestMeal[i].getTimestamp())
                    : "Not logged";
            mealCards.add(new HomeMealCard(
                    titles[i], colors[i], calSum[i], countSum[i], timeLabel, latestMeal[i]));
        }

        homeMealAdapter.triggerEntranceAnimation();
        homeMealAdapter.notifyDataSetChanged();
    }

    private void animateProgressValues(final DaySummary target, boolean animate) {
        final int fromCal  = displayedCal;
        final int fromProt = displayedProt;
        final int fromCarb = displayedCarb;
        final int fromFat  = displayedFat;

        displayedCal  = target.cal;
        displayedProt = target.prot;
        displayedCarb = target.carb;
        displayedFat  = target.fat;

        // Apply near-limit / exceeded threshold tinting right away
        applyStatusAndTint(null, tvCalStatus, target.cal, targetCal,
                ContextCompat.getColor(requireContext(), R.color.ds_accent_start));
        applyStatusAndTint(progProt, tvProtStatus, target.prot, targetProt,
                ContextCompat.getColor(requireContext(), R.color.progress_protein));
        applyStatusAndTint(progCarb, tvCarbStatus, target.carb, targetCarb,
                ContextCompat.getColor(requireContext(), R.color.progress_carbs));
        applyStatusAndTint(progFat, tvFatStatus, target.fat, targetFat,
                ContextCompat.getColor(requireContext(), R.color.progress_fat));

        if (!animate || !AnimHelper.areAnimationsEnabled(getContext())) {
            renderNumbers(target.cal, target.prot, target.carb, target.fat);
            return;
        }

        ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(450L);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator anim) {
                if (!isAdded()) return;
                float t = (float) anim.getAnimatedValue();
                int curCal  = Math.round(fromCal  + (target.cal  - fromCal)  * t);
                int curProt = Math.round(fromProt + (target.prot - fromProt) * t);
                int curCarb = Math.round(fromCarb + (target.carb - fromCarb) * t);
                int curFat  = Math.round(fromFat  + (target.fat  - fromFat)  * t);
                renderNumbers(curCal, curProt, curCarb, curFat);
            }
        });
        animator.start();
    }

    private void renderNumbers(int cal, int prot, int carb, int fat) {
        tvCalHeadline.setText(String.format(Locale.getDefault(),
                "%,d of %,d kcal", cal, targetCal));

        int diff = targetCal - cal;
        if (diff >= 0) {
            tvCalSubtitle.setText(String.format(Locale.getDefault(),
                    "%,d kcal remaining", diff));
        } else {
            tvCalSubtitle.setText(String.format(Locale.getDefault(),
                    "%,d kcal over daily target", Math.abs(diff)));
        }

        progProt.setProgress(percent(prot, targetProt));
        tvProtVal.setText(String.format(Locale.getDefault(), "%d / %d g", prot, targetProt));

        progCarb.setProgress(percent(carb, targetCarb));
        tvCarbVal.setText(String.format(Locale.getDefault(), "%d / %d g", carb, targetCarb));

        progFat.setProgress(percent(fat, targetFat));
        tvFatVal.setText(String.format(Locale.getDefault(), "%d / %d g", fat, targetFat));
    }

    /**
     * Tints bar warning orange at NotificationHelper.WARNING_THRESHOLD_PERCENT,
     * and danger red with label when >= 100%.
     */
    private void applyStatusAndTint(@Nullable ProgressBar bar, TextView statusLabel,
                                    int eaten, int target, int normalColor) {
        if (getContext() == null) return;

        double pct = target > 0 ? (eaten * 100.0) / target : 0;
        int color = normalColor;

        if (pct >= 100.0) {
            color = ContextCompat.getColor(requireContext(), R.color.ds_danger);
            statusLabel.setText("Exceeded");
            statusLabel.setTextColor(color);
            statusLabel.setVisibility(View.VISIBLE);
        } else if (pct >= NotificationHelper.WARNING_THRESHOLD_PERCENT) {
            color = ContextCompat.getColor(requireContext(), R.color.ds_warning);
            statusLabel.setText("Near limit");
            statusLabel.setTextColor(color);
            statusLabel.setVisibility(View.VISIBLE);
        } else {
            statusLabel.setVisibility(View.GONE);
        }

        if (bar != null) {
            bar.setProgressTintList(ColorStateList.valueOf(color));
        }
    }

    private int percent(int eaten, int target) {
        if (target <= 0) return 0;
        return Math.min((int) ((eaten / (float) target) * 100f), 100);
    }
}
