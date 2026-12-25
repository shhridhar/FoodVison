package com.example.foodvison.network;

import android.os.Build;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/**
 * ApiClient.java — Retrofit singleton with automatic server URL resolution.
 *
 * • Android Emulator: automatically uses "http://10.0.2.2:5000/"
 * • Real phone (Wi-Fi / USB adb reverse): automatically uses ServerConfig.BASE_URL,
 *   which Gradle populates with this computer's active LAN IPv4 on every build.
 *
 * Includes a 30s connect/write and 60s read timeout for ML model inference.
 */
public class ApiClient {

    public static final String BASE_URL = resolveBaseUrl();

    // The single Retrofit instance (created lazily)
    private static Retrofit retrofit = null;

    private static String resolveBaseUrl() {
        if (isEmulator()) {
            return "http://10.0.2.2:5000/";
        }
        return ServerConfig.BASE_URL;
    }

    private static boolean isEmulator() {
        return (Build.BRAND.startsWith("generic") && Build.DEVICE.startsWith("generic"))
                || Build.FINGERPRINT.startsWith("generic")
                || Build.FINGERPRINT.startsWith("unknown")
                || Build.HARDWARE.contains("goldfish")
                || Build.HARDWARE.contains("ranchu")
                || Build.MODEL.contains("google_sdk")
                || Build.MODEL.contains("Emulator")
                || Build.MODEL.contains("Android SDK built for x86")
                || Build.MANUFACTURER.contains("Genymotion")
                || Build.PRODUCT.contains("sdk_gphone")
                || Build.PRODUCT.contains("google_sdk")
                || Build.PRODUCT.contains("sdk")
                || Build.PRODUCT.contains("vbox86p")
                || Build.PRODUCT.contains("emulator")
                || Build.PRODUCT.contains("simulator");
    }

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
