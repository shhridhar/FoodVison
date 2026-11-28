package com.example.foodvison.models;

import java.io.Serializable;

/**
 * FoodResultItem.java — one editable food row on the Result screen.
 *
 * Holds the per-gram nutrient rates (computed from the API response)
 * and the current grams (editable by the user).  Call the getXxx()
 * methods to get the nutrients for the current grams value.
 *
 * Implements Serializable so we can pass a list of these between
 * CaptureActivity and ResultActivity via Intent extras.
 */
public class FoodResultItem implements Serializable {

    // ── Fields ──────────────────────────────────────────────────

    /** Food name returned by the API (e.g. "chicken_curry") */
    public String name;

    /** Confidence score from the classifier (0.0 – 1.0) */
    public double confidence;

    /** Current serving grams – the user can edit this */
    public double grams;

    // Per-gram nutrient rates (fixed – computed once from API data)
    public double caloriesPerGram;
    public double proteinPerGram;
    public double carbsPerGram;
    public double fatPerGram;

    // ── Constructors ────────────────────────────────────────────

    /** Empty constructor */
    public FoodResultItem() { }

    /**
     * Build from the API response values.
     * We store per-gram rates so recalculating for new grams is trivial.
     *
     * @param name       food name from the API
     * @param confidence classifier confidence
     * @param grams      serving weight from the API
     * @param calories   total calories for that serving
     * @param protein    total protein (g) for that serving
     * @param carbs      total carbs (g) for that serving
     * @param fat        total fat (g) for that serving
     */
    public FoodResultItem(String name, double confidence,
                          double grams, double calories,
                          double protein, double carbs, double fat) {
        this.name       = name;
        this.confidence = confidence;
        this.grams      = grams;

        // Compute per-gram rates (guard against division by zero)
        if (grams > 0) {
            this.caloriesPerGram = calories / grams;
            this.proteinPerGram  = protein  / grams;
            this.carbsPerGram    = carbs    / grams;
            this.fatPerGram      = fat      / grams;
        }
    }

    // ── Computed getters (use current grams) ────────────────────

    /** Calories for the current grams value */
    public double getCalories() { return caloriesPerGram * grams; }

    /** Protein (g) for the current grams value */
    public double getProtein()  { return proteinPerGram  * grams; }

    /** Carbs (g) for the current grams value */
    public double getCarbs()    { return carbsPerGram    * grams; }

    /** Fat (g) for the current grams value */
    public double getFat()      { return fatPerGram      * grams; }

    /** Human-readable food name (underscores → spaces) */
    public String getDisplayName() {
        return name != null ? name.replace("_", " ") : "Unknown";
    }
}
