package com.example.foodvison.models;

import java.util.Date;

/**
 * Meal.java — POJO that represents one saved meal.
 *
 * Each Meal maps to a document in the Firestore "meals" collection.
 * Fields: foodName, grams, calories, protein, carbs, fat, timestamp.
 */
public class Meal {

    private String foodName;   // name returned by the Flask API
    private double grams;      // estimated serving weight
    private double calories;   // total kcal for this serving
    private double protein;    // grams of protein
    private double carbs;      // grams of carbohydrates
    private double fat;        // grams of fat
    private Date   timestamp;  // when the meal was logged

    /** Empty constructor (required by Firestore) */
    public Meal() { }

    /** Full constructor */
    public Meal(String foodName, double grams, double calories,
                double protein, double carbs, double fat, Date timestamp) {
        this.foodName  = foodName;
        this.grams     = grams;
        this.calories  = calories;
        this.protein   = protein;
        this.carbs     = carbs;
        this.fat       = fat;
        this.timestamp = timestamp;
    }

    // ── Getters ──────────────────────────────────────────────────

    public String getFoodName()  { return foodName; }
    public double getGrams()     { return grams; }
    public double getCalories()  { return calories; }
    public double getProtein()   { return protein; }
    public double getCarbs()     { return carbs; }
    public double getFat()       { return fat; }
    public Date   getTimestamp() { return timestamp; }

    // ── Setters ──────────────────────────────────────────────────

    public void setFoodName(String foodName)   { this.foodName = foodName; }
    public void setGrams(double grams)         { this.grams = grams; }
    public void setCalories(double calories)   { this.calories = calories; }
    public void setProtein(double protein)     { this.protein = protein; }
    public void setCarbs(double carbs)         { this.carbs = carbs; }
    public void setFat(double fat)             { this.fat = fat; }
    public void setTimestamp(Date timestamp)    { this.timestamp = timestamp; }
}
