package com.example.foodvison.network;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/**
 * ApiClient.java — Retrofit singleton with configurable base URL.
 *
 * ┌─────────────────────────────────────────────────────────────┐
 * │  CHANGE BASE_URL TO MATCH YOUR FLASK SERVER SETUP:         │
 * │                                                             │
 * │  • Emulator → host PC:   "http://10.0.2.2:5000/"          │
 * │  • Real phone on Wi-Fi:  "http://192.168.x.x:5000/"       │
 * │  • Remote server:        "http://your-server.com:5000/"    │
 * └─────────────────────────────────────────────────────────────┘
 *
 * Includes a 30-second connect/read/write timeout so the app
 * doesn't hang forever if the server is slow or unreachable.
 */
public class ApiClient {

    // ═══════════════════════════════════════════════════════════
    //  CHANGE THIS ONE CONSTANT TO POINT TO YOUR FLASK SERVER
    // ═══════════════════════════════════════════════════════════
    public static final String BASE_URL = "http://192.168.1.109:5000/";

    // The single Retrofit instance (created lazily)
    private static Retrofit retrofit = null;

    /**
     * Returns (or creates) the shared Retrofit instance.
     * Includes a custom OkHttpClient with timeouts.
     */
    public static Retrofit getClient() {
        if (retrofit == null) {
            // Custom OkHttpClient with 30-second timeouts
            OkHttpClient httpClient = new OkHttpClient.Builder()
                    .connectTimeout(30, TimeUnit.SECONDS)  // time to establish connection
                    .readTimeout(60, TimeUnit.SECONDS)     // time to read response (model can be slow)
                    .writeTimeout(30, TimeUnit.SECONDS)    // time to upload the image
                    .build();

            retrofit = new Retrofit.Builder()
                    .baseUrl(BASE_URL)
                    .client(httpClient)
                    .addConverterFactory(GsonConverterFactory.create())
                    .build();
        }
        return retrofit;
    }
}
