package com.example.foodvison.models;

import com.google.gson.annotations.SerializedName;

import java.util.List;

/**
 * FoodsResponse.java — POJO for GET /foods?q= response.
 *
 * The API returns:
 * {
 *   "foods": [ { "name": "dosa", "grams": 150.0, "calories": 252.0, ... } ]
 * }
 */
public class FoodsResponse {

    @SerializedName("foods")
    public List<PredictionResponse.FoodItem> foods;
}
