package com.example.foodvison.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.foodvison.R;
import com.example.foodvison.activities.LoginActivity;
import com.example.foodvison.activities.SetTargetsActivity;
import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

/**
 * ProfileFragment.java — third tab: user info, targets, logout.
 *
 * On creation:
 *   1. Gets the current user from FirebaseAuth.
 *   2. Loads the user document from Firestore (users/{uid}).
 *   3. Displays name, email, and daily targets.
 *
 * Actions:
 *   Edit Targets → SetTargetsActivity (pre-filled, editing mode)
 *   Logout       → FirebaseAuth.signOut() → LoginActivity
 */
public class ProfileFragment extends Fragment {

    private TextView tvName, tvEmail;
    private TextView tvCalTarget, tvProtTarget, tvCarbsTarget, tvFatTarget;
    private MaterialButton btnEdit, btnLogout;

    private FirebaseAuth      auth;
    private FirebaseFirestore  db;

    // Current targets – kept in memory so we can pass them
    // to SetTargetsActivity for pre-filling
    private int currentCal  = 0;
    private int currentProt = 0;
    private int currentCarb = 0;
    private int currentFat  = 0;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_profile,
                                     container, false);

        // ── Firebase instances ───────────────────────────────────
        try {
            auth = FirebaseAuth.getInstance();
            db   = FirebaseFirestore.getInstance();
        } catch (Exception e) {
            // Firebase not configured – show placeholder data
            auth = null;
            db   = null;
        }

        // ── Bind views ──────────────────────────────────────────
        tvName        = view.findViewById(R.id.tv_name);
        tvEmail       = view.findViewById(R.id.tv_email);
        tvCalTarget   = view.findViewById(R.id.tv_cal_target);
        tvProtTarget  = view.findViewById(R.id.tv_protein_target);
        tvCarbsTarget = view.findViewById(R.id.tv_carbs_target);
        tvFatTarget   = view.findViewById(R.id.tv_fat_target);
        btnEdit       = view.findViewById(R.id.btn_edit_targets);
        btnLogout     = view.findViewById(R.id.btn_logout);

        // ── Load user data from Firestore ───────────────────────
        loadUserProfile();

        // ── Edit Targets button ─────────────────────────────────
        btnEdit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // Open SetTargetsActivity in editing mode with
                // the current values pre-filled
                Intent intent = new Intent(getActivity(),
                                           SetTargetsActivity.class);
                intent.putExtra("is_new_user",   false);
                intent.putExtra("current_cal",   currentCal);
                intent.putExtra("current_prot",  currentProt);
                intent.putExtra("current_carb",  currentCarb);
                intent.putExtra("current_fat",   currentFat);
                startActivity(intent);
            }
        });

        // ── Logout button ───────────────────────────────────────
        btnLogout.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // Sign out from Firebase (guard against null)
                if (auth != null) {
                    auth.signOut();
                }

                Toast.makeText(getActivity(),
                        "Logged out", Toast.LENGTH_SHORT).show();

                // Navigate to LoginActivity and clear the back stack
                Intent intent = new Intent(getActivity(),
                                           LoginActivity.class);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                              | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
            }
        });

        return view;
    }

    /**
     * Reads the users/{uid} document from Firestore and fills the UI.
     */
    private void loadUserProfile() {
        // If Firebase is not configured, show placeholder text
        if (auth == null || db == null) {
            tvName.setText("User (Firebase not configured)");
            tvEmail.setText("—");
            tvCalTarget.setText("Calories: 2000 kcal");
            tvProtTarget.setText("Protein: 60 g");
            tvCarbsTarget.setText("Carbs: 250 g");
            tvFatTarget.setText("Fat: 65 g");
            return;
        }

        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) return;

        String uid = currentUser.getUid();

        // Show email from FirebaseAuth immediately
        tvEmail.setText(currentUser.getEmail());

        // Fetch the full profile from Firestore
        db.collection("users").document(uid).get()
            .addOnSuccessListener(new OnSuccessListener<DocumentSnapshot>() {
                @Override
                public void onSuccess(DocumentSnapshot doc) {
                    if (doc.exists()) {
                        // Name
                        String name = doc.getString("name");
                        tvName.setText(name != null ? name : "User");

                        // Targets (default to 0 if missing)
                        currentCal  = doc.getLong("calorieTarget") != null
                                ? doc.getLong("calorieTarget").intValue() : 0;
                        currentProt = doc.getLong("proteinTarget") != null
                                ? doc.getLong("proteinTarget").intValue() : 0;
                        currentCarb = doc.getLong("carbsTarget") != null
                                ? doc.getLong("carbsTarget").intValue() : 0;
                        currentFat  = doc.getLong("fatTarget") != null
                                ? doc.getLong("fatTarget").intValue() : 0;

                        // Update the text views
                        tvCalTarget.setText("Calories: " + currentCal + " kcal");
                        tvProtTarget.setText("Protein: " + currentProt + " g");
                        tvCarbsTarget.setText("Carbs: " + currentCarb + " g");
                        tvFatTarget.setText("Fat: " + currentFat + " g");
                    } else {
                        tvName.setText("User");
                    }
                }
            })
            .addOnFailureListener(new OnFailureListener() {
                @Override
                public void onFailure(@NonNull Exception e) {
                    if (getActivity() != null) {
                        Toast.makeText(getActivity(),
                                "Could not load profile: " + e.getMessage(),
                                Toast.LENGTH_SHORT).show();
                    }
                }
            });
    }
}
