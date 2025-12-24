package com.metertracker.ui.home;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.github.mikephil.charting.charts.BarChart;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.components.YAxis;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.metertracker.MainActivity;
import com.metertracker.R;
import com.metertracker.data.entity.MeterReading;
import com.metertracker.databinding.FragmentHomeBinding;
import com.metertracker.ui.history.HistoryAdapter;
import com.metertracker.util.DateUtils;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class HomeFragment extends Fragment {

    private FragmentHomeBinding binding;
    private HomeViewModel viewModel;
    private HistoryAdapter adapter;
    private boolean showingWeekChart = true;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentHomeBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(this).get(HomeViewModel.class);

        setupChart();
        setupRecyclerView();
        setupClickListeners();
        observeData();
    }

    private void setupChart() {
        BarChart chart = binding.chartUsage;

        // Basic chart setup
        chart.getDescription().setEnabled(false);
        chart.setDrawGridBackground(false);
        chart.setDrawBarShadow(false);
        chart.setHighlightFullBarEnabled(false);
        chart.setDrawValueAboveBar(true);
        chart.setPinchZoom(false);
        chart.setDoubleTapToZoomEnabled(false);
        chart.setScaleEnabled(false);
        chart.getLegend().setEnabled(false);

        // X-axis setup
        XAxis xAxis = chart.getXAxis();
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
        xAxis.setDrawGridLines(false);
        xAxis.setGranularity(1f);
        xAxis.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary));

        // Y-axis setup
        YAxis leftAxis = chart.getAxisLeft();
        leftAxis.setAxisMinimum(0f);
        leftAxis.setDrawGridLines(true);
        leftAxis.setGridColor(ContextCompat.getColor(requireContext(), R.color.divider));
        leftAxis.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary));

        chart.getAxisRight().setEnabled(false);

        // Chip group listener for switching between week/month
        binding.chipGroupPeriod.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.contains(R.id.chip_week)) {
                showingWeekChart = true;
                updateChartWithData(viewModel.getChartDataWeek().getValue());
            } else if (checkedIds.contains(R.id.chip_month)) {
                showingWeekChart = false;
                updateChartWithData(viewModel.getChartDataMonth().getValue());
            }
        });
    }

    private void updateChartWithData(List<MeterReading> readings) {
        BarChart chart = binding.chartUsage;

        if (readings == null || readings.isEmpty()) {
            chart.setVisibility(View.GONE);
            binding.textNoChartData.setVisibility(View.VISIBLE);
            return;
        }

        chart.setVisibility(View.VISIBLE);
        binding.textNoChartData.setVisibility(View.GONE);

        List<BarEntry> entries = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        SimpleDateFormat dateFormat = showingWeekChart ?
                new SimpleDateFormat("EEE", Locale.getDefault()) :
                new SimpleDateFormat("MM/dd", Locale.getDefault());

        for (int i = 0; i < readings.size(); i++) {
            MeterReading reading = readings.get(i);
            float usage = reading.getTotalUsage() != null ? reading.getTotalUsage().floatValue() : 0f;
            entries.add(new BarEntry(i, usage));
            labels.add(dateFormat.format(new Date(reading.getDate())));
        }

        BarDataSet dataSet = new BarDataSet(entries, "Usage (kWh)");
        dataSet.setColor(ContextCompat.getColor(requireContext(), R.color.primary));
        dataSet.setValueTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary));
        dataSet.setValueTextSize(10f);

        BarData barData = new BarData(dataSet);
        barData.setBarWidth(0.7f);

        chart.getXAxis().setValueFormatter(new IndexAxisValueFormatter(labels));
        chart.getXAxis().setLabelCount(labels.size());
        chart.setData(barData);
        chart.invalidate();
        chart.animateY(500);
    }

    @Override
    public void onResume() {
        super.onResume();
        viewModel.loadData();
    }

    private void setupRecyclerView() {
        adapter = new HistoryAdapter(reading -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).navigateToEditReading(reading.getId());
            }
        });

        binding.recyclerRecent.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerRecent.setAdapter(adapter);
    }

    private void setupClickListeners() {
        binding.btnLogReading.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).navigateToEntry(DateUtils.getTodayStart());
            }
        });

        binding.cardToday.setOnClickListener(v -> {
            MeterReading today = viewModel.getTodayReading().getValue();
            if (today != null && getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).navigateToEditReading(today.getId());
            }
        });
    }

    private void observeData() {
        // Today's reading
        viewModel.getTodayReading().observe(getViewLifecycleOwner(), reading -> {
            if (reading != null) {
                binding.layoutTodayReading.setVisibility(View.VISIBLE);
                binding.textNoReading.setVisibility(View.GONE);
                binding.btnLogReading.setText(R.string.edit_reading);

                binding.textTodayCircuit1.setText(String.format(Locale.getDefault(),
                        "Circuit 1: %.2f kW", reading.getCircuit1Reading()));

                if (reading.getCircuit2Reading() != null) {
                    binding.textTodayCircuit2.setVisibility(View.VISIBLE);
                    binding.textTodayCircuit2.setText(String.format(Locale.getDefault(),
                            "Circuit 2: %.2f kW", reading.getCircuit2Reading()));
                } else {
                    binding.textTodayCircuit2.setVisibility(View.GONE);
                }

                if (reading.getTotalUsage() != null) {
                    binding.textTodayUsage.setVisibility(View.VISIBLE);
                    binding.textTodayUsage.setText(String.format(Locale.getDefault(),
                            "Today's usage: %.2f kWh", reading.getTotalUsage()));
                } else {
                    binding.textTodayUsage.setVisibility(View.GONE);
                }

                // Load thumbnail if available (prefer circuit 1 photo)
                String photoPath = reading.getCircuit1PhotoPath() != null ?
                        reading.getCircuit1PhotoPath() : reading.getCircuit2PhotoPath();
                if (photoPath != null) {
                    File photoFile = new File(photoPath);
                    if (photoFile.exists()) {
                        Bitmap bitmap = BitmapFactory.decodeFile(photoFile.getAbsolutePath());
                        if (bitmap != null) {
                            binding.imageTodayPhoto.setVisibility(View.VISIBLE);
                            binding.imageTodayPhoto.setImageBitmap(bitmap);
                        }
                    }
                } else {
                    binding.imageTodayPhoto.setVisibility(View.GONE);
                }

            } else {
                binding.layoutTodayReading.setVisibility(View.GONE);
                binding.textNoReading.setVisibility(View.VISIBLE);
                binding.btnLogReading.setText(R.string.log_reading_now);
            }
        });

        // Weekly usage
        viewModel.getWeeklyUsage().observe(getViewLifecycleOwner(), usage -> {
            binding.textWeeklyUsage.setText(String.format(Locale.getDefault(), "%.1f kWh", usage));
        });

        viewModel.getWeeklyReadingCount().observe(getViewLifecycleOwner(), count -> {
            binding.textWeeklyDays.setText(String.format(Locale.getDefault(),
                    "Based on %d reading%s", count, count == 1 ? "" : "s"));
        });

        // Monthly usage
        viewModel.getMonthlyUsage().observe(getViewLifecycleOwner(), usage -> {
            binding.textMonthlyUsage.setText(String.format(Locale.getDefault(), "%.1f kWh", usage));
        });

        viewModel.getMonthlyReadingCount().observe(getViewLifecycleOwner(), count -> {
            binding.textMonthlyDays.setText(String.format(Locale.getDefault(),
                    "Based on %d reading%s", count, count == 1 ? "" : "s"));
        });

        // Discrepancy summary
        viewModel.getTotalDiscrepancy().observe(getViewLifecycleOwner(), discrepancy -> {
            if (discrepancy != null && discrepancy != 0) {
                binding.cardDiscrepancy.setVisibility(View.VISIBLE);

                if (discrepancy > 0) {
                    binding.textTotalDiscrepancy.setText(String.format(Locale.getDefault(),
                            "Overcharged: %.1f kWh", discrepancy));
                    binding.textTotalDiscrepancy.setTextColor(
                            ContextCompat.getColor(requireContext(), R.color.overcharge));
                } else {
                    binding.textTotalDiscrepancy.setText(String.format(Locale.getDefault(),
                            "Undercharged: %.1f kWh", Math.abs(discrepancy)));
                    binding.textTotalDiscrepancy.setTextColor(
                            ContextCompat.getColor(requireContext(), R.color.undercharge));
                }
            } else {
                binding.cardDiscrepancy.setVisibility(View.GONE);
            }
        });

        viewModel.getAverageRate().observe(getViewLifecycleOwner(), rate -> {
            if (rate != null) {
                binding.textAvgRate.setText(String.format(Locale.getDefault(),
                        "Avg rate: $%.4f/kWh", rate));
            }
        });

        // Recent readings
        viewModel.getRecentReadings().observe(getViewLifecycleOwner(), readings -> {
            if (readings != null && !readings.isEmpty()) {
                adapter.submitList(readings);
                binding.recyclerRecent.setVisibility(View.VISIBLE);
                binding.textNoRecent.setVisibility(View.GONE);
            } else {
                binding.recyclerRecent.setVisibility(View.GONE);
                binding.textNoRecent.setVisibility(View.VISIBLE);
            }
        });

        // Chart data
        viewModel.getChartDataWeek().observe(getViewLifecycleOwner(), readings -> {
            if (showingWeekChart) {
                updateChartWithData(readings);
            }
        });

        viewModel.getChartDataMonth().observe(getViewLifecycleOwner(), readings -> {
            if (!showingWeekChart) {
                updateChartWithData(readings);
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
