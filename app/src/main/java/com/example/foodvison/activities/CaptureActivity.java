package com.example.foodvison.activities;

import android.Manifest;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.util.Log;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.Camera;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.foodvison.R;
import com.example.foodvison.models.FoodResultItem;
import com.example.foodvison.models.PredictionResponse;
import com.example.foodvison.network.ApiClient;
import com.example.foodvison.network.ApiService;
import com.example.foodvison.utils.AnimHelper;
import com.example.foodvison.utils.EdgeToEdge;
import com.google.common.util.concurrent.ListenableFuture;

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
import java.util.concurrent.ExecutionException;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * CaptureActivity — full-screen CameraX scan screen.
 *
 * Flow:
 *   1. Live CameraX PreviewView with floating glass top bar (back, flash),
 *      accent-blue viewfinder brackets, glowing shutter button, and gallery shortcut.
 *   2. On shutter tap or gallery pick: photo shrinks into a rounded glowing frame,
 *      a blue scan line sweeps across it, and rotating micro-copy plays while
 *      POST /analyze uploads in the background.
 *   3. On success -> opens ResultActivity with predictions, candidates, and photo_path.
 */
public class CaptureActivity extends AppCompatActivity {

    private static final String TAG = "CaptureActivity";
    private static final int REQ_CAMERA_PERMISSION = 101;
    private static final int REQUEST_GALLERY_PICK  = 2;

    private static final String[] SCAN_MESSAGES = {
            "Reading the plate...",
            "Counting the carbs...",
            "Checking protein & fats...",
            "Matching nutrition data..."
    };

    // CameraX
    private PreviewView  previewView;
    private ImageCapture imageCapture;
    private Camera       camera;
    private boolean      flashEnabled = false;

    // UI views
    private View        topBar, bottomControls, viewfinderBrackets;
    private View        scanningOverlay, scanFrame, scanLine;
    private ImageView   ivPreview;
    private ImageButton btnFlash, btnShutter, btnGallery;
    private TextView    tvStatus;

    // Animations & micro-copy rotation
    private ObjectAnimator scanLineAnim;
    private final Handler  microCopyHandler = new Handler(Looper.getMainLooper());
    private int            microCopyIndex = 0;

    private String currentPhotoPath;

