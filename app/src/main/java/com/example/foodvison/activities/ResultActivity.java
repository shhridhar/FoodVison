package com.example.foodvison.activities;

import android.animation.ValueAnimator;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.foodvison.R;
import com.example.foodvison.models.FoodResultItem;
import com.example.foodvison.models.FoodsResponse;
import com.example.foodvison.models.PredictionResponse;
import com.example.foodvison.network.ApiClient;
import com.example.foodvison.network.ApiService;
import com.example.foodvison.utils.AnimHelper;
import com.example.foodvison.utils.EdgeToEdge;
import com.example.foodvison.utils.NotificationHelper;
import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.slider.Slider;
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

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * ResultActivity — redesigned result screen.
 *
 * Top: scanned food photo + back button.
 * Bottom: rising GlassBottomSheet with detected food name, confidence pill,
 * alternative guess chips, gram stepper + slider with animated nutrient counts,
 * 3 SoftCard macro tiles showing % of today's remaining targets, limit warning
 * banner, "Wrong food? Search manually" glass bottom sheet, and glowing
 * "Add to today" button.
 *
 * Preserves all existing Firestore meal-saving & notification alert logic.
 */
public class ResultActivity extends AppCompatActivity {

    private static final String TAG = "ResultActivity";
    private static final double STEP_GRAMS = 15.0;
    private static final double MIN_GRAMS  = 10.0;
    private static final double MAX_GRAMS  = 800.0;

    // Active meal item(s) (item 0 is edited via stepper/slider/chips)
    private ArrayList<FoodResultItem> itemList;
    private ArrayList<FoodResultItem> candidateList;
    private FoodResultItem activeItem;

    // UI views
    private View           resultSheet, bannerWarning, saveGlowPulse;
    private ImageView      ivFoodPhoto, ivPhotoFallback;
    private TextView       tvFoodName, tvConfidence, tvTotalCalories;
    private TextView       tvGramsValue, tvWarningText;
    private TextView       tvTileProtein, tvTileCarbs, tvTileFat;
    private TextView       tvTileProtPct, tvTileCarbsPct, tvTileFatPct;
    private ProgressBar    progTileProt, progTileCarb, progTileFat;
    private ChipGroup      chipGroupCandidates;
    private Slider         sliderGrams;
    private MaterialButton btnSave;

    // Today's intake & targets from Firestore (for remaining % + warning banner)
    private double eatenTodayCal  = 0;
    private double eatenTodayProt = 0;
    private double eatenTodayCarb = 0;
    private double eatenTodayFat  = 0;
    private int    targetCal      = 2000;
    private int    targetProt     = 60;
    private int    targetCarb     = 250;
    private int    targetFat      = 65;

    // Animation state
    private double shownCal  = 0;
    private double shownProt = 0;
    private double shownCarb = 0;
    private double shownFat  = 0;
    private ValueAnimator countAnimator;
    private boolean isSyncingSlider = false;
    private boolean isSaving        = false;

    // Firebase
    private FirebaseFirestore db;
    private FirebaseAuth      auth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.configureSystemBars(this);
        setContentView(R.layout.activity_result);

        initFirebase();
        bindViews();
        applyInsets();
        loadPhotoHeader();
        loadIntentItems(savedInstanceState);
        setupCandidateChips();
        setupStepperAndSlider();
        setupListeners();

        // Rise GlassBottomSheet smoothly from the bottom (respects remove-animations)
        if (savedInstanceState == null && AnimHelper.areAnimationsEnabled(this)) {
            resultSheet.setAlpha(0f);
            resultSheet.setTranslationY(180f);
            resultSheet.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(420L)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        }

        // Populate initial counts & query today's targets/totals from Firestore
        bindActiveItemToHeader(savedInstanceState == null);
        loadTodayProgressAndTargets();

