package com.example.foodvison.fragments;

import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.foodvison.R;
import com.example.foodvison.activities.MainActivity;
import com.example.foodvison.adapters.TimelineAdapter;
import com.example.foodvison.adapters.TimelineAdapter.TimelineEntry;
import com.example.foodvison.designsystem.WeekSelector;
import com.example.foodvison.models.Meal;
import com.example.foodvison.utils.MealParseHelper;
import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.QuerySnapshot;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * HistoryFragment — Day View vertical timeline screen.
 *
 * Shows a glass header (back, settings, full date, WeekSelector with totals),
 * chronological meal SoftCards on a vertical time rail, a blue "current time"
 * pill line for today, tap-to-open details, and swipe-to-delete with Undo.
 */
public class HistoryFragment extends Fragment {

    private static final String TAG = "HistoryFragment";

    private RecyclerView    recyclerView;
    private View            tvEmpty;
    private TextView        tvFullDate;
    private WeekSelector    weekSelector;
    private TimelineAdapter adapter;

    private final List<TimelineEntry> entries = new ArrayList<>();
    private final Map<String, List<Meal>> weekMeals = new HashMap<>();
    private int selectedDayIndex = -1;

    private FirebaseAuth      auth;
    private FirebaseFirestore db;

    private final SimpleDateFormat keyFmt =
            new SimpleDateFormat("yyyy-MM-dd", Locale.US);
    private final SimpleDateFormat fullDateFmt =
            new SimpleDateFormat("EEEE, MMM d", Locale.getDefault());
    private final SimpleDateFormat nowFmt =
            new SimpleDateFormat("h:mm a", Locale.getDefault());

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_history, container, false);

        try {
            auth = FirebaseAuth.getInstance();
            db   = FirebaseFirestore.getInstance();
        } catch (Exception e) {
            Log.w(TAG, "Firebase not configured: " + e.getMessage());
            auth = null;
            db   = null;
        }

        recyclerView = view.findViewById(R.id.rv_meals);
        tvEmpty      = view.findViewById(R.id.tv_empty);
        tvFullDate   = view.findViewById(R.id.tv_full_date);
        weekSelector = view.findViewById(R.id.week_selector);

        // Header buttons
        view.findViewById(R.id.btn_back).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (getActivity() instanceof MainActivity) {
                    ((MainActivity) getActivity()).openTab(0);
                }
            }
        });

        view.findViewById(R.id.btn_settings).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (getActivity() instanceof MainActivity) {
                    ((MainActivity) getActivity()).openTab(3);
                }
            }
        });

        if (savedInstanceState != null) {
            selectedDayIndex = savedInstanceState.getInt("selected_day", -1);
        }

        // WeekSelector
        if (selectedDayIndex >= 0 && selectedDayIndex < weekSelector.getDayCount()) {
            weekSelector.setSelectedIndex(selectedDayIndex);
        } else {
            selectedDayIndex = weekSelector.selectToday();
        }
        updateFullDateHeader();
        weekSelector.setOnDaySelectedListener(new WeekSelector.OnDaySelectedListener() {
            @Override
            public void onDaySelected(int index, String label, int dayNumber) {
                selectedDayIndex = index;
                updateFullDateHeader();
                renderSelectedDayTimeline();
            }
        });

        // Timeline RecyclerView
        adapter = new TimelineAdapter(entries, new TimelineAdapter.OnMealClickListener() {
            @Override
            public void onMealClick(Meal meal) {
                if (getActivity() != null) {
                    startActivity(MealParseHelper.buildDetailIntent(getActivity(), meal));
                }
            }
        });
        recyclerView.setLayoutManager(new LinearLayoutManager(getActivity()));
        recyclerView.setAdapter(adapter);

        attachSwipeToDelete();
        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        loadWeekMeals();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("selected_day", selectedDayIndex);
    }

    private void updateFullDateHeader() {
        Calendar cal = weekSelector.getWeekStartCalendar();
        cal.add(Calendar.DAY_OF_MONTH, Math.max(0, selectedDayIndex));
        tvFullDate.setText(fullDateFmt.format(cal.getTime()));
    }

    // ────────────────────────────────────────────────────────────
    //  Firestore Week Query (existing schema & collections)
    // ────────────────────────────────────────────────────────────

    private void loadWeekMeals() {
        if (auth == null || db == null || auth.getCurrentUser() == null) {
            renderSelectedDayTimeline();
            return;
        }

        String uid = auth.getCurrentUser().getUid();

        Calendar startCal = weekSelector.getWeekStartCalendar();
        Date startOfWeek = startCal.getTime();
        startCal.add(Calendar.DAY_OF_MONTH, weekSelector.getDayCount());
        Date endOfWeek = startCal.getTime();

        db.collection("users").document(uid).collection("meals")
            .whereGreaterThanOrEqualTo("timestamp", startOfWeek)
            .whereLessThan("timestamp", endOfWeek)
            .orderBy("timestamp", Query.Direction.ASCENDING)
            .get()
            .addOnSuccessListener(new OnSuccessListener<QuerySnapshot>() {
                @Override
                public void onSuccess(QuerySnapshot snapshots) {
                    if (!isAdded()) return;
                    weekMeals.clear();

                    for (QueryDocumentSnapshot doc : snapshots) {
                        Meal meal = MealParseHelper.parseMealDocument(doc);
                        Date ts = meal.getTimestamp() != null ? meal.getTimestamp() : new Date();
                        String dayKey = keyFmt.format(ts);

                        List<Meal> dayList = weekMeals.get(dayKey);
                        if (dayList == null) {
                            dayList = new ArrayList<>();
                            weekMeals.put(dayKey, dayList);
                        }
                        dayList.add(meal);
                    }

                    refreshWeekPillTotals();
                    renderSelectedDayTimeline();
                }
            })
            .addOnFailureListener(new OnFailureListener() {
                @Override
                public void onFailure(@NonNull Exception e) {
                    Log.e(TAG, "Failed to load timeline", e);
                    if (isAdded() && getActivity() != null) {
                        Toast.makeText(getActivity(),
                                "Failed to load timeline", Toast.LENGTH_SHORT).show();
                    }
                    renderSelectedDayTimeline();
                }
            });
    }

    private void refreshWeekPillTotals() {
        for (int i = 0; i < weekSelector.getDayCount(); i++) {
            List<Meal> list = weekMeals.get(weekSelector.getDateKey(i));
            int total = 0;
            if (list != null) {
                for (Meal m : list) {
                    total += (int) Math.round(m.getCalories());
                }
            }
            weekSelector.setDailyTotal(i, total);
        }
    }

    private void renderSelectedDayTimeline() {
        if (!isAdded() || getContext() == null) return;

        entries.clear();
        String dayKey = weekSelector.getDateKey(selectedDayIndex);
        List<Meal> dayList = weekMeals.get(dayKey);
        if (dayList == null) dayList = new ArrayList<>();

        Collections.sort(dayList, new Comparator<Meal>() {
            @Override
            public int compare(Meal a, Meal b) {
                long ta = a.getTimestamp() != null ? a.getTimestamp().getTime() : 0L;
                long tb = b.getTimestamp() != null ? b.getTimestamp().getTime() : 0L;
                return Long.compare(ta, tb);
            }
        });

        boolean isToday = (selectedDayIndex == weekSelector.getTodayIndex());
        long nowMillis = System.currentTimeMillis();
        boolean insertedNow = false;
        String nowLabel = nowFmt.format(new Date()).toLowerCase(Locale.getDefault());

        for (Meal meal : dayList) {
            long mealMillis = meal.getTimestamp() != null ? meal.getTimestamp().getTime() : 0L;
            if (isToday && !insertedNow && mealMillis > nowMillis) {
                entries.add(TimelineEntry.nowMarker(nowLabel));
                insertedNow = true;
            }
            entries.add(TimelineEntry.meal(meal, accentColorForMeal(meal.getTimestamp())));
        }

        if (isToday && !insertedNow && !dayList.isEmpty()) {
            entries.add(TimelineEntry.nowMarker(nowLabel));
        }

        if (dayList.isEmpty()) {
            tvEmpty.setVisibility(View.VISIBLE);
            recyclerView.setVisibility(View.GONE);
        } else {
            tvEmpty.setVisibility(View.GONE);
            recyclerView.setVisibility(View.VISIBLE);
        }
        adapter.notifyDataSetChanged();
    }

    private int accentColorForMeal(Date ts) {
        Calendar cal = Calendar.getInstance();
        cal.setTime(ts != null ? ts : new Date());
        int hour = cal.get(Calendar.HOUR_OF_DAY);
        if (hour >= 5 && hour < 11)       return ContextCompat.getColor(requireContext(), R.color.ds_accent_start);
        else if (hour >= 11 && hour < 16) return ContextCompat.getColor(requireContext(), R.color.ds_success);
        else if (hour >= 16 && hour < 19) return 0xFF9B59FF;
        else                              return ContextCompat.getColor(requireContext(), R.color.ds_warning);
    }

    // ────────────────────────────────────────────────────────────
    //  Swipe to delete with Undo
    // ────────────────────────────────────────────────────────────

    private void attachSwipeToDelete() {
        ItemTouchHelper.SimpleCallback callback = new ItemTouchHelper.SimpleCallback(
                0, ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT) {
            @Override
            public int getSwipeDirs(@NonNull RecyclerView rv,
                                    @NonNull RecyclerView.ViewHolder vh) {
                int pos = vh.getAdapterPosition();
                if (pos == RecyclerView.NO_POSITION || pos >= entries.size()) return 0;
                if (adapter.getEntry(pos).type == TimelineAdapter.TYPE_NOW) return 0;
                return super.getSwipeDirs(rv, vh);
            }

            @Override
            public boolean onMove(@NonNull RecyclerView rv,
                                  @NonNull RecyclerView.ViewHolder vh,
                                  @NonNull RecyclerView.ViewHolder target) {
                return false;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder vh, int direction) {
                int pos = vh.getAdapterPosition();
                if (pos == RecyclerView.NO_POSITION || pos >= entries.size()) return;
                TimelineEntry entry = adapter.getEntry(pos);
                if (entry.meal != null) {
                    deleteMealWithUndo(entry.meal);
                }
            }
        };
        new ItemTouchHelper(callback).attachToRecyclerView(recyclerView);
    }

    private void deleteMealWithUndo(final Meal meal) {
        final String dayKey = weekSelector.getDateKey(selectedDayIndex);
        List<Meal> dayList = weekMeals.get(dayKey);
        if (dayList != null) {
            dayList.remove(meal);
        }
        refreshWeekPillTotals();
        renderSelectedDayTimeline();

        if (auth == null || db == null || auth.getCurrentUser() == null || meal.getId() == null) {
            return;
        }
        final String uid = auth.getCurrentUser().getUid();

        db.collection("users").document(uid).collection("meals")
            .document(meal.getId())
            .delete()
            .addOnSuccessListener(new OnSuccessListener<Void>() {
                @Override
                public void onSuccess(Void unused) {
                    if (!isAdded() || getView() == null) return;
                    Snackbar sb = Snackbar.make(getView(),
                            "Meal deleted", Snackbar.LENGTH_LONG);
                    sb.setActionTextColor(
                            ContextCompat.getColor(requireContext(), R.color.ds_accent_start));
                    sb.setAction("UNDO", new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            restoreMeal(uid, dayKey, meal);
                        }
                    });
                    sb.show();
                }
            });
    }

    private void restoreMeal(String uid, final String dayKey, final Meal meal) {
        List<Map<String, Object>> items = new ArrayList<>();
        try {
            if (meal.getItemsJson() != null) {
                JSONArray arr = new JSONArray(meal.getItemsJson());
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject obj = arr.getJSONObject(i);
                    Map<String, Object> m = new HashMap<>();
                    m.put("name", obj.optString("name", meal.getFoodName()));
                    m.put("grams", obj.optDouble("grams", meal.getGrams()));
                    m.put("calories", obj.optDouble("calories", meal.getCalories()));
                    m.put("protein", obj.optDouble("protein", meal.getProtein()));
                    m.put("carbs", obj.optDouble("carbs", meal.getCarbs()));
                    m.put("fat", obj.optDouble("fat", meal.getFat()));
                    items.add(m);
                }
            }
        } catch (Exception ignored) { }

        Map<String, Object> doc = new HashMap<>();
        doc.put("items", items);
        doc.put("totalCalories", meal.getCalories());
        doc.put("totalProtein", meal.getProtein());
        doc.put("totalCarbs", meal.getCarbs());
        doc.put("totalFat", meal.getFat());
        doc.put("timestamp", meal.getTimestamp() != null
                ? new Timestamp(meal.getTimestamp())
                : Timestamp.now());

        db.collection("users").document(uid).collection("meals")
            .document(meal.getId())
            .set(doc)
            .addOnSuccessListener(new OnSuccessListener<Void>() {
                @Override
                public void onSuccess(Void unused) {
                    if (!isAdded()) return;
                    List<Meal> dayList = weekMeals.get(dayKey);
                    if (dayList == null) {
                        dayList = new ArrayList<>();
                        weekMeals.put(dayKey, dayList);
                    }
                    dayList.add(meal);
                    refreshWeekPillTotals();
                    renderSelectedDayTimeline();
                }
            });
    }
}
