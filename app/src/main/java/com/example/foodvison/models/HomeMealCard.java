package com.example.foodvison.models;

/**
 * HomeMealCard.java — summary model for one meal-time card
 * (Breakfast, Lunch, Dinner, Snacks) in the Home carousel.
 */
public class HomeMealCard {

    public final String title;
    public final int    accentColor;
    public final int    calories;
    public final int    itemCount;
    public final String timeLabel;
    public final Meal   latestMeal; // null if nothing logged in this slot

    public HomeMealCard(String title, int accentColor, int calories,
                        int itemCount, String timeLabel, Meal latestMeal) {
        this.title       = title;
        this.accentColor = accentColor;
        this.calories    = calories;
        this.itemCount   = itemCount;
        this.timeLabel   = timeLabel;
        this.latestMeal  = latestMeal;
    }
}
