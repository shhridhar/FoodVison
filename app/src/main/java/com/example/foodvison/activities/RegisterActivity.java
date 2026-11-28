package com.example.foodvison.activities;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.util.Patterns;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.example.foodvison.R;
import com.example.foodvison.utils.EdgeToEdge;
import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;

/**
 * RegisterActivity — account creation with glassmorphic design.
 *
 * Features:
 *   - Glass panel form with icon-adorned input fields
 *   - Blue gradient button with loading state
 *   - Inline error messages in danger color (#FF3B5C)
 *
 * Flow (Firebase logic untouched):
 *   1. Validate name, email, password, confirm-password.
 *   2. createUserWithEmailAndPassword.
 *   3. On success → SetTargetsActivity (pass name + email).
 *   4. On failure → show inline error.
 */
public class RegisterActivity extends AppCompatActivity {

    private static final String TAG = "RegisterActivity";

    private TextInputEditText etName, etEmail, etPassword, etConfirmPassword;
    private MaterialButton    btnRegister;
    private TextView          tvLoginLink;
    private TextView          tvNameError, tvEmailError;
    private TextView          tvPasswordError, tvConfirmError;
    private ProgressBar       progressRegister;

    private FirebaseAuth auth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        // ── Edge-to-edge ────────────────────────────────────────
        EdgeToEdge.apply(this, findViewById(android.R.id.content));

        // Safely get Firebase Auth
        try {
            auth = FirebaseAuth.getInstance();
        } catch (Exception e) {
            Log.w(TAG, "Firebase not configured: " + e.getMessage());
            auth = null;
        }

        // ── Bind views ──────────────────────────────────────────
        etName            = findViewById(R.id.et_name);
        etEmail           = findViewById(R.id.et_email);
        etPassword        = findViewById(R.id.et_password);
        etConfirmPassword = findViewById(R.id.et_confirm_password);
        btnRegister       = findViewById(R.id.btn_register);
        tvLoginLink       = findViewById(R.id.tv_login_link);

        // Inline error views
        tvNameError     = findViewById(R.id.tv_name_error);
        tvEmailError    = findViewById(R.id.tv_email_error);
        tvPasswordError = findViewById(R.id.tv_password_error);
        tvConfirmError  = findViewById(R.id.tv_confirm_error);
        progressRegister = findViewById(R.id.progress_register);

        btnRegister.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                attemptRegister();
            }
        });

        tvLoginLink.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
    }

    private void attemptRegister() {
        // ── Clear previous inline errors ────────────────────────
        tvNameError.setVisibility(View.GONE);
        tvEmailError.setVisibility(View.GONE);
        tvPasswordError.setVisibility(View.GONE);
        tvConfirmError.setVisibility(View.GONE);

        String name     = etName.getText()            != null
                ? etName.getText().toString().trim()            : "";
        String email    = etEmail.getText()           != null
                ? etEmail.getText().toString().trim()           : "";
        String password = etPassword.getText()        != null
                ? etPassword.getText().toString().trim()        : "";
        String confirm  = etConfirmPassword.getText() != null
                ? etConfirmPassword.getText().toString().trim() : "";

        // ── Validation with inline errors ───────────────────────
        if (TextUtils.isEmpty(name)) {
            tvNameError.setText("Name is required");
            tvNameError.setVisibility(View.VISIBLE);
            etName.requestFocus();
            return;
        }
        if (TextUtils.isEmpty(email)) {
            tvEmailError.setText("Email is required");
            tvEmailError.setVisibility(View.VISIBLE);
            etEmail.requestFocus();
            return;
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            tvEmailError.setText("Enter a valid email address");
            tvEmailError.setVisibility(View.VISIBLE);
            etEmail.requestFocus();
            return;
        }
        if (TextUtils.isEmpty(password)) {
            tvPasswordError.setText("Password is required");
            tvPasswordError.setVisibility(View.VISIBLE);
            etPassword.requestFocus();
            return;
        }
        if (password.length() < 6) {
            tvPasswordError.setText("Password must be at least 6 characters");
            tvPasswordError.setVisibility(View.VISIBLE);
            etPassword.requestFocus();
            return;
        }
        if (!password.equals(confirm)) {
            tvConfirmError.setText("Passwords do not match");
            tvConfirmError.setVisibility(View.VISIBLE);
            etConfirmPassword.requestFocus();
            return;
        }

        // ── Placeholder if Firebase isn't configured ────────────
        if (auth == null) {
            Toast.makeText(this,
                    "Firebase not configured – add google-services.json",
                    Toast.LENGTH_LONG).show();
            Intent intent = new Intent(this, SetTargetsActivity.class);
            intent.putExtra("user_name",   name);
            intent.putExtra("user_email",  email);
            intent.putExtra("is_new_user", true);
            startActivity(intent);
            finish();
            return;
        }

        // ── Show loading state ──────────────────────────────────
        setLoading(true);

        final String userName  = name;
        final String userEmail = email;

        // ── Firebase create account ─────────────────────────────
        auth.createUserWithEmailAndPassword(email, password)
            .addOnCompleteListener(new OnCompleteListener<AuthResult>() {
                @Override
                public void onComplete(@NonNull Task<AuthResult> task) {
                    if (task.isSuccessful()) {
                        Toast.makeText(RegisterActivity.this,
                                "Account created!",
                                Toast.LENGTH_SHORT).show();
                        Intent intent = new Intent(RegisterActivity.this,
                                                   SetTargetsActivity.class);
                        intent.putExtra("user_name",   userName);
                        intent.putExtra("user_email",  userEmail);
                        intent.putExtra("is_new_user", true);
                        startActivity(intent);
                        finish();
                    } else {
                        setLoading(false);
                        String error = (task.getException() != null)
                                ? task.getException().getMessage()
                                : "Registration failed";
                        // Show Firebase error inline
                        tvEmailError.setText(error);
                        tvEmailError.setVisibility(View.VISIBLE);
                    }
                }
            });
    }

    /**
     * Toggles the loading state on the register button.
     */
    private void setLoading(boolean loading) {
        if (loading) {
            btnRegister.setEnabled(false);
            btnRegister.setText("Creating account…");
            btnRegister.setAlpha(0.6f);
            progressRegister.setVisibility(View.VISIBLE);
        } else {
            btnRegister.setEnabled(true);
            btnRegister.setText("Create Account");
            btnRegister.setAlpha(1.0f);
            progressRegister.setVisibility(View.GONE);
        }
    }
}
