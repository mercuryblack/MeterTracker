package com.metertracker.ui.camera;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.video.FileOutputOptions;
import androidx.camera.video.Quality;
import androidx.camera.video.QualitySelector;
import androidx.camera.video.Recorder;
import androidx.camera.video.Recording;
import androidx.camera.video.VideoCapture;
import androidx.camera.video.VideoRecordEvent;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.common.util.concurrent.ListenableFuture;
import com.metertracker.R;
import com.metertracker.databinding.ActivityCameraBinding;
import com.metertracker.ocr.MeterOcrProcessor;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class CameraActivity extends AppCompatActivity {

    private static final String TAG = "CameraActivity";

    public static final String EXTRA_MODE = "mode";
    public static final int MODE_PHOTO = 0;
    public static final int MODE_VIDEO = 1;

    public static final String RESULT_PHOTO_PATH = "photo_path";
    public static final String RESULT_VIDEO_PATH = "video_path";
    public static final String RESULT_OCR_VALUES = "ocr_values";

    private ActivityCameraBinding binding;
    private ExecutorService cameraExecutor;
    private MeterOcrProcessor ocrProcessor;

    private ImageCapture imageCapture;
    private VideoCapture<Recorder> videoCapture;
    private Recording currentRecording;

    private boolean isPhotoMode = true;
    private String capturedPhotoPath;
    private String capturedVideoPath;
    private String[] ocrValues;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityCameraBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        cameraExecutor = Executors.newSingleThreadExecutor();
        ocrProcessor = new MeterOcrProcessor();

        // Get initial mode from intent
        int mode = getIntent().getIntExtra(EXTRA_MODE, MODE_PHOTO);
        isPhotoMode = (mode == MODE_PHOTO);

        setupUI();
        startCamera();
    }

    private void setupUI() {
        // Set initial mode
        if (isPhotoMode) {
            binding.toggleMode.check(R.id.btn_mode_photo);
        } else {
            binding.toggleMode.check(R.id.btn_mode_video);
        }

        // Mode toggle listener
        binding.toggleMode.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked) {
                isPhotoMode = (checkedId == R.id.btn_mode_photo);
                updateCaptureButton();
            }
        });

        // Capture button
        binding.btnCapture.setOnClickListener(v -> {
            if (isPhotoMode) {
                takePhoto();
            } else {
                toggleVideoRecording();
            }
        });

        // Cancel button
        binding.btnCancel.setOnClickListener(v -> {
            setResult(RESULT_CANCELED);
            finish();
        });

        updateCaptureButton();
    }

    private void updateCaptureButton() {
        if (isPhotoMode) {
            binding.btnCapture.setImageResource(R.drawable.ic_camera);
        } else {
            binding.btnCapture.setImageResource(R.drawable.ic_videocam);
        }
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture =
                ProcessCameraProvider.getInstance(this);

        cameraProviderFuture.addListener(() -> {
            try {
                ProcessCameraProvider cameraProvider = cameraProviderFuture.get();

                // Preview
                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(binding.previewView.getSurfaceProvider());

                // Image capture
                imageCapture = new ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                        .build();

                // Video capture
                Recorder recorder = new Recorder.Builder()
                        .setQualitySelector(QualitySelector.from(Quality.HD))
                        .build();
                videoCapture = VideoCapture.withOutput(recorder);

                // Select back camera
                CameraSelector cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA;

                // Unbind all use cases before rebinding
                cameraProvider.unbindAll();

                // Bind use cases to camera
                cameraProvider.bindToLifecycle(
                        this,
                        cameraSelector,
                        preview,
                        imageCapture,
                        videoCapture
                );

            } catch (ExecutionException | InterruptedException e) {
                Log.e(TAG, "Camera initialization failed", e);
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void takePhoto() {
        if (imageCapture == null) return;

        // Create output file
        File photoFile = createMediaFile("IMG", ".jpg");
        if (photoFile == null) {
            Toast.makeText(this, R.string.error, Toast.LENGTH_SHORT).show();
            return;
        }

        ImageCapture.OutputFileOptions outputOptions =
                new ImageCapture.OutputFileOptions.Builder(photoFile).build();

        imageCapture.takePicture(
                outputOptions,
                ContextCompat.getMainExecutor(this),
                new ImageCapture.OnImageSavedCallback() {
                    @Override
                    public void onImageSaved(@NonNull ImageCapture.OutputFileResults output) {
                        capturedPhotoPath = photoFile.getAbsolutePath();
                        processPhotoForOcr(capturedPhotoPath);
                    }

                    @Override
                    public void onError(@NonNull ImageCaptureException exception) {
                        Log.e(TAG, "Photo capture failed", exception);
                        Toast.makeText(CameraActivity.this, R.string.error, Toast.LENGTH_SHORT).show();
                    }
                }
        );
    }

    private void toggleVideoRecording() {
        if (currentRecording != null) {
            // Stop recording
            currentRecording.stop();
            currentRecording = null;
            return;
        }

        // Check audio permission for video recording
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            // Record without audio if permission not granted
        }

        // Create output file
        File videoFile = createMediaFile("VID", ".mp4");
        if (videoFile == null) {
            Toast.makeText(this, R.string.error, Toast.LENGTH_SHORT).show();
            return;
        }

        FileOutputOptions outputOptions = new FileOutputOptions.Builder(videoFile).build();

        currentRecording = videoCapture.getOutput()
                .prepareRecording(this, outputOptions)
                .start(ContextCompat.getMainExecutor(this), videoRecordEvent -> {
                    if (videoRecordEvent instanceof VideoRecordEvent.Start) {
                        // Recording started
                        binding.recordingIndicator.setVisibility(View.VISIBLE);
                        binding.btnCapture.setImageResource(R.drawable.ic_videocam);
                        binding.toggleMode.setEnabled(false);
                    } else if (videoRecordEvent instanceof VideoRecordEvent.Finalize) {
                        // Recording finished
                        binding.recordingIndicator.setVisibility(View.GONE);
                        binding.toggleMode.setEnabled(true);

                        VideoRecordEvent.Finalize finalizeEvent = (VideoRecordEvent.Finalize) videoRecordEvent;
                        if (!finalizeEvent.hasError()) {
                            capturedVideoPath = videoFile.getAbsolutePath();
                            finishWithResult();
                        } else {
                            Log.e(TAG, "Video recording error: " + finalizeEvent.getError());
                            Toast.makeText(this, R.string.error, Toast.LENGTH_SHORT).show();
                        }
                    }
                });
    }

    private void processPhotoForOcr(String photoPath) {
        binding.progressOcr.setVisibility(View.VISIBLE);
        binding.textProcessing.setVisibility(View.VISIBLE);

        cameraExecutor.execute(() -> {
            Bitmap bitmap = BitmapFactory.decodeFile(photoPath);
            if (bitmap != null) {
                ocrProcessor.processImage(bitmap, new MeterOcrProcessor.OcrCallback() {
                    @Override
                    public void onSuccess(List<String> detectedValues) {
                        runOnUiThread(() -> {
                            binding.progressOcr.setVisibility(View.GONE);
                            binding.textProcessing.setVisibility(View.GONE);

                            if (!detectedValues.isEmpty()) {
                                ocrValues = detectedValues.toArray(new String[0]);
                            } else {
                                Toast.makeText(CameraActivity.this,
                                        R.string.no_numbers_found, Toast.LENGTH_SHORT).show();
                            }

                            finishWithResult();
                        });
                    }

                    @Override
                    public void onFailure(Exception e) {
                        Log.e(TAG, "OCR failed", e);
                        runOnUiThread(() -> {
                            binding.progressOcr.setVisibility(View.GONE);
                            binding.textProcessing.setVisibility(View.GONE);
                            finishWithResult();
                        });
                    }
                });
            } else {
                runOnUiThread(() -> {
                    binding.progressOcr.setVisibility(View.GONE);
                    binding.textProcessing.setVisibility(View.GONE);
                    finishWithResult();
                });
            }
        });
    }

    private void finishWithResult() {
        Intent resultIntent = new Intent();

        if (capturedPhotoPath != null) {
            resultIntent.putExtra(RESULT_PHOTO_PATH, capturedPhotoPath);
        }

        if (capturedVideoPath != null) {
            resultIntent.putExtra(RESULT_VIDEO_PATH, capturedVideoPath);
        }

        if (ocrValues != null && ocrValues.length > 0) {
            resultIntent.putExtra(RESULT_OCR_VALUES, ocrValues);
        }

        setResult(RESULT_OK, resultIntent);
        finish();
    }

    private File createMediaFile(String prefix, String suffix) {
        File mediaDir = getExternalFilesDir("meter_photos");
        if (mediaDir == null) {
            mediaDir = getFilesDir();
        }

        if (!mediaDir.exists()) {
            mediaDir.mkdirs();
        }

        String timestamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        return new File(mediaDir, prefix + "_" + timestamp + suffix);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        cameraExecutor.shutdown();
        ocrProcessor.close();
    }
}
