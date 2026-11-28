package com.example.foodvison.activities;

import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Log;
import android.view.View;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;

import com.example.foodvison.R;
import com.example.foodvison.models.FoodResultItem;
import com.example.foodvison.models.PredictionResponse;
import com.example.foodvison.network.ApiClient;
import com.example.foodvison.network.ApiService;
import com.example.foodvison.utils.EdgeToEdge;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * CaptureActivity.java — camera + gallery screen.
 *
 * Flow:
 *   1. User taps "Camera" → system camera opens via ACTION_IMAGE_CAPTURE.
 *      OR user taps "Gallery" → system picker opens via ACTION_PICK.
 *   2. The chosen/captured photo is displayed in the ImageView preview.
 *   3. User taps "Analyze Food" → a loading spinner appears, the photo
 *      is sent to the Flask API via Retrofit (POST /analyze).
 *   4. On success → opens ResultActivity with the top prediction data.
 *   5. On failure → shows a clear error message (no internet, server
 *      down, timeout, etc.).
 *
 * Navigation:
 *   Toolbar back → finish()
 *   Analyze success → ResultActivity
 */
public class CaptureActivity extends AppCompatActivity {

    private static final String TAG = "CaptureActivity";

    // Request codes for startActivityForResult
    private static final int REQUEST_IMAGE_CAPTURE = 1;
    private static final int REQUEST_GALLERY_PICK  = 2;

    // Views
    private ImageView      ivPreview;
    private MaterialButton btnCamera, btnGallery, btnAnalyze;
    private ProgressBar    progressLoading;
    private TextView       tvStatus;

