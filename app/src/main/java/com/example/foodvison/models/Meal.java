package com.example.foodvison.models;

import java.util.Date;

/**
 * Meal.java — POJO that represents one saved meal document in Firestore.
 */
public class Meal {

    private String id;         // Firestore document ID (for edit/delete)
    private String foodName;   // Display name returned by the API
    private double grams;      // Total or serving weight
    private double calories;   // Total kcal
    private double protein;    // Total protein (g)
    private double carbs;      // Total carbs (g)
    private double fat;        // Total fat (g)
    private int    itemCount;  // Number of items in this meal
    private String itemsJson;  // Optional JSON array of individual items
    private Date   timestamp;  // When the meal was logged

    /** Empty constructor (required by Firestore) */
    public Meal() { }

    public Meal(String foodName, double grams, double calories,
                double protein, double carbs, double fat, Date timestamp) {
        this.foodName  = foodName;
        this.grams     = grams;
        this.calories  = calories;
        this.protein   = protein;
        this.carbs     = carbs;
        this.fat       = fat;
        this.timestamp = timestamp;
        this.itemCount = 1;
    }

    // ── Getters ──────────────────────────────────────────────────

    public String getId()        { return id; }
    public String getFoodName()  { return foodName; }
    public double getGrams()     { return grams; }
    public double getCalories()  { return calories; }
    public double getProtein()   { return protein; }
    public double getCarbs()     { return carbs; }
    public double getFat()       { return fat; }
    public int    getItemCount() { return itemCount; }
    public String getItemsJson() { return itemsJson; }
    public Date   getTimestamp() { return timestamp; }

    // ── Setters ──────────────────────────────────────────────────

    public void setId(String id)               { this.id = id; }
    public void setFoodName(String foodName)   { this.foodName = foodName; }
    public void setGrams(double grams)         { this.grams = grams; }
    public void setCalories(double calories)   { this.calories = calories; }
    public void setProtein(double protein)     { this.protein = protein; }
    public void setCarbs(double carbs)         { this.carbs = carbs; }
    public void setFat(double fat)             { this.fat = fat; }
    public void setItemCount(int itemCount)    { this.itemCount = itemCount; }
    public void setItemsJson(String itemsJson) { this.itemsJson = itemsJson; }
    public void setTimestamp(Date timestamp)   { this.timestamp = timestamp; }
}
