package com.metertracker.ui.bills;

import android.app.Dialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;

import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.metertracker.R;
import com.metertracker.data.entity.PowerBillClaim;
import com.metertracker.databinding.DialogBillEntryBinding;
import com.metertracker.util.DateUtils;

import java.util.Locale;

public class BillEntryDialog extends DialogFragment {

    private DialogBillEntryBinding binding;
    private PowerBillClaim existingBill;
    private long startDate = -1;
    private long endDate = -1;

    private OnBillSavedListener listener;

    public interface OnBillSavedListener {
        void onBillSaved(PowerBillClaim bill);
        void onBillDeleted(PowerBillClaim bill);
    }

    public static BillEntryDialog newInstance(@Nullable PowerBillClaim bill) {
        BillEntryDialog dialog = new BillEntryDialog();
        dialog.existingBill = bill;
        return dialog;
    }

    public void setListener(OnBillSavedListener listener) {
        this.listener = listener;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        binding = DialogBillEntryBinding.inflate(LayoutInflater.from(requireContext()));

        setupDatePickers();
        populateFields();

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(existingBill != null ? R.string.edit_bill : R.string.add_bill)
                .setView(binding.getRoot())
                .setPositiveButton(R.string.save, null) // Set null to override default dismiss
                .setNegativeButton(R.string.cancel, null);

        if (existingBill != null) {
            builder.setNeutralButton(R.string.delete, (dialog, which) -> {
                if (listener != null) {
                    listener.onBillDeleted(existingBill);
                }
            });
        }

        Dialog dialog = builder.create();

        // Override positive button to validate before dismiss
        dialog.setOnShowListener(dialogInterface -> {
            ((androidx.appcompat.app.AlertDialog) dialog)
                    .getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE)
                    .setOnClickListener(v -> {
                        if (validateAndSave()) {
                            dialog.dismiss();
                        }
                    });
        });

        return dialog;
    }

    private void setupDatePickers() {
        binding.editStartDate.setOnClickListener(v -> {
            MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                    .setTitleText(R.string.start_date)
                    .setSelection(startDate > 0 ? startDate : System.currentTimeMillis())
                    .build();

            picker.addOnPositiveButtonClickListener(selection -> {
                startDate = DateUtils.getStartOfDay(selection);
                binding.editStartDate.setText(DateUtils.formatDate(startDate));
            });

            picker.show(getParentFragmentManager(), "startDate");
        });

        binding.editEndDate.setOnClickListener(v -> {
            MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                    .setTitleText(R.string.end_date)
                    .setSelection(endDate > 0 ? endDate : System.currentTimeMillis())
                    .build();

            picker.addOnPositiveButtonClickListener(selection -> {
                endDate = DateUtils.getEndOfDay(selection);
                binding.editEndDate.setText(DateUtils.formatDate(endDate));
            });

            picker.show(getParentFragmentManager(), "endDate");
        });
    }

    private void populateFields() {
        if (existingBill != null) {
            startDate = existingBill.getStartDate();
            endDate = existingBill.getEndDate();

            binding.editStartDate.setText(DateUtils.formatDate(startDate));
            binding.editEndDate.setText(DateUtils.formatDate(endDate));
            binding.editClaimedKwh.setText(String.format(Locale.getDefault(), "%.2f", existingBill.getClaimedKwh()));
            binding.editAmount.setText(String.format(Locale.getDefault(), "%.2f", existingBill.getAmountCharged()));

            if (existingBill.getNotes() != null) {
                binding.editNotes.setText(existingBill.getNotes());
            }
        }
    }

    private boolean validateAndSave() {
        // Validate dates
        if (startDate <= 0) {
            Toast.makeText(requireContext(), "Please select a start date", Toast.LENGTH_SHORT).show();
            return false;
        }

        if (endDate <= 0) {
            Toast.makeText(requireContext(), "Please select an end date", Toast.LENGTH_SHORT).show();
            return false;
        }

        if (endDate < startDate) {
            Toast.makeText(requireContext(), "End date must be after start date", Toast.LENGTH_SHORT).show();
            return false;
        }

        // Validate claimed kWh
        String claimedStr = binding.editClaimedKwh.getText().toString().trim();
        if (claimedStr.isEmpty()) {
            binding.editClaimedKwh.setError("Required");
            return false;
        }

        double claimedKwh;
        try {
            claimedKwh = Double.parseDouble(claimedStr);
        } catch (NumberFormatException e) {
            binding.editClaimedKwh.setError("Invalid number");
            return false;
        }

        // Validate amount
        String amountStr = binding.editAmount.getText().toString().trim();
        if (amountStr.isEmpty()) {
            binding.editAmount.setError("Required");
            return false;
        }

        double amount;
        try {
            amount = Double.parseDouble(amountStr);
        } catch (NumberFormatException e) {
            binding.editAmount.setError("Invalid number");
            return false;
        }

        // Create or update bill
        PowerBillClaim bill = existingBill != null ? existingBill : new PowerBillClaim();
        bill.setStartDate(startDate);
        bill.setEndDate(endDate);
        bill.setClaimedKwh(claimedKwh);
        bill.setAmountCharged(amount);

        String notes = binding.editNotes.getText().toString().trim();
        bill.setNotes(notes.isEmpty() ? null : notes);

        if (listener != null) {
            listener.onBillSaved(bill);
        }

        return true;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
