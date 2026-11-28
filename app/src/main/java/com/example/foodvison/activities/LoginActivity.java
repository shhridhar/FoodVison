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
 * LoginActivity — sign-in screen with glassmorphic design.
 *
 * Features:
 *   - Glass panel form with icon-adorned input fields
 *   - Blue gradient "Sign In" button with loading state
 *   - Inline error messages in danger color
 *
 * Flow:
 *   1. If user is already signed in → skip to MainActivity.
 *   2. Otherwise show email + password fields.
 *   3. On success → MainActivity.
 *   4. On failure → inline error or toast.
 */
public class LoginActivity extends AppCompatActivity {

    private static final String TAG = "LoginActivity";

    private TextInputEditText etEmail, etPassword;
    private MaterialButton    btnLogin;
    private TextView          tvRegisterLink;
    private TextView          tvEmailError, tvPasswordError;
    private ProgressBar       progressLogin;

    private FirebaseAuth auth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // ── Safely get FirebaseAuth ─────────────────────────────
        try {
            auth = FirebaseAuth.getInstance();
            // If already signed in, skip to Main
            if (auth.getCurrentUser() != null) {
                startActivity(new Intent(this, MainActivity.class));
                finish();
                return;
            }
        } catch (Exception e) {
            Log.w(TAG, "Firebase not configured: " + e.getMessage());
            auth = null;
        }

        setContentView(R.layout.activity_login);

        // ── Edge-to-edge ────────────────────────────────────────
        EdgeToEdge.apply(this, findViewById(android.R.id.content));

        // ── Bind views ──────────────────────────────────────────
        etEmail        = findViewById(R.id.et_email);
        etPassword     = findViewById(R.id.et_password);
        btnLogin       = findViewById(R.id.btn_login);
        tvRegisterLink = findViewById(R.id.tv_register_link);
        tvEmailError   = findViewById(R.id.tv_email_error);
        tvPasswordError = findViewById(R.id.tv_password_error);
        progressLogin  = findViewById(R.id.progress_login);

        // ── Login button click ──────────────────────────────────
        btnLogin.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                attemptLogin();
            }
        });

        // ── Register link click ─────────────────────────────────
        tvRegisterLink.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(LoginActivity.this,
                                         RegisterActivity.class));
            }
        });
    }

    /**
     * Validates inputs, then calls Firebase signInWithEmailAndPassword.
     * Shows inline errors in danger color instead of setError().
     */
    private void attemptLogin() {
        // Clear previous errors
        tvEmailError.setVisibility(View.GONE);
        tvPasswordError.setVisibility(View.GONE);

        String email    = etEmail.getText()    != null
                ? etEmail.getText().toString().trim()    : "";
        String password = etPassword.getText() != null
                ? etPassword.getText().toString().trim() : "";

        // ── Input validation with inline errors ─────────────────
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

        // ── If Firebase is not configured, use placeholder ──────
        if (auth == null) {
            Toast.makeText(this,
                    "Firebase not configured – add google-services.json",
                    Toast.LENGTH_LONG).show();
            startActivity(new Intent(this, MainActivity.class));
            finish();
            return;
        }

        // ── Show loading state ──────────────────────────────────
        setLoading(true);

        // ── Firebase sign-in ────────────────────────────────────
        auth.signInWithEmailAndPassword(email, password)
            .addOnCompleteListener(new OnCompleteListener<AuthResult>() {
                @Override
                public void onComplete(@NonNull Task<AuthResult> task) {
                    if (task.isSuccessful()) {
                        Toast.makeText(LoginActivity.this,
                                "Login successful",
                                Toast.LENGTH_SHORT).show();
                        startActivity(new Intent(LoginActivity.this,
                                                 MainActivity.class));
                        finish();
                    } else {
                        setLoading(false);
                        String error = (task.getException() != null)
                                ? task.getException().getMessage()
                                : "Login failed";
                        // Show Firebase error as inline password error
                        tvPasswordError.setText(error);
                        tvPasswordError.setVisibility(View.VISIBLE);
                    }
                }
            });
    }

    /**
     * Toggles the loading state of the login button.
     */
    private void setLoading(boolean loading) {
        if (loading) {
            btnLogin.setEnabled(false);
            btnLogin.setText("Signing in…");
            btnLogin.setAlpha(0.6f);
            progressLogin.setVisibility(View.VISIBLE);
        } else {
            btnLogin.setEnabled(true);
            btnLogin.setText("Sign In");
            btnLogin.setAlpha(1.0f);
            progressLogin.setVisibility(View.GONE);
        }
    }
}
