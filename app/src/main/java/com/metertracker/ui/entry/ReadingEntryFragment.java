package com.metertracker.ui.entry;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.chip.Chip;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.metertracker.R;
import com.metertracker.data.entity.MeterReading;
import com.metertracker.databinding.FragmentReadingEntryBinding;
import com.metertracker.ocr.MeterOcrProcessor;
import com.metertracker.ui.camera.CameraActivity;
import com.metertracker.util.DateUtils;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ReadingEntryFragment extends Fragment {

    private FragmentReadingEntryBinding binding;
    private ReadingEntryViewModel viewModel;
    private int pendingCircuit = 1; // 1 or 2, which circuit we're taking photo for
    private MeterOcrProcessor ocrProcessor;
    private ExecutorService executorService;

    private final ActivityResultLauncher<String> cameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isGranted) {
                    launchCamera(pendingCircuit);
                } else {
                    Toast.makeText(requireContext(), R.string.camera_permission_required, Toast.LENGTH_SHORT).show();
                }
            });

    private final ActivityResultLauncher<Intent> cameraLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    handleCameraResult(result.getData());
                }
            });

    // Photo picker for Circuit 1
    private final ActivityResultLauncher<PickVisualMediaRequest> photoPickerCircuit1 =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null) {
                    handleGalleryPhoto(uri, 1);
                }
            });

    // Photo picker for Circuit 2
    private final ActivityResultLauncher<PickVisualMediaRequest> photoPickerCircuit2 =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null) {
                    handleGalleryPhoto(uri, 2);
                }
            });

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentReadingEntryBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(this).get(ReadingEntryViewModel.class);
        ocrProcessor = new MeterOcrProcessor();
        executorService = Executors.newSingleThreadExecutor();

        // Check for arguments
        Bundle args = getArguments();
        if (args != null) {
            long readingId = args.getLong("readingId", -1);
            long date = args.getLong("date", -1);

            if (readingId > 0) {
                viewModel.loadReading(readingId);
            } else if (date > 0) {
                viewModel.loadReadingByDate(date);
            }
        }

        setupUI();
        setupClickListeners();
        observeData();
    }

    private void setupUI() {
        updateDateDisplay(viewModel.getSelectedDate());
    }

    private void setupClickListeners() {
        // Date picker
        binding.editDate.setOnClickListener(v -> showDatePicker());

        // Circuit 1 photo buttons
        binding.btnPhotoCircuit1.setOnClickListener(v -> checkCameraPermissionAndLaunch(1));
        binding.btnGalleryCircuit1.setOnClickListener(v -> {
            photoPickerCircuit1.launch(new PickVisualMediaRequest.Builder()
                    .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                    .build());
        });
        binding.btnRemovePhotoCircuit1.setOnClickListener(v -> {
            viewModel.clearCircuit1Photo();
            binding.cardPhotoCircuit1.setVisibility(View.GONE);
            viewModel.clearOcrResultsCircuit1();
            binding.layoutOcrCircuit1.setVisibility(View.GONE);
        });

        // Circuit 2 photo buttons
        binding.btnPhotoCircuit2.setOnClickListener(v -> checkCameraPermissionAndLaunch(2));
        binding.btnGalleryCircuit2.setOnClickListener(v -> {
            photoPickerCircuit2.launch(new PickVisualMediaRequest.Builder()
                    .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                    .build());
        });
        binding.btnRemovePhotoCircuit2.setOnClickListener(v -> {
            viewModel.clearCircuit2Photo();
            binding.cardPhotoCircuit2.setVisibility(View.GONE);
            viewModel.clearOcrResultsCircuit2();
            binding.layoutOcrCircuit2.setVisibility(View.GONE);
        });

        // Save
        binding.btnSave.setOnClickListener(v -> saveReading());

        // Delete
        binding.btnDelete.setOnClickListener(v -> confirmDelete());
    }

    private void observeData() {
        // Current reading (for edit mode)
        viewModel.getCurrentReading().observe(getViewLifecycleOwner(), reading -> {
            if (reading != null) {
                populateFields(reading);
                binding.textHeader.setText(R.string.edit_reading);
                binding.btnDelete.setVisibility(View.VISIBLE);
            } else {
                binding.textHeader.setText(R.string.new_reading);
                binding.btnDelete.setVisibility(View.GONE);
            }
        });

        // OCR results for Circuit 1
        viewModel.getOcrResultsCircuit1().observe(getViewLifecycleOwner(), results -> {
            if (results != null && !results.isEmpty()) {
                displayOcrResults(results, 1);
            } else {
                binding.layoutOcrCircuit1.setVisibility(View.GONE);
            }
        });

        // OCR results for Circuit 2
        viewModel.getOcrResultsCircuit2().observe(getViewLifecycleOwner(), results -> {
            if (results != null && !results.isEmpty()) {
                displayOcrResults(results, 2);
            } else {
                binding.layoutOcrCircuit2.setVisibility(View.GONE);
            }
        });

        // Save success
        viewModel.getSaveSuccess().observe(getViewLifecycleOwner(), success -> {
            if (success != null && success) {
                Toast.makeText(requireContext(), R.string.reading_saved, Toast.LENGTH_SHORT).show();
                requireActivity().onBackPressed();
            }
        });

        // Delete success
        viewModel.getDeleteSuccess().observe(getViewLifecycleOwner(), success -> {
            if (success != null && success) {
                Toast.makeText(requireContext(), R.string.reading_deleted, Toast.LENGTH_SHORT).show();
                requireActivity().onBackPressed();
            }
        });

        // Error message
        viewModel.getErrorMessage().observe(getViewLifecycleOwner(), message -> {
            if (message != null && !message.isEmpty()) {
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void populateFields(MeterReading reading) {
        updateDateDisplay(reading.getDate());

        binding.editCircuit1.setText(String.format(Locale.getDefault(), "%.2f", reading.getCircuit1Reading()));

        if (reading.getCircuit2Reading() != null) {
            binding.editCircuit2.setText(String.format(Locale.getDefault(), "%.2f", reading.getCircuit2Reading()));
        }

        if (reading.getNotes() != null) {
            binding.editNotes.setText(reading.getNotes());
        }

        // Show usage info if available
        if (reading.getTotalUsage() != null) {
            binding.cardUsageInfo.setVisibility(View.VISIBLE);
            binding.textCalculatedUsage.setText(String.format(Locale.getDefault(), "%.2f kWh", reading.getTotalUsage()));
        } else {
            binding.cardUsageInfo.setVisibility(View.GONE);
        }

        // Show Circuit 1 photo preview
        if (reading.getCircuit1PhotoPath() != null) {
            showPhotoPreview(reading.getCircuit1PhotoPath(), 1);
        }

        // Show Circuit 2 photo preview
        if (reading.getCircuit2PhotoPath() != null) {
            showPhotoPreview(reading.getCircuit2PhotoPath(), 2);
        }
    }

    private void showDatePicker() {
        MaterialDatePicker<Long> datePicker = MaterialDatePicker.Builder.datePicker()
                .setTitleText(R.string.date)
                .setSelection(viewModel.getSelectedDate())
                .build();

        datePicker.addOnPositiveButtonClickListener(selection -> {
            viewModel.setSelectedDate(DateUtils.getStartOfDay(selection));
            updateDateDisplay(viewModel.getSelectedDate());
        });

        datePicker.show(getParentFragmentManager(), "datePicker");
    }

    private void updateDateDisplay(long date) {
        binding.editDate.setText(DateUtils.formatDate(date));
    }

    private void checkCameraPermissionAndLaunch(int circuit) {
        pendingCircuit = circuit;

        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            launchCamera(circuit);
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void launchCamera(int circuit) {
        pendingCircuit = circuit;
        Intent intent = new Intent(requireContext(), CameraActivity.class);
        intent.putExtra(CameraActivity.EXTRA_MODE, CameraActivity.MODE_PHOTO);
        intent.putExtra("circuit", circuit);
        cameraLauncher.launch(intent);
    }

    private void handleCameraResult(Intent data) {
        String photoPath = data.getStringExtra(CameraActivity.RESULT_PHOTO_PATH);
        String[] ocrResults = data.getStringArrayExtra(CameraActivity.RESULT_OCR_VALUES);

        if (photoPath != null) {
            if (pendingCircuit == 1) {
                viewModel.setCircuit1PhotoPath(photoPath);
                showPhotoPreview(photoPath, 1);
            } else {
                viewModel.setCircuit2PhotoPath(photoPath);
                showPhotoPreview(photoPath, 2);
            }
        }

        if (ocrResults != null && ocrResults.length > 0) {
            for (String result : ocrResults) {
                if (pendingCircuit == 1) {
                    viewModel.addOcrResultCircuit1(result);
                } else {
                    viewModel.addOcrResultCircuit2(result);
                }
            }
        }
    }

    private void handleGalleryPhoto(Uri uri, int circuit) {
        executorService.execute(() -> {
            try {
                InputStream inputStream = requireContext().getContentResolver().openInputStream(uri);
                if (inputStream == null) return;

                File photoDir = new File(requireContext().getExternalFilesDir("meter_photos"), "");
                if (!photoDir.exists()) photoDir.mkdirs();

                String filename = "IMG_circuit" + circuit + "_" + System.currentTimeMillis() + ".jpg";
                File photoFile = new File(photoDir, filename);

                FileOutputStream outputStream = new FileOutputStream(photoFile);
                byte[] buffer = new byte[4096];
                int bytesRead;
                while ((bytesRead = inputStream.read(buffer)) != -1) {
                    outputStream.write(buffer, 0, bytesRead);
                }
                inputStream.close();
                outputStream.close();

                String photoPath = photoFile.getAbsolutePath();

                // Run OCR on the image
                Bitmap bitmap = BitmapFactory.decodeFile(photoPath);
                if (bitmap != null) {
                    ocrProcessor.processImage(bitmap, new MeterOcrProcessor.OcrCallback() {
                        @Override
                        public void onSuccess(List<String> detectedValues) {
                            requireActivity().runOnUiThread(() -> {
                                if (circuit == 1) {
                                    viewModel.setCircuit1PhotoPath(photoPath);
                                    showPhotoPreview(photoPath, 1);
                                    viewModel.clearOcrResultsCircuit1();
                                    for (String value : detectedValues) {
                                        viewModel.addOcrResultCircuit1(value);
                                    }
                                } else {
                                    viewModel.setCircuit2PhotoPath(photoPath);
                                    showPhotoPreview(photoPath, 2);
                                    viewModel.clearOcrResultsCircuit2();
                                    for (String value : detectedValues) {
                                        viewModel.addOcrResultCircuit2(value);
                                    }
                                }

                                if (detectedValues.isEmpty()) {
                                    Toast.makeText(requireContext(),
                                            R.string.no_numbers_found, Toast.LENGTH_SHORT).show();
                                }
                            });
                        }

                        @Override
                        public void onFailure(Exception e) {
                            requireActivity().runOnUiThread(() -> {
                                if (circuit == 1) {
                                    viewModel.setCircuit1PhotoPath(photoPath);
                                    showPhotoPreview(photoPath, 1);
                                } else {
                                    viewModel.setCircuit2PhotoPath(photoPath);
                                    showPhotoPreview(photoPath, 2);
                                }
                                Toast.makeText(requireContext(),
                                        "OCR failed, please enter values manually", Toast.LENGTH_SHORT).show();
                            });
                        }
                    });
                }
            } catch (Exception e) {
                requireActivity().runOnUiThread(() -> {
                    Toast.makeText(requireContext(), R.string.error, Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void showPhotoPreview(String photoPath, int circuit) {
        File photoFile = new File(photoPath);
        if (photoFile.exists()) {
            Bitmap bitmap = BitmapFactory.decodeFile(photoPath);
            if (bitmap != null) {
                if (circuit == 1) {
                    binding.imageCircuit1.setImageBitmap(bitmap);
                    binding.cardPhotoCircuit1.setVisibility(View.VISIBLE);
                } else {
                    binding.imageCircuit2.setImageBitmap(bitmap);
                    binding.cardPhotoCircuit2.setVisibility(View.VISIBLE);
                }
            }
        }
    }

    private void displayOcrResults(List<String> results, int circuit) {
        if (circuit == 1) {
            binding.chipGroupOcrCircuit1.removeAllViews();
            for (String value : results) {
                Chip chip = new Chip(requireContext());
                chip.setText(value);
                chip.setCheckable(false);
                chip.setClickable(true);
                chip.setOnClickListener(v -> binding.editCircuit1.setText(value));
                binding.chipGroupOcrCircuit1.addView(chip);
            }
            binding.layoutOcrCircuit1.setVisibility(View.VISIBLE);
        } else {
            binding.chipGroupOcrCircuit2.removeAllViews();
            for (String value : results) {
                Chip chip = new Chip(requireContext());
                chip.setText(value);
                chip.setCheckable(false);
                chip.setClickable(true);
                chip.setOnClickListener(v -> binding.editCircuit2.setText(value));
                binding.chipGroupOcrCircuit2.addView(chip);
            }
            binding.layoutOcrCircuit2.setVisibility(View.VISIBLE);
        }
    }

    private void saveReading() {
        String circuit1Str = binding.editCircuit1.getText().toString().trim();
        String circuit2Str = binding.editCircuit2.getText().toString().trim();
        String notes = binding.editNotes.getText().toString().trim();

        if (circuit1Str.isEmpty()) {
            binding.editCircuit1.setError(getString(R.string.invalid_reading));
            return;
        }

        double circuit1;
        Double circuit2 = null;

        try {
            circuit1 = Double.parseDouble(circuit1Str);
        } catch (NumberFormatException e) {
            binding.editCircuit1.setError(getString(R.string.invalid_reading));
            return;
        }

        if (!circuit2Str.isEmpty()) {
            try {
                circuit2 = Double.parseDouble(circuit2Str);
            } catch (NumberFormatException e) {
                binding.editCircuit2.setError(getString(R.string.invalid_reading));
                return;
            }
        }

        viewModel.saveReading(circuit1, circuit2, notes.isEmpty() ? null : notes);
    }

    private void confirmDelete() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.confirm_delete)
                .setMessage(R.string.confirm_delete_reading)
                .setPositiveButton(R.string.delete, (dialog, which) -> viewModel.deleteReading())
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
        if (executorService != null) {
            executorService.shutdown();
        }
        if (ocrProcessor != null) {
            ocrProcessor.close();
        }
    }
}
