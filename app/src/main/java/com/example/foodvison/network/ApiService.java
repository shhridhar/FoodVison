package com.example.foodvison.network;

import com.example.foodvison.models.PredictionResponse;

import okhttp3.MultipartBody;
import retrofit2.Call;
import retrofit2.http.Multipart;
import retrofit2.http.POST;
import retrofit2.http.Part;

/**
 * ApiService.java — Retrofit interface for the Flask backend.
 *
 * Defines the POST /analyze endpoint that accepts an image file
 * as multipart/form-data and returns a PredictionResponse JSON.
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
}
