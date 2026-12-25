package com.example.foodvison.fragments;

import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.foodvison.R;
import com.example.foodvison.designsystem.WeeklyBarChartView;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.QuerySnapshot;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * StatsFragment — Weekly bar chart on a GlassPanel + calorie & macro averages.
 */
public class StatsFragment extends Fragment {

    private static final String TAG = "StatsFragment";

    private WeeklyBarChartView barChart;
    private TextView tvTargetLegend;
    private TextView tvAvgCal, tvAvgProt, tvAvgCarb, tvAvgFat;

    private FirebaseAuth      auth;
    private FirebaseFirestore db;

    private int targetCal = 2000;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_stats, container, false);

        barChart       = view.findViewById(R.id.weekly_bar_chart);
        tvTargetLegend = view.findViewById(R.id.tv_target_legend);
        tvAvgCal       = view.findViewById(R.id.tv_avg_calories);
        tvAvgProt      = view.findViewById(R.id.tv_avg_protein);
        tvAvgCarb      = view.findViewById(R.id.tv_avg_carbs);
        tvAvgFat       = view.findViewById(R.id.tv_avg_fat);

        try {
            auth = FirebaseAuth.getInstance();
            db   = FirebaseFirestore.getInstance();
        } catch (Exception e) {
            Log.w(TAG, "Firebase not configured: " + e.getMessage());
            auth = null;
            db   = null;
        }

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        loadWeeklyStats();
    }

    private void loadWeeklyStats() {
        if (auth == null || db == null || auth.getCurrentUser() == null) {
            barChart.setData(new int[7], targetCal, 0);
            return;
        }

        final String uid = auth.getCurrentUser().getUid();
        db.collection("users").document(uid).get()
            .addOnSuccessListener(new OnSuccessListener<DocumentSnapshot>() {
                @Override
                public void onSuccess(DocumentSnapshot doc) {
                    if (!isAdded()) return;
                    if (doc.exists() && doc.getLong("calorieTarget") != null) {
                        targetCal = doc.getLong("calorieTarget").intValue();
                    }
                    tvTargetLegend.setText(String.format(Locale.getDefault(),
                            "Goal: %,d kcal", targetCal));
                    queryWeekMeals(uid);
                }
            });
    }

    private void queryWeekMeals(String uid) {
        Calendar cal = Calendar.getInstance();
        int todayIdx = cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY; // 0..6
        cal.add(Calendar.DAY_OF_MONTH, -todayIdx);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        Date weekStart = cal.getTime();

        cal.add(Calendar.DAY_OF_MONTH, 7);
        Date weekEnd = cal.getTime();

        final int todayIndex = todayIdx;
        final SimpleDateFormat keyFmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);

        db.collection("users").document(uid).collection("meals")
            .whereGreaterThanOrEqualTo("timestamp", weekStart)
            .whereLessThan("timestamp", weekEnd)
            .get()
            .addOnSuccessListener(new OnSuccessListener<QuerySnapshot>() {
                @Override
                public void onSuccess(QuerySnapshot snapshots) {
                    if (!isAdded()) return;
                    int[] dayCals = new int[7];
                    double sumCal = 0, sumProt = 0, sumCarb = 0, sumFat = 0;
                    Set<String> activeDays = new HashSet<>();

                    Calendar itemCal = Calendar.getInstance();
                    for (QueryDocumentSnapshot doc : snapshots) {
                        Double c  = doc.getDouble("totalCalories");
                        Double p  = doc.getDouble("totalProtein");
                        Double cb = doc.getDouble("totalCarbs");
                        Double f  = doc.getDouble("totalFat");

                        com.google.firebase.Timestamp ts = doc.getTimestamp("timestamp");
                        Date d = ts != null ? ts.toDate() : new Date();
                        itemCal.setTime(d);
                        int idx = itemCal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY;

                        if (idx >= 0 && idx < 7 && c != null) {
                            dayCals[idx] += (int) Math.round(c);
                        }
                        if (c  != null) sumCal  += c;
                        if (p  != null) sumProt += p;
                        if (cb != null) sumCarb += cb;
                        if (f  != null) sumFat  += f;
                        activeDays.add(keyFmt.format(d));
                    }

                    int divisor = Math.max(1, activeDays.size());
                    barChart.setData(dayCals, targetCal, todayIndex);

                    tvAvgCal.setText(String.format(Locale.getDefault(),
                            "%,d kcal", Math.round(sumCal / divisor)));
                    tvAvgProt.setText(String.format(Locale.getDefault(),
                            "%.0f g", sumProt / divisor));
                    tvAvgCarb.setText(String.format(Locale.getDefault(),
                            "%.0f g", sumCarb / divisor));
                    tvAvgFat.setText(String.format(Locale.getDefault(),
                            "%.0f g", sumFat / divisor));
                }
            });
    }
}
