package com.example.foodvison.models;

import com.google.gson.annotations.SerializedName;

/**
 * NutritionRequest.java — Request body for POST /nutrition.
 */
public class NutritionRequest {

    @SerializedName("label")
    public String label;

    @SerializedName("grams")
    public double grams;

    public NutritionRequest(String label, double grams) {
        this.label = label;
        this.grams = grams;
    }
}
