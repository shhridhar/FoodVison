package com.example.foodvison.network;

import com.example.foodvison.models.FoodsResponse;
import com.example.foodvison.models.NutritionRequest;
import com.example.foodvison.models.PredictionResponse;

import okhttp3.MultipartBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Multipart;
import retrofit2.http.POST;
import retrofit2.http.Part;
import retrofit2.http.Query;

/**
 * ApiService.java — Retrofit interface for the Flask backend.
 *
 * Defines:
 *   • POST /analyze    — image classification + nutrition
 *   • POST /nutrition  — recalculate nutrition for label + grams
 *   • GET  /foods?q=   — search dishes for manual selection
 */
public interface ApiService {

    /**
     * Send a food photo to the Flask API for classification.
     *
     * @param image the photo file wrapped in a MultipartBody.Part
     * @return a Call wrapping the PredictionResponse
     */
    @Multipart
    @POST("/analyze")
    Call<PredictionResponse> analyzeFood(
            @Part MultipartBody.Part image
    );

    /**
     * Search foods by name for manual confirmation.
     *
     * @param query search text (e.g. "dosa")
     * @return matching foods with default serving nutrients
     */
    @GET("/foods")
    Call<FoodsResponse> searchFoods(
            @Query("q") String query
    );

    /**
     * Recalculate calories and macros for a food label at a specific weight.
     */
    @POST("/nutrition")
    Call<PredictionResponse.FoodItem> calculateNutrition(
            @Body NutritionRequest request
    );
}