    // Path to the photo file that will be sent to the API
    private String currentPhotoPath;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_capture);

        // ── Edge-to-edge ────────────────────────────────────────
        EdgeToEdge.apply(this, findViewById(android.R.id.content));

        // ── Toolbar with back arrow ─────────────────────────────
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        // ── Bind views ──────────────────────────────────────────
        ivPreview       = findViewById(R.id.iv_preview);
        btnCamera       = findViewById(R.id.btn_take_photo);
        btnGallery      = findViewById(R.id.btn_gallery);
        btnAnalyze      = findViewById(R.id.btn_analyze);
        progressLoading = findViewById(R.id.progress_loading);
        tvStatus        = findViewById(R.id.tv_status);

        // Analyze starts disabled – enabled after a photo is chosen
        btnAnalyze.setEnabled(false);

        // ── Camera button ───────────────────────────────────────
        btnCamera.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openCamera();
            }
        });

        // ── Gallery button ──────────────────────────────────────
        btnGallery.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openGallery();
            }
        });

        // ── Analyze button ──────────────────────────────────────
        btnAnalyze.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                analyzePhoto();
            }
        });
    }

    // ════════════════════════════════════════════════════════════
    //  IMAGE SOURCES
    // ════════════════════════════════════════════════════════════

    /**
     * Opens the system camera to take a new photo.
     * The photo is saved to a temp file via FileProvider.
     */
    private void openCamera() {
        Intent cameraIntent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);

        // Make sure a camera app exists on this device
        if (cameraIntent.resolveActivity(getPackageManager()) == null) {
            Toast.makeText(this,
                    "No camera app found on this device",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        // Create a temp file to store the full-size image
        File photoFile;
        try {
            photoFile = createImageFile();
        } catch (IOException e) {
            Toast.makeText(this,
                    "Could not create image file",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        // Get a content URI via FileProvider so the camera can write to it
        Uri photoUri = FileProvider.getUriForFile(
                this,
                getApplicationContext().getPackageName() + ".fileprovider",
                photoFile);
        cameraIntent.putExtra(MediaStore.EXTRA_OUTPUT, photoUri);
        startActivityForResult(cameraIntent, REQUEST_IMAGE_CAPTURE);
    }

    /**
     * Opens the system gallery/file picker to choose an existing photo.
     */
    private void openGallery() {
        Intent galleryIntent = new Intent(Intent.ACTION_PICK,
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        galleryIntent.setType("image/*");
        startActivityForResult(galleryIntent, REQUEST_GALLERY_PICK);
    }

    /**
     * Creates a uniquely-named temp file in the app's pictures directory.
     */
    private File createImageFile() throws IOException {
        String timeStamp = new SimpleDateFormat("yyyyMMdd_HHmmss",
                Locale.getDefault()).format(new Date());
        String fileName = "FOOD_" + timeStamp;
        File storageDir = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
        File image = File.createTempFile(fileName, ".jpg", storageDir);
        currentPhotoPath = image.getAbsolutePath();
        return image;
    }

    // ════════════════════════════════════════════════════════════
    //  ACTIVITY RESULT — handles both camera and gallery
    // ════════════════════════════════════════════════════════════

    @Override
    protected void onActivityResult(int requestCode, int resultCode,
                                    Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (resultCode != RESULT_OK) return;

        if (requestCode == REQUEST_IMAGE_CAPTURE) {
            // Camera: the photo was written to currentPhotoPath by the camera app
            showPreview(currentPhotoPath);

        } else if (requestCode == REQUEST_GALLERY_PICK && data != null) {
            // Gallery: copy the selected image to our app's private storage
            // (so we have a stable file path for Retrofit)
            Uri selectedUri = data.getData();
            if (selectedUri != null) {
                String copiedPath = copyUriToFile(selectedUri);
                if (copiedPath != null) {
                    currentPhotoPath = copiedPath;
                    showPreview(currentPhotoPath);
                } else {
                    Toast.makeText(this,
                            "Could not load the selected image",
                            Toast.LENGTH_SHORT).show();
                }
            }
        }
    }

    /**
     * Copies a content:// URI to a temp file so Retrofit can read it.
     * Returns the file path, or null on error.
     */
    private String copyUriToFile(Uri uri) {
        try {
            InputStream inputStream = getContentResolver().openInputStream(uri);
            if (inputStream == null) return null;

            File destFile = createImageFile();
            OutputStream outputStream = new FileOutputStream(destFile);

            byte[] buffer = new byte[4096];
            int bytesRead;
            while ((bytesRead = inputStream.read(buffer)) != -1) {
                outputStream.write(buffer, 0, bytesRead);
            }

            inputStream.close();
            outputStream.close();
            return destFile.getAbsolutePath();

        } catch (IOException e) {
            Log.e(TAG, "Failed to copy gallery image", e);
            return null;
        }
    }

    /**
     * Decodes the photo at the given path and shows it in the ImageView.
     * Enables the Analyze button only if decoding succeeds.
     */
    private void showPreview(String path) {
        if (path == null) return;

        Bitmap bitmap = BitmapFactory.decodeFile(path);
        if (bitmap != null) {
            ivPreview.setImageBitmap(bitmap);
            btnAnalyze.setEnabled(true);
        } else {
            Toast.makeText(this,
                    "Could not decode the image — try again",
                    Toast.LENGTH_SHORT).show();
        }
    }

    // ════════════════════════════════════════════════════════════
    //  RETROFIT API CALL
    // ════════════════════════════════════════════════════════════

    /**
     * Sends the captured/picked photo to the Flask API and navigates
     * to ResultActivity with the top prediction.
     *
     * Shows a loading spinner during the call and detailed error
     * messages on failure (no internet, server down, timeout, etc.).
     */
    private void analyzePhoto() {
        if (currentPhotoPath == null) {
            Toast.makeText(this, "No photo to analyze",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        // Verify the file actually exists before sending
        File photoFile = new File(currentPhotoPath);
        if (!photoFile.exists() || photoFile.length() == 0) {
            Toast.makeText(this,
                    "Photo file is missing or empty — take another photo",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        // ── Show loading state ──────────────────────────────────
        setLoadingState(true);

        // ── Prepare the image file as multipart/form-data ───────
        RequestBody requestBody = RequestBody.create(
                MediaType.parse("image/jpeg"), photoFile);
        MultipartBody.Part imagePart = MultipartBody.Part.createFormData(
                "image", photoFile.getName(), requestBody);

        // ── Create the Retrofit service and make the call ───────
        ApiService api = ApiClient.getClient().create(ApiService.class);
        Call<PredictionResponse> call = api.analyzeFood(imagePart);

        call.enqueue(new Callback<PredictionResponse>() {
            @Override
            public void onResponse(@NonNull Call<PredictionResponse> call,
                                   @NonNull Response<PredictionResponse> response) {
                // ── Hide loading ────────────────────────────────
                setLoadingState(false);

                // ── Check HTTP-level errors ─────────────────────
                if (!response.isSuccessful() || response.body() == null) {
                    String msg;
                    if (response.code() == 400) {
                        msg = "Bad request — the server could not process the image.";
                    } else if (response.code() == 500) {
                        msg = "Server error — the Flask backend crashed. Check the terminal.";
                    } else {
                        msg = "Server returned error code " + response.code();
                    }
                    Toast.makeText(CaptureActivity.this, msg,
                            Toast.LENGTH_LONG).show();
                    return;
                }

                PredictionResponse body = response.body();

                // ── Check API-level error field ─────────────────
                if (body.error != null) {
                    Toast.makeText(CaptureActivity.this,
                            "API error: " + body.error,
                            Toast.LENGTH_LONG).show();
                    return;
                }

                // ── Convert ALL API items to FoodResultItems ────
                List<PredictionResponse.FoodItem> items = body.items;
                if (items == null || items.isEmpty()) {
                    Toast.makeText(CaptureActivity.this,
                            "No food prediction was returned",
                            Toast.LENGTH_SHORT).show();
                    return;
                }

                ArrayList<FoodResultItem> resultItems = new ArrayList<>();
                for (PredictionResponse.FoodItem fi : items) {
                    double g = fi.grams    != null ? fi.grams    : 0;
                    double c = fi.calories != null ? fi.calories : 0;
                    double p = fi.proteinG != null ? fi.proteinG : 0;
                    double cb = fi.carbsG  != null ? fi.carbsG   : 0;
                    double f = fi.fatG     != null ? fi.fatG     : 0;

                    resultItems.add(new FoodResultItem(
                            fi.name, fi.confidence, g, c, p, cb, f));
                }

                // ── Navigate to ResultActivity with all items ────
                Intent intent = new Intent(CaptureActivity.this,
                                           ResultActivity.class);
                intent.putExtra("food_items", resultItems);
                startActivity(intent);
            }

            @Override
            public void onFailure(@NonNull Call<PredictionResponse> call,
                                  @NonNull Throwable t) {
                // ── Hide loading ────────────────────────────────
                setLoadingState(false);

                Log.e(TAG, "API call failed", t);

                // ── Show a human-readable error message ─────────
                String msg;
                if (t instanceof SocketTimeoutException) {
                    msg = "Request timed out. Is the Flask server running?";
                } else if (t instanceof ConnectException) {
                    msg = "Cannot connect to server at "
                            + ApiClient.BASE_URL
                            + "\n\nMake sure:\n"
                            + "• Flask server is running (python app.py)\n"
                            + "• Emulator uses 10.0.2.2 for localhost";
                } else if (t instanceof UnknownHostException) {
                    msg = "No internet connection. Check Wi-Fi or data.";
                } else {
                    msg = "Network error: " + t.getMessage();
                }

                Toast.makeText(CaptureActivity.this, msg,
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    // ════════════════════════════════════════════════════════════
    //  UI HELPERS
    // ════════════════════════════════════════════════════════════

    /**
     * Toggles the loading spinner, status text, and button states.
     *
     * @param loading true = show spinner + disable buttons;
     *                false = hide spinner + re-enable buttons.
     */
    private void setLoadingState(boolean loading) {
        if (loading) {
            progressLoading.setVisibility(View.VISIBLE);
            tvStatus.setVisibility(View.VISIBLE);
            tvStatus.setText("Analyzing your food…");
            btnAnalyze.setEnabled(false);
            btnCamera.setEnabled(false);
            btnGallery.setEnabled(false);
        } else {
            progressLoading.setVisibility(View.GONE);
            tvStatus.setVisibility(View.GONE);
            btnAnalyze.setEnabled(true);
            btnCamera.setEnabled(true);
            btnGallery.setEnabled(true);
        }
    }
}
