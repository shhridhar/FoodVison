package com.example.foodvison.models;

/**
 * User.java — POJO that represents a user profile.
 *
 * Maps to a document in the Firestore "users/{uid}" collection.
 * Stores the daily nutrient targets the user sets after registration.
 */
public class User {

    private String email;          // user's email address
    private String name;           // display name
    private int    calorieTarget;  // daily calorie goal (kcal)
    private int    proteinTarget;  // daily protein goal (g)
    private int    carbsTarget;    // daily carbs goal (g)
    private int    fatTarget;      // daily fat goal (g)

    /** Empty constructor (required by Firestore later) */
    public User() { }

    /** Full constructor */
    public User(String email, String name,
                int calorieTarget, int proteinTarget,
                int carbsTarget, int fatTarget) {
        this.email         = email;
        this.name          = name;
        this.calorieTarget = calorieTarget;
        this.proteinTarget = proteinTarget;
        this.carbsTarget   = carbsTarget;
        this.fatTarget     = fatTarget;
    }

    // ── Getters ──────────────────────────────────────────────────

    public String getEmail()         { return email; }
    public String getName()          { return name; }
    public int    getCalorieTarget() { return calorieTarget; }
    public int    getProteinTarget() { return proteinTarget; }
    public int    getCarbsTarget()   { return carbsTarget; }
    public int    getFatTarget()     { return fatTarget; }

    // ── Setters ──────────────────────────────────────────────────

    public void setEmail(String email)              { this.email = email; }
    public void setName(String name)                { this.name = name; }
    public void setCalorieTarget(int calorieTarget) { this.calorieTarget = calorieTarget; }
    public void setProteinTarget(int proteinTarget) { this.proteinTarget = proteinTarget; }
    public void setCarbsTarget(int carbsTarget)     { this.carbsTarget = carbsTarget; }
    public void setFatTarget(int fatTarget)          { this.fatTarget = fatTarget; }
}
