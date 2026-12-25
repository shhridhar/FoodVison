package com.example.foodvison.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.foodvison.R;
import com.example.foodvison.activities.LoginActivity;
import com.example.foodvison.utils.NotificationHelper;
import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.slider.Slider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.util.HashMap;
import java.util.Map;

/**
 * ProfileFragment — avatar with orange ring, inline number-tile sliders to
 * edit daily targets directly, notification toggle, and logout.
 */
public class ProfileFragment extends Fragment {

    private TextView tvName, tvEmail, tvNotifSubtitle;
    private TextView tvCalTarget, tvProtTarget, tvCarbsTarget, tvFatTarget;
    private Slider   sliderCal, sliderProt, sliderCarbs, sliderFat;
    private MaterialSwitch switchNotifications;
    private MaterialButton btnSaveTargets, btnLogout;

    private FirebaseAuth      auth;
    private FirebaseFirestore db;

    private int currentCal  = 2000;
    private int currentProt = 60;
    private int currentCarb = 250;
    private int currentFat  = 65;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_profile, container, false);

        try {
            auth = FirebaseAuth.getInstance();
            db   = FirebaseFirestore.getInstance();
        } catch (Exception e) {
            auth = null;
            db   = null;
        }

        bindViews(view);
        setupSliders();
        setupNotifications();
        setupButtons();
        loadUserProfile();

        return view;
    }

    private void bindViews(View view) {
        tvName              = view.findViewById(R.id.tv_name);
        tvEmail             = view.findViewById(R.id.tv_email);
        tvNotifSubtitle     = view.findViewById(R.id.tv_notif_subtitle);
        tvCalTarget         = view.findViewById(R.id.tv_cal_target);
        tvProtTarget        = view.findViewById(R.id.tv_protein_target);
        tvCarbsTarget       = view.findViewById(R.id.tv_carbs_target);
        tvFatTarget         = view.findViewById(R.id.tv_fat_target);
        sliderCal           = view.findViewById(R.id.slider_calories);
        sliderProt          = view.findViewById(R.id.slider_protein);
        sliderCarbs         = view.findViewById(R.id.slider_carbs);
        sliderFat           = view.findViewById(R.id.slider_fat);
        switchNotifications = view.findViewById(R.id.switch_notifications);
        btnSaveTargets      = view.findViewById(R.id.btn_edit_targets);
        btnLogout           = view.findViewById(R.id.btn_logout);
    }

    private void setupSliders() {
        sliderCal.addOnChangeListener(new Slider.OnChangeListener() {
            @Override
            public void onValueChange(@NonNull Slider slider, float value, boolean fromUser) {
                currentCal = Math.round(value);
                tvCalTarget.setText(String.valueOf(currentCal));
            }
        });

        sliderProt.addOnChangeListener(new Slider.OnChangeListener() {
            @Override
            public void onValueChange(@NonNull Slider slider, float value, boolean fromUser) {
                currentProt = Math.round(value);
                tvProtTarget.setText(String.valueOf(currentProt));
            }
        });

        sliderCarbs.addOnChangeListener(new Slider.OnChangeListener() {
            @Override
            public void onValueChange(@NonNull Slider slider, float value, boolean fromUser) {
                currentCarb = Math.round(value);
                tvCarbsTarget.setText(String.valueOf(currentCarb));
            }
        });

        sliderFat.addOnChangeListener(new Slider.OnChangeListener() {
            @Override
            public void onValueChange(@NonNull Slider slider, float value, boolean fromUser) {
                currentFat = Math.round(value);
                tvFatTarget.setText(String.valueOf(currentFat));
            }
        });
    }

    private void setupNotifications() {
        if (getContext() == null) return;
        tvNotifSubtitle.setText("Alert at " + NotificationHelper.WARNING_THRESHOLD_PERCENT
                + "% and 100% of daily target");

        boolean enabled = NotificationHelper.isNotificationsEnabled(requireContext());
        switchNotifications.setChecked(enabled);

        switchNotifications.setOnCheckedChangeListener(
                new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (getContext() != null) {
                    NotificationHelper.setNotificationsEnabled(requireContext(), isChecked);
                }
            }
        });
    }

    private void setupButtons() {
        btnSaveTargets.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveTargetsToFirestore();
            }
        });

        btnLogout.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (auth != null) {
                    auth.signOut();
                }
                Toast.makeText(getActivity(), "Logged out", Toast.LENGTH_SHORT).show();
                Intent intent = new Intent(getActivity(), LoginActivity.class);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
            }
        });
    }

    private void loadUserProfile() {
        if (auth == null || db == null) {
            tvName.setText("User");
            tvEmail.setText("—");
            syncSlidersToValues();
            return;
        }

        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) return;

        tvEmail.setText(currentUser.getEmail());

        db.collection("users").document(currentUser.getUid()).get()
            .addOnSuccessListener(new OnSuccessListener<DocumentSnapshot>() {
                @Override
                public void onSuccess(DocumentSnapshot doc) {
                    if (!isAdded()) return;
                    if (doc.exists()) {
                        String name = doc.getString("name");
                        tvName.setText(name != null ? name : "User");

                        if (doc.getLong("calorieTarget") != null)
                            currentCal = doc.getLong("calorieTarget").intValue();
                        if (doc.getLong("proteinTarget") != null)
                            currentProt = doc.getLong("proteinTarget").intValue();
                        if (doc.getLong("carbsTarget") != null)
                            currentCarb = doc.getLong("carbsTarget").intValue();
                        if (doc.getLong("fatTarget") != null)
                            currentFat = doc.getLong("fatTarget").intValue();

                        syncSlidersToValues();
                    } else {
                        tvName.setText("User");
                    }
                }
            });
    }

    private void syncSlidersToValues() {
        sliderCal.setValue(snap(currentCal, 500, 5000, 50));
        sliderProt.setValue(snap(currentProt, 10, 300, 5));
        sliderCarbs.setValue(snap(currentCarb, 50, 600, 10));
        sliderFat.setValue(snap(currentFat, 10, 200, 5));

        tvCalTarget.setText(String.valueOf(currentCal));
        tvProtTarget.setText(String.valueOf(currentProt));
        tvCarbsTarget.setText(String.valueOf(currentCarb));
        tvFatTarget.setText(String.valueOf(currentFat));
    }

    private float snap(int val, float min, float max, float step) {
        float clamped = Math.max(min, Math.min(max, val));
        return Math.round(clamped / step) * step;
    }

    private void saveTargetsToFirestore() {
        if (auth == null || db == null || auth.getCurrentUser() == null) {
            Toast.makeText(getActivity(), "Targets updated locally", Toast.LENGTH_SHORT).show();
            return;
        }

        btnSaveTargets.setEnabled(false);
        btnSaveTargets.setText("Saving…");

        Map<String, Object> updates = new HashMap<>();
        updates.put("calorieTarget", currentCal);
        updates.put("proteinTarget", currentProt);
        updates.put("carbsTarget",   currentCarb);
        updates.put("fatTarget",     currentFat);

        db.collection("users").document(auth.getCurrentUser().getUid())
            .set(updates, SetOptions.merge())
            .addOnSuccessListener(new OnSuccessListener<Void>() {
                @Override
                public void onSuccess(Void unused) {
                    if (!isAdded()) return;
                    btnSaveTargets.setEnabled(true);
                    btnSaveTargets.setText("Save Targets");
                    Toast.makeText(getActivity(), "Targets saved!", Toast.LENGTH_SHORT).show();
                }
            })
            .addOnFailureListener(new OnFailureListener() {
                @Override
                public void onFailure(@NonNull Exception e) {
                    if (!isAdded()) return;
                    btnSaveTargets.setEnabled(true);
                    btnSaveTargets.setText("Save Targets");
                    Toast.makeText(getActivity(),
                            "Save failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                }
            });
    }
}
