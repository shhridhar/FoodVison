package com.example.foodvison.models;

import com.google.gson.annotations.SerializedName;

import java.util.List;

/**
 * PredictionResponse.java — POJO that maps the Flask API JSON response.
 *
 * The API returns:
 * {
 *   "items": [
 *     {
 *       "name": "chicken_curry",
 *       "confidence": 0.82,
 *       "grams": 250.0,
 *       "calories": 325.0,
 *       "protein_g": 25.0,
 *       "carbs_g": 17.5,
 *       "fat_g": 17.5
 *     },
 *     ...
 *   ]
 * }
 *
 * We only use the first (highest-confidence) item.
 */
public class PredictionResponse {

    // The list of predicted food items
    @SerializedName("items")
    public List<FoodItem> items;

    // Top-3 candidates returned for tappable confirmation chips
    @SerializedName("candidates")
    public List<FoodItem> candidates;

    // True when the top prediction confidence is below threshold (default 0.5)
    @SerializedName("needs_confirmation")
    public boolean needsConfirmation;

    // Optional error message (non-null when the API returns an error)
    @SerializedName("error")
    public String error;

    /**
     * Inner class representing a single food item from the API.
     */
    public static class FoodItem {

        @SerializedName("name")
        public String name;

        @SerializedName("confidence")
        public double confidence;

        @SerializedName("grams")
        public Double grams;          // nullable – null if not in CSV

        @SerializedName("calories")
        public Double calories;       // nullable

        @SerializedName("protein_g")
        public Double proteinG;       // nullable

        @SerializedName("carbs_g")
        public Double carbsG;         // nullable

        @SerializedName("fat_g")
        public Double fatG;           // nullable
    }
}