        // If opened from Home "Search food...", open manual search sheet right away
        if (savedInstanceState == null && getIntent().getBooleanExtra("open_search", false)) {
            openSearchBottomSheet();
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putSerializable("saved_items", itemList);
        outState.putSerializable("saved_candidates", candidateList);
    }

    private void applyInsets() {
        final View btnBack = findViewById(R.id.btn_back);
        final float dp = getResources().getDisplayMetrics().density;
        ViewCompat.setOnApplyWindowInsetsListener(resultSheet,
                new androidx.core.view.OnApplyWindowInsetsListener() {
            @NonNull
            @Override
            public WindowInsetsCompat onApplyWindowInsets(@NonNull View v,
                                                          @NonNull WindowInsetsCompat insets) {
                Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                if (btnBack != null) {
                    android.view.ViewGroup.MarginLayoutParams lp =
                            (android.view.ViewGroup.MarginLayoutParams) btnBack.getLayoutParams();
                    lp.topMargin = bars.top + (int) (12 * dp);
                    btnBack.setLayoutParams(lp);
                }
                v.setPadding(v.getPaddingLeft(), v.getPaddingTop(),
                        v.getPaddingRight(), bars.bottom + (int) (24 * dp));
                return insets;
            }
        });
    }

    private void initFirebase() {
        try {
            db   = FirebaseFirestore.getInstance();
            auth = FirebaseAuth.getInstance();
        } catch (Exception e) {
            Log.w(TAG, "Firebase not configured: " + e.getMessage());
            db   = null;
            auth = null;
        }
    }

    private void bindViews() {
        resultSheet     = findViewById(R.id.result_sheet);
        ivFoodPhoto     = findViewById(R.id.iv_food_photo);
        ivPhotoFallback = findViewById(R.id.iv_photo_fallback);
        tvFoodName      = findViewById(R.id.tv_food_name);
        tvConfidence    = findViewById(R.id.tv_confidence);
        tvTotalCalories = findViewById(R.id.tv_total_calories);
        tvGramsValue    = findViewById(R.id.tv_grams_value);
        chipGroupCandidates = findViewById(R.id.chip_group_candidates);
        sliderGrams     = findViewById(R.id.slider_grams);

        tvTileProtein   = findViewById(R.id.tv_tile_protein);
        tvTileCarbs     = findViewById(R.id.tv_tile_carbs);
        tvTileFat       = findViewById(R.id.tv_tile_fat);
        tvTileProtPct   = findViewById(R.id.tv_tile_protein_pct);
        tvTileCarbsPct  = findViewById(R.id.tv_tile_carbs_pct);
        tvTileFatPct    = findViewById(R.id.tv_tile_fat_pct);
        progTileProt    = findViewById(R.id.progress_tile_protein);
        progTileCarb    = findViewById(R.id.progress_tile_carbs);
        progTileFat     = findViewById(R.id.progress_tile_fat);

        bannerWarning   = findViewById(R.id.banner_warning);
        tvWarningText   = findViewById(R.id.tv_warning_text);
        saveGlowPulse   = findViewById(R.id.save_glow_pulse);
        btnSave         = findViewById(R.id.btn_save_meal);
    }

    private void loadPhotoHeader() {
        String photoPath = getIntent().getStringExtra("photo_path");
        if (photoPath != null) {
            Bitmap bmp = BitmapFactory.decodeFile(photoPath);
            if (bmp != null) {
                ivFoodPhoto.setImageBitmap(bmp);
                ivPhotoFallback.setVisibility(View.GONE);
                return;
            }
        }
        ivPhotoFallback.setVisibility(View.VISIBLE);
    }

