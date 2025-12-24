package com.metertracker.ui.bills;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.metertracker.R;
import com.metertracker.data.entity.PowerBillClaim;
import com.metertracker.databinding.FragmentBillsBinding;

import java.util.Locale;

public class BillsFragment extends Fragment implements BillEntryDialog.OnBillSavedListener {

    private FragmentBillsBinding binding;
    private BillsViewModel viewModel;
    private BillsAdapter adapter;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentBillsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(this).get(BillsViewModel.class);

        setupRecyclerView();
        setupClickListeners();
        observeData();
    }

    private void setupRecyclerView() {
        adapter = new BillsAdapter(bill -> showBillDialog(bill));

        binding.recyclerBills.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerBills.setAdapter(adapter);
    }

    private void setupClickListeners() {
        binding.fabAddBill.setOnClickListener(v -> showBillDialog(null));
    }

    private void showBillDialog(@Nullable PowerBillClaim bill) {
        BillEntryDialog dialog = BillEntryDialog.newInstance(bill);
        dialog.setListener(this);
        dialog.show(getParentFragmentManager(), "billEntry");
    }

    private void observeData() {
        viewModel.getAllBills().observe(getViewLifecycleOwner(), bills -> {
            if (bills != null && !bills.isEmpty()) {
                adapter.submitList(bills);
                binding.recyclerBills.setVisibility(View.VISIBLE);
                binding.textEmpty.setVisibility(View.GONE);
                binding.cardSummary.setVisibility(View.VISIBLE);
            } else {
                binding.recyclerBills.setVisibility(View.GONE);
                binding.textEmpty.setVisibility(View.VISIBLE);
                binding.cardSummary.setVisibility(View.GONE);
            }
        });

        viewModel.getTotalDiscrepancy().observe(getViewLifecycleOwner(), discrepancy -> {
            if (discrepancy != null) {
                if (discrepancy > 0) {
                    binding.textTotalDiscrepancy.setText(String.format(Locale.getDefault(),
                            "+%.1f kWh overcharged", discrepancy));
                    binding.textTotalDiscrepancy.setTextColor(
                            ContextCompat.getColor(requireContext(), R.color.overcharge));
                } else if (discrepancy < 0) {
                    binding.textTotalDiscrepancy.setText(String.format(Locale.getDefault(),
                            "%.1f kWh undercharged", Math.abs(discrepancy)));
                    binding.textTotalDiscrepancy.setTextColor(
                            ContextCompat.getColor(requireContext(), R.color.undercharge));
                } else {
                    binding.textTotalDiscrepancy.setText("No discrepancy");
                    binding.textTotalDiscrepancy.setTextColor(
                            ContextCompat.getColor(requireContext(), R.color.text_secondary));
                }
            } else {
                binding.textTotalDiscrepancy.setText("No data");
            }
        });

        viewModel.getAverageRate().observe(getViewLifecycleOwner(), rate -> {
            if (rate != null) {
                binding.textAvgRate.setText(String.format(Locale.getDefault(), "$%.4f/kWh", rate));
            } else {
                binding.textAvgRate.setText("--");
            }
        });
    }

    @Override
    public void onBillSaved(PowerBillClaim bill) {
        if (bill.getId() > 0) {
            viewModel.updateBill(bill);
        } else {
            viewModel.insertBill(bill);
        }
        Toast.makeText(requireContext(), R.string.bill_saved, Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onBillDeleted(PowerBillClaim bill) {
        viewModel.deleteBill(bill);
        Toast.makeText(requireContext(), R.string.reading_deleted, Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
