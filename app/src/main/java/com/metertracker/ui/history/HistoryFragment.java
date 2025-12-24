package com.metertracker.ui.history;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.util.Pair;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.datepicker.MaterialDatePicker;
import com.metertracker.MainActivity;
import com.metertracker.data.entity.MeterReading;
import com.metertracker.databinding.FragmentHistoryBinding;
import com.metertracker.util.DateUtils;

import java.util.List;
import java.util.Locale;

public class HistoryFragment extends Fragment {

    private FragmentHistoryBinding binding;
    private HistoryViewModel viewModel;
    private HistoryAdapter adapter;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentHistoryBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(this).get(HistoryViewModel.class);

        setupRecyclerView();
        setupClickListeners();
        observeData();
    }

    private void setupRecyclerView() {
        adapter = new HistoryAdapter(reading -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).navigateToEditReading(reading.getId());
            }
        });

        binding.recyclerHistory.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerHistory.setAdapter(adapter);
    }

    private void setupClickListeners() {
        binding.btnFilter.setOnClickListener(v -> showDateRangePicker());
    }

    private void showDateRangePicker() {
        MaterialDatePicker<Pair<Long, Long>> dateRangePicker = MaterialDatePicker.Builder.dateRangePicker()
                .setTitleText("Select date range")
                .build();

        dateRangePicker.addOnPositiveButtonClickListener(selection -> {
            long startDate = DateUtils.getStartOfDay(selection.first);
            long endDate = DateUtils.getEndOfDay(selection.second);
            viewModel.setDateRange(startDate, endDate);
        });

        dateRangePicker.show(getParentFragmentManager(), "dateRangePicker");
    }

    private void observeData() {
        viewModel.getReadings().observe(getViewLifecycleOwner(), readings -> {
            if (readings != null && !readings.isEmpty()) {
                adapter.submitList(readings);
                binding.recyclerHistory.setVisibility(View.VISIBLE);
                binding.textEmpty.setVisibility(View.GONE);

                updateSummary(readings);
            } else {
                binding.recyclerHistory.setVisibility(View.GONE);
                binding.textEmpty.setVisibility(View.VISIBLE);
                binding.textPeriodTotal.setText("0 kWh");
                binding.textReadingCount.setText("0");
            }
        });
    }

    private void updateSummary(List<MeterReading> readings) {
        double totalUsage = 0;
        int countWithUsage = 0;

        for (MeterReading reading : readings) {
            if (reading.getTotalUsage() != null) {
                totalUsage += reading.getTotalUsage();
                countWithUsage++;
            }
        }

        binding.textPeriodTotal.setText(String.format(Locale.getDefault(), "%.1f kWh", totalUsage));
        binding.textReadingCount.setText(String.valueOf(readings.size()));
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