    @SuppressWarnings("unchecked")
    private void loadIntentItems(Bundle savedInstanceState) {
        if (savedInstanceState != null) {
            itemList = (ArrayList<FoodResultItem>) savedInstanceState
                    .getSerializable("saved_items");
            candidateList = (ArrayList<FoodResultItem>) savedInstanceState
                    .getSerializable("saved_candidates");
        }
        if (itemList == null) {
            itemList = (ArrayList<FoodResultItem>) getIntent()
                    .getSerializableExtra("food_items");
        }
        if (itemList == null) {
            itemList = new ArrayList<>();
        }

        if (candidateList == null) {
            candidateList = (ArrayList<FoodResultItem>) getIntent()
                    .getSerializableExtra("candidate_items");
        }
        if (candidateList == null) {
            candidateList = new ArrayList<>(itemList);
        }

        if (!itemList.isEmpty()) {
            activeItem = itemList.get(0);
        } else {
            activeItem = new FoodResultItem("Select a dish", 1.0, 150, 0, 0, 0, 0);
            itemList.add(activeItem);
        }
    }

    // ════════════════════════════════════════════════════════════
    //  CANDIDATE CHIPS & MANUAL SEARCH BOTTOM SHEET
    // ════════════════════════════════════════════════════════════

    private void setupCandidateChips() {
        chipGroupCandidates.removeAllViews();
        if (candidateList == null || candidateList.isEmpty()) {
            chipGroupCandidates.setVisibility(View.GONE);
            return;
        }
        chipGroupCandidates.setVisibility(View.VISIBLE);

        for (final FoodResultItem cand : candidateList) {
            Chip chip = buildStyledChip(
                    String.format(Locale.getDefault(), "%s (%.0f%%)",
                            toTitleCase(cand.getDisplayName()), cand.confidence * 100));

            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    switchActiveDish(cand);
                }
            });
            chipGroupCandidates.addView(chip);
        }
    }

    private Chip buildStyledChip(String text) {
        Chip chip = new Chip(this);
        chip.setText(text);
        chip.setChipBackgroundColor(ColorStateList.valueOf(
                ContextCompat.getColor(this, R.color.ds_surface_raised)));
        chip.setChipStrokeColor(ColorStateList.valueOf(
                ContextCompat.getColor(this, R.color.ds_accent_start)));
        chip.setChipStrokeWidth(2f);
        chip.setTextColor(ContextCompat.getColor(this, R.color.ds_text_primary));
        return chip;
    }

    private void switchActiveDish(FoodResultItem chosen) {
        activeItem = new FoodResultItem(
                chosen.name,
                chosen.confidence,
                chosen.grams > 0 ? chosen.grams : 150,
                chosen.getCalories(),
                chosen.getProtein(),
                chosen.getCarbs(),
                chosen.getFat()
        );
        if (itemList.isEmpty()) {
            itemList.add(activeItem);
        } else {
            itemList.set(0, activeItem);
        }
        bindActiveItemToHeader(true);
    }

    private void openSearchBottomSheet() {
        final BottomSheetDialog dialog = new BottomSheetDialog(this);
        View sheetView = getLayoutInflater().inflate(R.layout.dialog_search_food, null);
        dialog.setContentView(sheetView);

        // Make BottomSheet container transparent so bg_glass_sheet shows rounded top
        View parent = (View) sheetView.getParent();
        if (parent != null) {
            parent.setBackground(new ColorDrawable(Color.TRANSPARENT));
        }

        final EditText etSearch = sheetView.findViewById(R.id.et_sheet_search);
        final MaterialButton btnFind = sheetView.findViewById(R.id.btn_sheet_search);
        final ChipGroup chipResults = sheetView.findViewById(R.id.chip_group_sheet_results);

        btnFind.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                queryFoodsForSheet(etSearch.getText().toString().trim(),
                        btnFind, chipResults, dialog);
            }
        });

        etSearch.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                    queryFoodsForSheet(etSearch.getText().toString().trim(),
                            btnFind, chipResults, dialog);
                    return true;
                }
                return false;
            }
        });

        // Preload initial suggestions
        queryFoodsForSheet("", btnFind, chipResults, dialog);
        dialog.show();
    }

    private void queryFoodsForSheet(String query,
                                    final MaterialButton btnFind,
                                    final ChipGroup chipResults,
                                    final BottomSheetDialog dialog) {
        btnFind.setEnabled(false);
        ApiService api = ApiClient.getClient().create(ApiService.class);
        api.searchFoods(query).enqueue(new Callback<FoodsResponse>() {
            @Override
            public void onResponse(@NonNull Call<FoodsResponse> call,
                                   @NonNull Response<FoodsResponse> response) {
                btnFind.setEnabled(true);
                chipResults.removeAllViews();

                if (!response.isSuccessful() || response.body() == null
                        || response.body().foods == null
                        || response.body().foods.isEmpty()) {
                    Toast.makeText(ResultActivity.this,
                            "No matching dishes found", Toast.LENGTH_SHORT).show();
                    return;
                }

                List<PredictionResponse.FoodItem> foods = response.body().foods;
                int limit = Math.min(foods.size(), 10);
                for (int i = 0; i < limit; i++) {
                    PredictionResponse.FoodItem fi = foods.get(i);
                    double g  = fi.grams    != null ? fi.grams    : 150;
                    double c  = fi.calories != null ? fi.calories : 0;
                    double p  = fi.proteinG != null ? fi.proteinG : 0;
                    double cb = fi.carbsG   != null ? fi.carbsG   : 0;
                    double f  = fi.fatG     != null ? fi.fatG     : 0;

                    final FoodResultItem item = new FoodResultItem(
                            fi.name, 1.0, g, c, p, cb, f);
                    Chip chip = buildStyledChip(toTitleCase(item.getDisplayName()));
                    chip.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            switchActiveDish(item);
                            dialog.dismiss();
                        }
                    });
                    chipResults.addView(chip);
                }
            }

            @Override
            public void onFailure(@NonNull Call<FoodsResponse> call,
                                  @NonNull Throwable t) {
                btnFind.setEnabled(true);
                Toast.makeText(ResultActivity.this,
                        "Search failed: " + t.getMessage(),
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    // ════════════════════════════════════════════════════════════
    //  GRAM STEPPER, SLIDER & LIVE NUTRIENT UPDATES
    // ════════════════════════════════════════════════════════════

    private void setupStepperAndSlider() {
        findViewById(R.id.btn_grams_minus).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                double next = Math.max(MIN_GRAMS, activeItem.grams - STEP_GRAMS);
                applyNewGrams(next, true);
            }
        });

        findViewById(R.id.btn_grams_plus).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                double next = Math.min(MAX_GRAMS, activeItem.grams + STEP_GRAMS);
                applyNewGrams(next, true);
            }
        });

        sliderGrams.addOnChangeListener(new Slider.OnChangeListener() {
            @Override
            public void onValueChange(@NonNull Slider slider, float value, boolean fromUser) {
                if (fromUser && !isSyncingSlider) {
                    applyNewGrams(value, false);
                }
            }
        });
    }

    private void setupListeners() {
        findViewById(R.id.btn_back).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        findViewById(R.id.tv_wrong_food).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openSearchBottomSheet();
            }
        });

        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveMealToFirestore();
            }
        });
    }

    private void bindActiveItemToHeader(boolean animate) {
        tvFoodName.setText(toTitleCase(activeItem.getDisplayName()));

        int pct = (int) Math.round(activeItem.confidence * 100);
        tvConfidence.setText(pct + "% match");
        boolean lowConf = getIntent().getBooleanExtra("needs_confirmation", false)
                && pct < 50;
        tvConfidence.setTextColor(ContextCompat.getColor(this,
                lowConf ? R.color.ds_warning : R.color.ds_accent_start));

        applyNewGrams(activeItem.grams > 0 ? activeItem.grams : 150, animate);
    }

    private void applyNewGrams(double grams, boolean animate) {
        activeItem.grams = grams;
        tvGramsValue.setText(String.format(Locale.getDefault(), "%.0f g", grams));

        // Sync slider cleanly (clamped to slider max 600g, snapped to 5g step)
        float clamped = (float) Math.max(10.0, Math.min(600.0, Math.round(grams / 5.0) * 5.0));
        isSyncingSlider = true;
        sliderGrams.setValue(clamped);
        isSyncingSlider = false;

        updateMacroDisplay(animate);
    }

    private void updateMacroDisplay(boolean animate) {
        final double targetC  = totalCalories();
        final double targetP  = totalProtein();
        final double targetCb = totalCarbs();
        final double targetF  = totalFat();

        updateWarningBanner(targetC, targetP, targetCb, targetF);

        if (countAnimator != null) {
            countAnimator.cancel();
        }

        if (!animate || !AnimHelper.areAnimationsEnabled(this)) {
            shownCal = targetC;
            shownProt = targetP;
            shownCarb = targetCb;
            shownFat = targetF;
            renderMacroValues(targetC, targetP, targetCb, targetF);
            return;
        }

        final double fromC  = shownCal;
        final double fromP  = shownProt;
        final double fromCb = shownCarb;
        final double fromF  = shownFat;

        countAnimator = ValueAnimator.ofFloat(0f, 1f);
        countAnimator.setDuration(220L);
        countAnimator.setInterpolator(new DecelerateInterpolator());
        countAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator anim) {
                float t = (float) anim.getAnimatedValue();
                shownCal  = fromC  + (targetC  - fromC)  * t;
                shownProt = fromP  + (targetP  - fromP)  * t;
                shownCarb = fromCb + (targetCb - fromCb) * t;
                shownFat  = fromF  + (targetF  - fromF)  * t;
                renderMacroValues(shownCal, shownProt, shownCarb, shownFat);
            }
        });
        countAnimator.start();
    }

    private void renderMacroValues(double cal, double prot, double carb, double fat) {
        tvTotalCalories.setText(String.format(Locale.getDefault(), "%,.0f kcal", cal));
        tvTileProtein.setText(String.format(Locale.getDefault(), "%.1f g", prot));
        tvTileCarbs.setText(String.format(Locale.getDefault(), "%.1f g", carb));
        tvTileFat.setText(String.format(Locale.getDefault(), "%.1f g", fat));

        updateRemainingTile(progTileProt, tvTileProtPct, prot,
                Math.max(1.0, targetProt - eatenTodayProt));
        updateRemainingTile(progTileCarb, tvTileCarbsPct, carb,
                Math.max(1.0, targetCarb - eatenTodayCarb));
        updateRemainingTile(progTileFat, tvTileFatPct, fat,
                Math.max(1.0, targetFat - eatenTodayFat));
    }

    private void updateRemainingTile(ProgressBar bar, TextView label,
                                     double mealMacro, double remainingTarget) {
        int pct = (int) Math.round((mealMacro / remainingTarget) * 100.0);
        bar.setProgress(Math.min(pct, 100));
        label.setText(pct + "% of left");
    }

    private void updateWarningBanner(double mealCal, double mealProt,
                                     double mealCarb, double mealFat) {
        String[] names = { "Calories", "Protein", "Carbs", "Fat" };
        double[] after = {
                eatenTodayCal  + mealCal,
                eatenTodayProt + mealProt,
                eatenTodayCarb + mealCarb,
                eatenTodayFat  + mealFat
        };
        int[] targets = { targetCal, targetProt, targetCarb, targetFat };

        String exceeded = null;
        String near     = null;
        for (int i = 0; i < names.length; i++) {
            if (targets[i] <= 0) continue;
            double pct = (after[i] * 100.0) / targets[i];
            if (pct >= 100.0 && exceeded == null) {
                exceeded = names[i];
            } else if (pct >= NotificationHelper.WARNING_THRESHOLD_PERCENT && near == null) {
                near = names[i];
            }
        }

        if (exceeded != null) {
            bannerWarning.setVisibility(View.VISIBLE);
            tvWarningText.setText("This meal crosses your daily " + exceeded + " limit.");
            tvWarningText.setTextColor(ContextCompat.getColor(this, R.color.ds_danger));
        } else if (near != null) {
            bannerWarning.setVisibility(View.VISIBLE);
            tvWarningText.setText("This meal brings " + near + " close to today's limit.");
            tvWarningText.setTextColor(ContextCompat.getColor(this, R.color.ds_warning));
        } else {
            bannerWarning.setVisibility(View.GONE);
        }
    }

    private double totalCalories() {
        double sum = 0;
        for (FoodResultItem item : itemList) sum += item.getCalories();
        return sum;
    }

    private double totalProtein() {
        double sum = 0;
        for (FoodResultItem item : itemList) sum += item.getProtein();
        return sum;
    }

    private double totalCarbs() {
        double sum = 0;
        for (FoodResultItem item : itemList) sum += item.getCarbs();
        return sum;
    }

    private double totalFat() {
        double sum = 0;
        for (FoodResultItem item : itemList) sum += item.getFat();
        return sum;
    }

    private String toTitleCase(String text) {
        if (text == null || text.isEmpty()) return "Food";
        String[] parts = text.trim().split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String w : parts) {
            if (w.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(w.charAt(0)));
            if (w.length() > 1) sb.append(w.substring(1));
        }
        return sb.toString();
    }

    // ════════════════════════════════════════════════════════════
    //  Firestore: load today's intake & targets + save meal
    // ════════════════════════════════════════════════════════════

    private void loadTodayProgressAndTargets() {
        if (db == null || auth == null || auth.getCurrentUser() == null) return;
        final String uid = auth.getCurrentUser().getUid();

        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        Date startOfToday = cal.getTime();
        cal.add(Calendar.DAY_OF_MONTH, 1);
        Date startOfTomorrow = cal.getTime();

        db.collection("users").document(uid).collection("meals")
            .whereGreaterThanOrEqualTo("timestamp", startOfToday)
            .whereLessThan("timestamp", startOfTomorrow)
            .get()
            .addOnSuccessListener(new OnSuccessListener<QuerySnapshot>() {
                @Override
                public void onSuccess(QuerySnapshot snapshots) {
                    eatenTodayCal = eatenTodayProt = eatenTodayCarb = eatenTodayFat = 0;
                    for (QueryDocumentSnapshot doc : snapshots) {
                        Double c  = doc.getDouble("totalCalories");
                        Double p  = doc.getDouble("totalProtein");
                        Double cb = doc.getDouble("totalCarbs");
                        Double f  = doc.getDouble("totalFat");
                        if (c  != null) eatenTodayCal  += c;
                        if (p  != null) eatenTodayProt += p;
                        if (cb != null) eatenTodayCarb += cb;
                        if (f  != null) eatenTodayFat  += f;
                    }
                    loadUserTargetsOnly(uid);
                }
            });
    }

    private void loadUserTargetsOnly(String uid) {
        db.collection("users").document(uid).get()
            .addOnSuccessListener(new OnSuccessListener<DocumentSnapshot>() {
                @Override
                public void onSuccess(DocumentSnapshot doc) {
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
                    updateMacroDisplay(false);
                }
            });
    }

    /**
     * Writes the meal document with an items array and totals (unchanged Firestore logic).
     * Path: users/{uid}/meals/{auto-id}
     */
    private void saveMealToFirestore() {
        if (isSaving) return;

        if (itemList.isEmpty()) {
            Toast.makeText(this,
                    "No items to save — select a dish first",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        if (db == null || auth == null || auth.getCurrentUser() == null) {
            Toast.makeText(this,
                    "Firebase not configured – meal not saved",
                    Toast.LENGTH_LONG).show();
            playSavePulseAndGoHome();
            return;
        }

        FirebaseUser user = auth.getCurrentUser();
        String uid = user.getUid();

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

        Map<String, Object> meal = new HashMap<>();
        meal.put("items",         itemsArray);
        meal.put("totalCalories", totalCal);
        meal.put("totalProtein",  totalProt);
        meal.put("totalCarbs",    totalCarb);
        meal.put("totalFat",      totalFat);
        meal.put("timestamp",     FieldValue.serverTimestamp());

        isSaving = true;
        btnSave.setEnabled(false);
        btnSave.setText("Saving…");

        db.collection("users").document(uid)
            .collection("meals").add(meal)
            .addOnSuccessListener(new OnSuccessListener<DocumentReference>() {
                @Override
                public void onSuccess(DocumentReference docRef) {
                    Toast.makeText(ResultActivity.this,
                            "Added to today!", Toast.LENGTH_SHORT).show();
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
                    btnSave.setText("Add to today");
                }
            });
    }

    private void checkNotificationLimits() {
        final FirebaseUser user = auth.getCurrentUser();
        if (user == null) { playSavePulseAndGoHome(); return; }

        final String uid = user.getUid();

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

        db.collection("users").document(uid).collection("meals")
            .whereGreaterThanOrEqualTo("timestamp", startOfToday)
            .whereLessThan("timestamp", startOfTomorrow)
            .get()
            .addOnSuccessListener(new OnSuccessListener<QuerySnapshot>() {
                @Override
                public void onSuccess(QuerySnapshot snapshots) {
                    double tCal = 0, tProt = 0, tCarb = 0, tFat = 0;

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
                    playSavePulseAndGoHome();
                }
            });
    }

    private void loadTargetsAndNotify(final double totalCal,
                                      final double totalProt,
                                      final double totalCarb,
                                      final double totalFat,
                                      final String todayStr) {
        if (auth == null || auth.getCurrentUser() == null) {
            playSavePulseAndGoHome();
            return;
        }
        String uid = auth.getCurrentUser().getUid();

        db.collection("users").document(uid).get()
            .addOnSuccessListener(new OnSuccessListener<DocumentSnapshot>() {
                @Override
                public void onSuccess(DocumentSnapshot doc) {
                    int tCal  = 2000;
                    int tProt = 60;
                    int tCarb = 250;
                    int tFat  = 65;

                    if (doc.exists()) {
                        if (doc.getLong("calorieTarget") != null)
                            tCal = doc.getLong("calorieTarget").intValue();
                        if (doc.getLong("proteinTarget") != null)
                            tProt = doc.getLong("proteinTarget").intValue();
                        if (doc.getLong("carbsTarget") != null)
                            tCarb = doc.getLong("carbsTarget").intValue();
                        if (doc.getLong("fatTarget") != null)
                            tFat = doc.getLong("fatTarget").intValue();
                    }

                    NotificationHelper.checkAndNotify(
                            ResultActivity.this,
                            totalCal, totalProt, totalCarb, totalFat,
                            tCal, tProt, tCarb, tFat,
                            todayStr);

                    playSavePulseAndGoHome();
                }
            })
            .addOnFailureListener(new OnFailureListener() {
                @Override
                public void onFailure(@NonNull Exception e) {
                    Log.e(TAG, "Failed to load targets", e);
                    playSavePulseAndGoHome();
                }
            });
    }

    /** Plays a short soft glow pulse on the save button, then returns to Home. */
    private void playSavePulseAndGoHome() {
        if (!AnimHelper.areAnimationsEnabled(this)) {
            goToMain();
            return;
        }
        saveGlowPulse.setAlpha(0f);
        saveGlowPulse.setScaleX(0.95f);
        saveGlowPulse.setScaleY(0.95f);
        saveGlowPulse.animate()
                .alpha(0.9f)
                .scaleX(1.06f)
                .scaleY(1.25f)
                .setDuration(220L)
                .start();

        btnSave.animate()
                .scaleX(1.02f)
                .scaleY(1.02f)
                .setDuration(180L)
                .start();

        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override
            public void run() {
                goToMain();
            }
        }, 320L);
    }

    private void goToMain() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
        finish();
    }
}
