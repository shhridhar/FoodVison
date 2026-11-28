package com.example.foodvison.activities;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.example.foodvison.R;
import com.example.foodvison.utils.EdgeToEdge;
import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.slider.Slider;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import android.util.Log;

import java.util.HashMap;
import java.util.Map;

/**
 * SetTargetsActivity — daily nutrient targets with slider tiles.
 *
 * UI: 4 large number tiles with sliders in a 2x2 grid,
 * a "Suggest for me" button, and a gradient save button.
 *
 * The hidden EditTexts (et_calories etc.) are kept in sync
 * with the sliders so the existing saveTargets() logic works
 * without any changes.
 *
 * Firebase/Firestore logic is UNCHANGED.
 */
public class SetTargetsActivity extends AppCompatActivity {

    private TextInputEditText etCalories, etProtein, etCarbs, etFat;
    private MaterialButton    btnSave;
    private ProgressBar       progressSave;

    // Sliders
    private Slider sliderCal, sliderProt, sliderCarb, sliderFat;

    // Large number displays
    private TextView tvCalValue, tvProtValue, tvCarbValue, tvFatValue;

    private FirebaseFirestore db;
    private FirebaseAuth      auth;

    // Extras from the calling screen
    private boolean isNewUser;
    private String  userName;
    private String  userEmail;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_set_targets);

        // ── Edge-to-edge ────────────────────────────────────────
        EdgeToEdge.apply(this, findViewById(android.R.id.content));

        // ── Firebase instances ───────────────────────────────────
        try {
            db   = FirebaseFirestore.getInstance();
            auth = FirebaseAuth.getInstance();
        } catch (Exception e) {
            Log.w("SetTargets", "Firebase not configured: " + e.getMessage());
            db   = null;
            auth = null;
        }

        // ── Read Intent extras ──────────────────────────────────
        Intent extras = getIntent();
        isNewUser = extras.getBooleanExtra("is_new_user", false);
        userName  = extras.getStringExtra("user_name");
        userEmail = extras.getStringExtra("user_email");

        // ── Bind hidden EditTexts (keep existing IDs) ───────────
        etCalories = findViewById(R.id.et_calories);
        etProtein  = findViewById(R.id.et_protein);
        etCarbs    = findViewById(R.id.et_carbs);
        etFat      = findViewById(R.id.et_fat);
        btnSave    = findViewById(R.id.btn_save_targets);
        progressSave = findViewById(R.id.progress_save);

        // ── Bind sliders and value displays ─────────────────────
        sliderCal  = findViewById(R.id.slider_calories);
        sliderProt = findViewById(R.id.slider_protein);
        sliderCarb = findViewById(R.id.slider_carbs);
        sliderFat  = findViewById(R.id.slider_fat);

        tvCalValue  = findViewById(R.id.tv_cal_value);
        tvProtValue = findViewById(R.id.tv_prot_value);
        tvCarbValue = findViewById(R.id.tv_carb_value);
        tvFatValue  = findViewById(R.id.tv_fat_value);

        // ── Sync sliders → hidden EditTexts + display ───────────
        sliderCal.addOnChangeListener(new Slider.OnChangeListener() {
            @Override
            public void onValueChange(@NonNull Slider s, float v, boolean u) {
                int val = (int) v;
                tvCalValue.setText(String.valueOf(val));
                etCalories.setText(String.valueOf(val));
            }
        });
        sliderProt.addOnChangeListener(new Slider.OnChangeListener() {
            @Override
            public void onValueChange(@NonNull Slider s, float v, boolean u) {
                int val = (int) v;
                tvProtValue.setText(String.valueOf(val));
                etProtein.setText(String.valueOf(val));
            }
        });
        sliderCarb.addOnChangeListener(new Slider.OnChangeListener() {
            @Override
            public void onValueChange(@NonNull Slider s, float v, boolean u) {
                int val = (int) v;
                tvCarbValue.setText(String.valueOf(val));
                etCarbs.setText(String.valueOf(val));
            }
        });
        sliderFat.addOnChangeListener(new Slider.OnChangeListener() {
            @Override
            public void onValueChange(@NonNull Slider s, float v, boolean u) {
                int val = (int) v;
                tvFatValue.setText(String.valueOf(val));
                etFat.setText(String.valueOf(val));
            }
        });

        // ── Pre-fill when editing existing targets ──────────────
        if (!isNewUser) {
            int cal  = extras.getIntExtra("current_cal",  0);
            int prot = extras.getIntExtra("current_prot", 0);
            int carb = extras.getIntExtra("current_carb", 0);
            int fat  = extras.getIntExtra("current_fat",  0);

            if (cal  > 0) setSlider(sliderCal,  tvCalValue,  etCalories, cal,  500, 5000);
            if (prot > 0) setSlider(sliderProt, tvProtValue, etProtein,  prot, 10,  300);
            if (carb > 0) setSlider(sliderCarb, tvCarbValue, etCarbs,    carb, 50,  600);
            if (fat  > 0) setSlider(sliderFat,  tvFatValue,  etFat,      fat,  10,  200);
        }

        // ── "Suggest for me" fills sensible defaults ────────────
        View btnSuggest = findViewById(R.id.btn_suggest);
        btnSuggest.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sliderCal.setValue(2000);
                sliderProt.setValue(60);
                sliderCarb.setValue(250);
                sliderFat.setValue(65);
                // OnChangeListeners auto-update the displays + EditTexts
            }
        });

        // ── Save button click ───────────────────────────────────
        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveTargets();
            }
        });
    }

    /** Sets a slider value, clamping to its range. */
    private void setSlider(Slider slider, TextView display,
                           TextInputEditText edit, int value,
                           int min, int max) {
        int clamped = Math.max(min, Math.min(value, max));
        slider.setValue(clamped);
        display.setText(String.valueOf(clamped));
        edit.setText(String.valueOf(clamped));
    }

    // ════════════════════════════════════════════════════════════
    //  saveTargets() — Firebase logic UNCHANGED from original
    // ════════════════════════════════════════════════════════════

    private void saveTargets() {
        String calStr  = etCalories.getText() != null
                ? etCalories.getText().toString().trim() : "";
        String protStr = etProtein.getText()  != null
                ? etProtein.getText().toString().trim()  : "";
        String carbStr = etCarbs.getText()    != null
                ? etCarbs.getText().toString().trim()    : "";
        String fatStr  = etFat.getText()      != null
                ? etFat.getText().toString().trim()      : "";

        if (TextUtils.isEmpty(calStr) || TextUtils.isEmpty(protStr)
                || TextUtils.isEmpty(carbStr) || TextUtils.isEmpty(fatStr)) {
            Toast.makeText(this, "Move all sliders first",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        int cal, prot, carb, fat;
        try {
            cal  = Integer.parseInt(calStr);
            prot = Integer.parseInt(protStr);
            carb = Integer.parseInt(carbStr);
            fat  = Integer.parseInt(fatStr);
        } catch (NumberFormatException e) {
            Toast.makeText(this, "Please enter valid numbers",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        if (cal <= 0 || prot <= 0 || carb <= 0 || fat <= 0) {
            Toast.makeText(this, "Targets must be greater than zero",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        if (auth == null || db == null) {
            Toast.makeText(this, "Firebase not configured – skipping save",
                    Toast.LENGTH_LONG).show();
            Intent intent = new Intent(this, MainActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                          | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            return;
        }

        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            Toast.makeText(this, "Not signed in!", Toast.LENGTH_SHORT).show();
            return;
        }
        String uid = currentUser.getUid();

        Map<String, Object> data = new HashMap<>();
        data.put("calorieTarget", cal);
        data.put("proteinTarget", prot);
        data.put("carbsTarget",   carb);
        data.put("fatTarget",     fat);

        if (isNewUser && userName != null) {
            data.put("name",  userName);
            data.put("email", userEmail);
        }

        // ── Loading state ───────────────────────────────────────
        btnSave.setEnabled(false);
        btnSave.setText("Saving…");
        btnSave.setAlpha(0.6f);
        progressSave.setVisibility(View.VISIBLE);

        db.collection("users").document(uid)
            .set(data, com.google.firebase.firestore.SetOptions.merge())
            .addOnSuccessListener(new OnSuccessListener<Void>() {
                @Override
                public void onSuccess(Void unused) {
                    Toast.makeText(SetTargetsActivity.this,
                            "Targets saved!", Toast.LENGTH_SHORT).show();
                    Intent intent = new Intent(SetTargetsActivity.this,
                                               MainActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                                  | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                }
            })
            .addOnFailureListener(new OnFailureListener() {
                @Override
                public void onFailure(@NonNull Exception e) {
                    Toast.makeText(SetTargetsActivity.this,
                            "Error: " + e.getMessage(),
                            Toast.LENGTH_LONG).show();
                    btnSave.setEnabled(true);
                    btnSave.setText(R.string.btn_save_targets);
                    btnSave.setAlpha(1.0f);
                    progressSave.setVisibility(View.GONE);
                }
            });
    }
}
