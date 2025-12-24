package com.metertracker.ui.settings;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.timepicker.MaterialTimePicker;
import com.google.android.material.timepicker.TimeFormat;
import com.metertracker.R;
import com.metertracker.data.entity.MeterReading;
import com.metertracker.data.entity.PowerBillClaim;
import com.metertracker.data.repository.MeterRepository;
import com.metertracker.databinding.FragmentSettingsBinding;
import com.metertracker.notification.ReminderScheduler;
import com.metertracker.util.DateUtils;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

public class SettingsFragment extends Fragment {

    private static final String PREFS_NAME = "meter_tracker_prefs";
    private static final String KEY_REMINDERS_ENABLED = "reminders_enabled";
    private static final String KEY_REMINDER_HOUR = "reminder_hour";
    private static final String KEY_REMINDER_MINUTE = "reminder_minute";

    private FragmentSettingsBinding binding;
    private SharedPreferences prefs;
    private MeterRepository repository;
    private ExecutorService executorService;

    // File pickers
    private final ActivityResultLauncher<String[]> readingsFilePicker =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) {
                    importReadingsFromCsv(uri);
                }
            });

    private final ActivityResultLauncher<String[]> billsFilePicker =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) {
                    importBillsFromCsv(uri);
                }
            });

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentSettingsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        prefs = requireContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        repository = new MeterRepository(requireActivity().getApplication());
        executorService = Executors.newSingleThreadExecutor();

        loadSettings();
        setupClickListeners();
    }

    private void loadSettings() {
        // Load reminder settings
        boolean remindersEnabled = prefs.getBoolean(KEY_REMINDERS_ENABLED, false);
        int reminderHour = prefs.getInt(KEY_REMINDER_HOUR, 19); // Default 7:00 PM
        int reminderMinute = prefs.getInt(KEY_REMINDER_MINUTE, 0);

        binding.switchReminders.setChecked(remindersEnabled);
        updateReminderTimeText(reminderHour, reminderMinute);
        binding.cardReminderTime.setEnabled(remindersEnabled);
        binding.cardReminderTime.setAlpha(remindersEnabled ? 1.0f : 0.5f);

        // Version
        try {
            PackageInfo pInfo = requireContext().getPackageManager()
                    .getPackageInfo(requireContext().getPackageName(), 0);
            binding.textVersion.setText(String.format(getString(R.string.version), pInfo.versionName));
        } catch (PackageManager.NameNotFoundException e) {
            binding.textVersion.setText(String.format(getString(R.string.version), "1.0"));
        }
    }

    private void setupClickListeners() {
        // Reminder switch
        binding.switchReminders.setOnCheckedChangeListener((buttonView, isChecked) -> {
            prefs.edit().putBoolean(KEY_REMINDERS_ENABLED, isChecked).apply();

            binding.cardReminderTime.setEnabled(isChecked);
            binding.cardReminderTime.setAlpha(isChecked ? 1.0f : 0.5f);

            if (isChecked) {
                int hour = prefs.getInt(KEY_REMINDER_HOUR, 19);
                int minute = prefs.getInt(KEY_REMINDER_MINUTE, 0);
                ReminderScheduler.scheduleReminder(requireContext(), hour, minute);
            } else {
                ReminderScheduler.cancelReminder(requireContext());
            }
        });

        // Reminder time picker
        binding.cardReminderTime.setOnClickListener(v -> showTimePicker());

        // Export data
        binding.cardExport.setOnClickListener(v -> showExportOptions());

        // Import readings
        binding.cardImportReadings.setOnClickListener(v -> showImportReadingsHelp());

        // Import bills
        binding.cardImportBills.setOnClickListener(v -> showImportBillsHelp());
    }

    private void showImportReadingsHelp() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.import_readings)
                .setMessage("CSV format required:\nDate,Circuit1,Circuit2,Notes\n\nExample:\nDec 20, 2024,12345.67,6789.01,Optional note\n\nDate formats accepted:\n- MMM dd, yyyy (Dec 20, 2024)\n- yyyy-MM-dd (2024-12-20)\n- MM/dd/yyyy (12/20/2024)")
                .setPositiveButton("Select File", (dialog, which) -> {
                    readingsFilePicker.launch(new String[]{"text/*", "*/*"});
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showImportBillsHelp() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.import_bills)
                .setMessage("CSV format required:\nStart Date,End Date,Claimed kWh,Amount Charged,Notes\n\nExample:\nDec 01, 2024,Dec 31, 2024,450.00,55.80,Optional note\n\nDate formats accepted:\n- MMM dd, yyyy (Dec 20, 2024)\n- yyyy-MM-dd (2024-12-20)\n- MM/dd/yyyy (12/20/2024)")
                .setPositiveButton("Select File", (dialog, which) -> {
                    billsFilePicker.launch(new String[]{"text/*", "*/*"});
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void importReadingsFromCsv(Uri uri) {
        executorService.execute(() -> {
            try {
                InputStream inputStream = requireContext().getContentResolver().openInputStream(uri);
                if (inputStream == null) {
                    showError(R.string.import_error);
                    return;
                }

                BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream));
                String line;
                int importedCount = 0;
                boolean headerSkipped = false;

                while ((line = reader.readLine()) != null) {
                    line = line.trim();

                    // Skip empty lines and section headers
                    if (line.isEmpty() || line.startsWith("===") || line.startsWith("Date,")) {
                        headerSkipped = true;
                        continue;
                    }

                    // Skip if it looks like a bills section
                    if (line.contains("Start Date") || line.contains("Claimed")) {
                        break;
                    }

                    try {
                        MeterReading reading = parseReadingFromCsv(line);
                        if (reading != null) {
                            final int count = importedCount;
                            repository.insertReading(reading, id -> {});
                            importedCount++;
                        }
                    } catch (Exception e) {
                        // Skip invalid lines
                    }
                }

                reader.close();
                inputStream.close();

                final int finalCount = importedCount;
                requireActivity().runOnUiThread(() -> {
                    Toast.makeText(requireContext(),
                            String.format(getString(R.string.import_success), finalCount),
                            Toast.LENGTH_LONG).show();
                });

            } catch (Exception e) {
                showError(R.string.import_error);
            }
        });
    }

    private MeterReading parseReadingFromCsv(String line) {
        String[] parts = parseCsvLine(line);
        if (parts.length < 2) return null;

        MeterReading reading = new MeterReading();

        // Parse date
        long date = parseDate(parts[0].trim());
        if (date == -1) return null;
        reading.setDate(date);

        // Parse Circuit 1 (required)
        try {
            reading.setCircuit1Reading(Double.parseDouble(parts[1].trim()));
        } catch (NumberFormatException e) {
            return null;
        }

        // Parse Circuit 2 (optional)
        if (parts.length > 2 && !parts[2].trim().isEmpty()) {
            try {
                reading.setCircuit2Reading(Double.parseDouble(parts[2].trim()));
            } catch (NumberFormatException e) {
                // Ignore, keep as null
            }
        }

        // Parse Notes (could be at index 3 or 6 depending on format)
        if (parts.length > 6 && !parts[6].trim().isEmpty()) {
            reading.setNotes(parts[6].trim().replace("\"", ""));
        } else if (parts.length > 3 && !parts[3].trim().isEmpty()) {
            // Check if it's not a number (usage values)
            String possibleNote = parts[3].trim();
            try {
                Double.parseDouble(possibleNote);
                // It's a number, check further columns for notes
                if (parts.length > 4 && !parts[parts.length - 1].trim().isEmpty()) {
                    reading.setNotes(parts[parts.length - 1].trim().replace("\"", ""));
                }
            } catch (NumberFormatException e) {
                // It's not a number, treat as note
                reading.setNotes(possibleNote.replace("\"", ""));
            }
        }

        return reading;
    }

    private void importBillsFromCsv(Uri uri) {
        executorService.execute(() -> {
            try {
                InputStream inputStream = requireContext().getContentResolver().openInputStream(uri);
                if (inputStream == null) {
                    showError(R.string.import_error);
                    return;
                }

                BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream));
                String line;
                int importedCount = 0;
                boolean inBillsSection = false;

                while ((line = reader.readLine()) != null) {
                    line = line.trim();

                    // Skip empty lines
                    if (line.isEmpty()) continue;

                    // Check for bills section header
                    if (line.contains("POWER BILLS") || line.contains("Start Date")) {
                        inBillsSection = true;
                        continue;
                    }

                    // Skip readings section
                    if (line.contains("METER READINGS")) {
                        inBillsSection = false;
                        continue;
                    }

                    // Skip other headers
                    if (line.startsWith("===") || line.startsWith("Date,")) {
                        continue;
                    }

                    try {
                        PowerBillClaim bill = parseBillFromCsv(line);
                        if (bill != null) {
                            repository.insertBill(bill, id -> {});
                            importedCount++;
                        }
                    } catch (Exception e) {
                        // Skip invalid lines
                    }
                }

                reader.close();
                inputStream.close();

                final int finalCount = importedCount;
                requireActivity().runOnUiThread(() -> {
                    Toast.makeText(requireContext(),
                            String.format(getString(R.string.import_success), finalCount),
                            Toast.LENGTH_LONG).show();
                });

            } catch (Exception e) {
                showError(R.string.import_error);
            }
        });
    }

    private PowerBillClaim parseBillFromCsv(String line) {
        String[] parts = parseCsvLine(line);
        if (parts.length < 4) return null;

        PowerBillClaim bill = new PowerBillClaim();

        // Parse start date
        long startDate = parseDate(parts[0].trim());
        if (startDate == -1) return null;
        bill.setStartDate(startDate);

        // Parse end date
        long endDate = parseDate(parts[1].trim());
        if (endDate == -1) return null;
        bill.setEndDate(endDate);

        // Parse claimed kWh
        try {
            bill.setClaimedKwh(Double.parseDouble(parts[2].trim()));
        } catch (NumberFormatException e) {
            return null;
        }

        // Parse amount charged
        try {
            bill.setAmountCharged(Double.parseDouble(parts[3].trim()));
        } catch (NumberFormatException e) {
            return null;
        }

        // Parse notes (last column)
        if (parts.length > 4) {
            String lastPart = parts[parts.length - 1].trim();
            if (!lastPart.isEmpty()) {
                try {
                    Double.parseDouble(lastPart);
                    // It's a number, not a note
                } catch (NumberFormatException e) {
                    // It's a note
                    bill.setNotes(lastPart.replace("\"", ""));
                }
            }
        }

        return bill;
    }

    private String[] parseCsvLine(String line) {
        List<String> result = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;

        for (char c : line.toCharArray()) {
            if (c == '"') {
                inQuotes = !inQuotes;
            } else if (c == ',' && !inQuotes) {
                result.add(current.toString());
                current = new StringBuilder();
            } else {
                current.append(c);
            }
        }
        result.add(current.toString());

        return result.toArray(new String[0]);
    }

    private long parseDate(String dateStr) {
        dateStr = dateStr.trim();

        // Try multiple date formats
        String[] formats = {
                "MMM dd, yyyy",
                "MMM d, yyyy",
                "yyyy-MM-dd",
                "MM/dd/yyyy",
                "M/d/yyyy",
                "dd/MM/yyyy",
                "d/M/yyyy"
        };

        for (String format : formats) {
            try {
                SimpleDateFormat sdf = new SimpleDateFormat(format, Locale.US);
                Date date = sdf.parse(dateStr);
                if (date != null) {
                    return DateUtils.getStartOfDay(date.getTime());
                }
            } catch (ParseException e) {
                // Try next format
            }
        }

        return -1;
    }

    private void showError(int messageResId) {
        requireActivity().runOnUiThread(() -> {
            Toast.makeText(requireContext(), messageResId, Toast.LENGTH_SHORT).show();
        });
    }

    private void showTimePicker() {
        int currentHour = prefs.getInt(KEY_REMINDER_HOUR, 19);
        int currentMinute = prefs.getInt(KEY_REMINDER_MINUTE, 0);

        MaterialTimePicker picker = new MaterialTimePicker.Builder()
                .setTimeFormat(TimeFormat.CLOCK_12H)
                .setHour(currentHour)
                .setMinute(currentMinute)
                .setTitleText(R.string.reminder_time)
                .build();

        picker.addOnPositiveButtonClickListener(v -> {
            int hour = picker.getHour();
            int minute = picker.getMinute();

            prefs.edit()
                    .putInt(KEY_REMINDER_HOUR, hour)
                    .putInt(KEY_REMINDER_MINUTE, minute)
                    .apply();

            updateReminderTimeText(hour, minute);

            // Reschedule reminder with new time
            if (prefs.getBoolean(KEY_REMINDERS_ENABLED, false)) {
                ReminderScheduler.scheduleReminder(requireContext(), hour, minute);
            }
        });

        picker.show(getParentFragmentManager(), "timePicker");
    }

    private void updateReminderTimeText(int hour, int minute) {
        String timeStr = DateUtils.formatTime(hour, minute);
        binding.textReminderTime.setText(String.format(getString(R.string.reminder_time_summary), timeStr));
    }

    private void showExportOptions() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.export_options)
                .setItems(new String[]{
                        getString(R.string.save_to_downloads),
                        getString(R.string.share_via)
                }, (dialog, which) -> {
                    if (which == 0) {
                        exportToDownloads();
                    } else {
                        shareData();
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void exportToDownloads() {
        repository.getAllReadingsSync(readings -> {
            repository.getAllBillsSync(bills -> {
                requireActivity().runOnUiThread(() -> {
                    try {
                        File downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                        String timestamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
                        File exportFile = new File(downloadDir, "meter_readings_" + timestamp + ".csv");

                        writeCsvFile(exportFile, readings, bills);

                        Toast.makeText(requireContext(),
                                getString(R.string.data_exported) + ": " + exportFile.getName(),
                                Toast.LENGTH_LONG).show();
                    } catch (IOException e) {
                        Toast.makeText(requireContext(),
                                R.string.error, Toast.LENGTH_SHORT).show();
                    }
                });
            });
        });
    }

    private void shareData() {
        repository.getAllReadingsSync(readings -> {
            repository.getAllBillsSync(bills -> {
                requireActivity().runOnUiThread(() -> {
                    try {
                        // Create file in cache directory for sharing
                        File cacheDir = new File(requireContext().getCacheDir(), "exports");
                        if (!cacheDir.exists()) {
                            cacheDir.mkdirs();
                        }

                        String timestamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
                        File exportFile = new File(cacheDir, "meter_readings_" + timestamp + ".csv");

                        writeCsvFile(exportFile, readings, bills);

                        // Get content URI via FileProvider
                        Uri contentUri = FileProvider.getUriForFile(
                                requireContext(),
                                requireContext().getPackageName() + ".fileprovider",
                                exportFile
                        );

                        // Create share intent
                        Intent shareIntent = new Intent(Intent.ACTION_SEND);
                        shareIntent.setType("text/csv");
                        shareIntent.putExtra(Intent.EXTRA_STREAM, contentUri);
                        shareIntent.putExtra(Intent.EXTRA_SUBJECT, getString(R.string.share_meter_data));
                        shareIntent.putExtra(Intent.EXTRA_TEXT, "Meter Tracker export - " + readings.size() + " readings, " + bills.size() + " bills");
                        shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

                        // Start chooser
                        Intent chooser = Intent.createChooser(shareIntent, getString(R.string.share_via));
                        startActivity(chooser);

                    } catch (IOException e) {
                        Toast.makeText(requireContext(),
                                R.string.error, Toast.LENGTH_SHORT).show();
                    }
                });
            });
        });
    }

    private void writeCsvFile(File file, List<MeterReading> readings, List<PowerBillClaim> bills) throws IOException {
        try (FileWriter writer = new FileWriter(file)) {
            // Write readings header
            writer.write("=== METER READINGS ===\n");
            writer.write("Date,Circuit1,Circuit2,Circuit1 Usage,Circuit2 Usage,Total Usage,Notes\n");

            // Write readings
            for (MeterReading reading : readings) {
                writer.write(String.format(Locale.US, "%s,%.2f,%s,%s,%s,%s,%s\n",
                        DateUtils.formatDate(reading.getDate()),
                        reading.getCircuit1Reading(),
                        reading.getCircuit2Reading() != null ? String.format(Locale.US, "%.2f", reading.getCircuit2Reading()) : "",
                        reading.getCircuit1Usage() != null ? String.format(Locale.US, "%.2f", reading.getCircuit1Usage()) : "",
                        reading.getCircuit2Usage() != null ? String.format(Locale.US, "%.2f", reading.getCircuit2Usage()) : "",
                        reading.getTotalUsage() != null ? String.format(Locale.US, "%.2f", reading.getTotalUsage()) : "",
                        reading.getNotes() != null ? "\"" + reading.getNotes().replace("\"", "\"\"") + "\"" : ""
                ));
            }

            // Write bills header
            writer.write("\n=== POWER BILLS ===\n");
            writer.write("Start Date,End Date,Claimed kWh,Amount Charged,Rate/kWh,Actual kWh,Discrepancy,Notes\n");

            // Write bills
            for (PowerBillClaim bill : bills) {
                writer.write(String.format(Locale.US, "%s,%s,%.2f,%.2f,%s,%s,%s,%s\n",
                        DateUtils.formatDate(bill.getStartDate()),
                        DateUtils.formatDate(bill.getEndDate()),
                        bill.getClaimedKwh(),
                        bill.getAmountCharged(),
                        bill.getRatePerKwh() != null ? String.format(Locale.US, "%.4f", bill.getRatePerKwh()) : "",
                        bill.getActualKwh() != null ? String.format(Locale.US, "%.2f", bill.getActualKwh()) : "",
                        bill.getDiscrepancy() != null ? String.format(Locale.US, "%.2f", bill.getDiscrepancy()) : "",
                        bill.getNotes() != null ? "\"" + bill.getNotes().replace("\"", "\"\"") + "\"" : ""
                ));
            }
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
        if (executorService != null) {
            executorService.shutdown();
        }
    }
}