    private final Runnable microCopyRunnable = new Runnable() {
        @Override
        public void run() {
            microCopyIndex = (microCopyIndex + 1) % SCAN_MESSAGES.length;
            if (tvStatus != null) {
                tvStatus.setText(SCAN_MESSAGES[microCopyIndex]);
            }
            microCopyHandler.postDelayed(this, 1400L);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.configureSystemBars(this);
        setContentView(R.layout.activity_capture);

        bindViews();
        applyInsets();
        setupListeners();
        ensureCameraPermissionAndStart();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopScanAnimation();
    }

    private void bindViews() {
        previewView        = findViewById(R.id.preview_view);
        topBar             = findViewById(R.id.top_bar);
        bottomControls     = findViewById(R.id.bottom_controls);
        viewfinderBrackets = findViewById(R.id.viewfinder_brackets);
        scanningOverlay    = findViewById(R.id.scanning_overlay);
        scanFrame          = findViewById(R.id.scan_frame);
        scanLine           = findViewById(R.id.scan_line);
        ivPreview          = findViewById(R.id.iv_preview);
        btnFlash           = findViewById(R.id.btn_flash);
        btnShutter         = findViewById(R.id.btn_take_photo);
        btnGallery         = findViewById(R.id.btn_gallery);
        tvStatus           = findViewById(R.id.tv_status);
    }

    private void applyInsets() {
        final float dp = getResources().getDisplayMetrics().density;
        ViewCompat.setOnApplyWindowInsetsListener(topBar,
                new androidx.core.view.OnApplyWindowInsetsListener() {
            @NonNull
            @Override
            public WindowInsetsCompat onApplyWindowInsets(@NonNull View v,
                                                          @NonNull WindowInsetsCompat insets) {
                Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                android.view.ViewGroup.MarginLayoutParams lp =
                        (android.view.ViewGroup.MarginLayoutParams) v.getLayoutParams();
                lp.topMargin = bars.top + (int) (12 * dp);
                v.setLayoutParams(lp);
                bottomControls.setPadding(
                        bottomControls.getPaddingLeft(),
                        bottomControls.getPaddingTop(),
                        bottomControls.getPaddingRight(),
                        bars.bottom + (int) (24 * dp));
                return insets;
            }
        });
    }

    private void setupListeners() {
        findViewById(R.id.btn_back).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        btnFlash.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleFlash();
            }
        });

        btnShutter.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                captureWithCameraX();
            }
        });

        btnGallery.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openGallery();
            }
        });
    }

    // ════════════════════════════════════════════════════════════
    //  CAMERAX SETUP & CAPTURE
    // ════════════════════════════════════════════════════════════

    private void ensureCameraPermissionAndStart() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            ActivityCompat.requestPermissions(this,
                    new String[]{ Manifest.permission.CAMERA },
                    REQ_CAMERA_PERMISSION);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_CAMERA_PERMISSION) {
            if (grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startCamera();
            } else {
                Toast.makeText(this,
                        "Camera permission denied — you can still pick from Gallery",
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    private void startCamera() {
        final ListenableFuture<ProcessCameraProvider> future =
                ProcessCameraProvider.getInstance(this);

        future.addListener(new Runnable() {
            @Override
            public void run() {
                try {
                    ProcessCameraProvider provider = future.get();
                    Preview preview = new Preview.Builder().build();
                    preview.setSurfaceProvider(previewView.getSurfaceProvider());

                    imageCapture = new ImageCapture.Builder()
                            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                            .build();

                    CameraSelector selector = CameraSelector.DEFAULT_BACK_CAMERA;
                    provider.unbindAll();
                    camera = provider.bindToLifecycle(
                            CaptureActivity.this, selector, preview, imageCapture);
                } catch (ExecutionException | InterruptedException | IllegalArgumentException e) {
                    Log.e(TAG, "CameraX failed to start", e);
                }
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void toggleFlash() {
        if (camera == null || !camera.getCameraInfo().hasFlashUnit()) {
            Toast.makeText(this, "Flash not available", Toast.LENGTH_SHORT).show();
            return;
        }
        flashEnabled = !flashEnabled;
        camera.getCameraControl().enableTorch(flashEnabled);
        btnFlash.setImageResource(flashEnabled
                ? R.drawable.ic_flash_on_ds
                : R.drawable.ic_flash_off_ds);
    }

    private void captureWithCameraX() {
        if (imageCapture == null) {
            Toast.makeText(this, "Camera not ready — try Gallery", Toast.LENGTH_SHORT).show();
            return;
        }

        File photoFile;
        try {
            photoFile = createImageFile();
        } catch (IOException e) {
            Toast.makeText(this, "Could not create image file", Toast.LENGTH_SHORT).show();
            return;
        }

        btnShutter.setEnabled(false);

        ImageCapture.OutputFileOptions options =
                new ImageCapture.OutputFileOptions.Builder(photoFile).build();

        imageCapture.takePicture(options, ContextCompat.getMainExecutor(this),
                new ImageCapture.OnImageSavedCallback() {
            @Override
            public void onImageSaved(@NonNull ImageCapture.OutputFileResults output) {
                btnShutter.setEnabled(true);
                if (flashEnabled && camera != null) {
                    flashEnabled = false;
                    camera.getCameraControl().enableTorch(false);
                    btnFlash.setImageResource(R.drawable.ic_flash_off_ds);
                }
                startScanAnimationAndAnalyze(currentPhotoPath);
            }

            @Override
            public void onError(@NonNull ImageCaptureException exception) {
                btnShutter.setEnabled(true);
                Toast.makeText(CaptureActivity.this,
                        "Capture failed: " + exception.getMessage(),
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    // ════════════════════════════════════════════════════════════
    //  GALLERY PICKER & FILE HELPERS
    // ════════════════════════════════════════════════════════════

    private void openGallery() {
        Intent galleryIntent = new Intent(Intent.ACTION_PICK,
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        galleryIntent.setType("image/*");
        startActivityForResult(galleryIntent, REQUEST_GALLERY_PICK);
    }

    private File createImageFile() throws IOException {
        String timeStamp = new SimpleDateFormat("yyyyMMdd_HHmmss",
                Locale.getDefault()).format(new Date());
        File storageDir = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
        File image = File.createTempFile("FOOD_" + timeStamp, ".jpg", storageDir);
        currentPhotoPath = image.getAbsolutePath();
        return image;
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK) return;

        if (requestCode == REQUEST_GALLERY_PICK && data != null) {
            Uri selectedUri = data.getData();
            if (selectedUri != null) {
                String copiedPath = copyUriToFile(selectedUri);
                if (copiedPath != null) {
                    currentPhotoPath = copiedPath;
                    startScanAnimationAndAnalyze(currentPhotoPath);
                } else {
                    Toast.makeText(this, "Could not load selected image",
                            Toast.LENGTH_SHORT).show();
                }
            }
        }
    }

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

    // ════════════════════════════════════════════════════════════
    //  SCAN ANIMATION + RETROFIT API CALL
    // ════════════════════════════════════════════════════════════

    private void startScanAnimationAndAnalyze(String path) {
        Bitmap bitmap = BitmapFactory.decodeFile(path);
        if (bitmap == null) {
            Toast.makeText(this, "Could not decode image", Toast.LENGTH_SHORT).show();
            return;
        }

        ivPreview.setImageBitmap(bitmap);
        scanningOverlay.setVisibility(View.VISIBLE);
        viewfinderBrackets.setVisibility(View.GONE);
        bottomControls.setVisibility(View.GONE);

        if (AnimHelper.areAnimationsEnabled(this)) {
            // Shrink photo smoothly into the rounded frame with a soft glow
            scanFrame.setScaleX(1.38f);
            scanFrame.setScaleY(1.38f);
            scanFrame.setAlpha(0.25f);
            scanFrame.animate()
                    .scaleX(1.0f)
                    .scaleY(1.0f)
                    .alpha(1.0f)
                    .setDuration(360L)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();

            // Sweeping blue scan line across the frame
            scanLine.setVisibility(View.VISIBLE);
            float sweepDist = 250f * getResources().getDisplayMetrics().density;
            scanLine.setTranslationY(0f);
            scanLineAnim = ObjectAnimator.ofFloat(scanLine, "translationY", 0f, sweepDist);
            scanLineAnim.setDuration(1200L);
            scanLineAnim.setRepeatMode(ValueAnimator.REVERSE);
            scanLineAnim.setRepeatCount(ValueAnimator.INFINITE);
            scanLineAnim.setInterpolator(new AccelerateDecelerateInterpolator());
            scanLineAnim.start();
        } else {
            scanFrame.setScaleX(1.0f);
            scanFrame.setScaleY(1.0f);
            scanFrame.setAlpha(1.0f);
            scanLine.setVisibility(View.GONE);
        }

        // Rotate micro-copy
        microCopyIndex = 0;
        tvStatus.setText(SCAN_MESSAGES[0]);
        microCopyHandler.removeCallbacks(microCopyRunnable);
        microCopyHandler.postDelayed(microCopyRunnable, 1400L);

        analyzePhoto();
    }

    private void stopScanAnimation() {
        microCopyHandler.removeCallbacks(microCopyRunnable);
        if (scanLineAnim != null) {
            scanLineAnim.cancel();
            scanLineAnim = null;
        }
        if (scanningOverlay != null) {
            scanningOverlay.setVisibility(View.GONE);
        }
        if (viewfinderBrackets != null) {
            viewfinderBrackets.setVisibility(View.VISIBLE);
        }
        if (bottomControls != null) {
            bottomControls.setVisibility(View.VISIBLE);
        }
    }

    private void analyzePhoto() {
        if (currentPhotoPath == null) {
            stopScanAnimation();
            return;
        }

        File photoFile = new File(currentPhotoPath);
        if (!photoFile.exists() || photoFile.length() == 0) {
            stopScanAnimation();
            Toast.makeText(this, "Photo file missing — try again", Toast.LENGTH_SHORT).show();
            return;
        }

        RequestBody requestBody = RequestBody.create(
                MediaType.parse("image/jpeg"), photoFile);
        MultipartBody.Part imagePart = MultipartBody.Part.createFormData(
                "image", photoFile.getName(), requestBody);

        ApiService api = ApiClient.getClient().create(ApiService.class);
        api.analyzeFood(imagePart).enqueue(new Callback<PredictionResponse>() {
            @Override
            public void onResponse(@NonNull Call<PredictionResponse> call,
                                   @NonNull Response<PredictionResponse> response) {
                stopScanAnimation();

                if (!response.isSuccessful() || response.body() == null) {
                    String msg = response.code() == 400
                            ? "Bad request — server could not process the image."
                            : (response.code() == 500
                                ? "Server error — check the Flask terminal."
                                : "Server returned error code " + response.code());
                    Toast.makeText(CaptureActivity.this, msg, Toast.LENGTH_LONG).show();
                    return;
                }

                PredictionResponse body = response.body();
                if (body.error != null) {
                    Toast.makeText(CaptureActivity.this, body.error, Toast.LENGTH_LONG).show();
                    return;
                }

                List<PredictionResponse.FoodItem> items = body.items;
                if (items == null || items.isEmpty()) {
                    Toast.makeText(CaptureActivity.this,
                            "No food prediction was returned", Toast.LENGTH_SHORT).show();
                    return;
                }

                ArrayList<FoodResultItem> resultItems = toResultItems(items);
                ArrayList<FoodResultItem> candidateItems = body.candidates != null
                        ? toResultItems(body.candidates)
                        : new ArrayList<>(resultItems);

                Intent intent = new Intent(CaptureActivity.this, ResultActivity.class);
                intent.putExtra("food_items", resultItems);
                intent.putExtra("candidate_items", candidateItems);
                intent.putExtra("needs_confirmation", body.needsConfirmation);
                intent.putExtra("photo_path", currentPhotoPath);
                startActivity(intent);
            }

            @Override
            public void onFailure(@NonNull Call<PredictionResponse> call,
                                  @NonNull Throwable t) {
                stopScanAnimation();
                Log.e(TAG, "API call failed", t);

                String msg;
                if (t instanceof SocketTimeoutException) {
                    msg = "Request timed out. Is the Flask server running?";
                } else if (t instanceof ConnectException) {
                    msg = "Cannot connect to server at " + ApiClient.BASE_URL;
                } else if (t instanceof UnknownHostException) {
                    msg = "No internet connection. Check Wi-Fi or data.";
                } else {
                    msg = "Network error: " + t.getMessage();
                }
                Toast.makeText(CaptureActivity.this, msg, Toast.LENGTH_LONG).show();
            }
        });
    }

    private ArrayList<FoodResultItem> toResultItems(List<PredictionResponse.FoodItem> items) {
        ArrayList<FoodResultItem> list = new ArrayList<>();
        for (PredictionResponse.FoodItem fi : items) {
            double g  = fi.grams    != null ? fi.grams    : 0;
            double c  = fi.calories != null ? fi.calories : 0;
            double p  = fi.proteinG != null ? fi.proteinG : 0;
            double cb = fi.carbsG   != null ? fi.carbsG   : 0;
            double f  = fi.fatG     != null ? fi.fatG     : 0;
            list.add(new FoodResultItem(fi.name, fi.confidence, g, c, p, cb, f));
        }
        return list;
    }
}
