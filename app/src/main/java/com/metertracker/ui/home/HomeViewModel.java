package com.metertracker.ui.home;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.metertracker.data.entity.MeterReading;
import com.metertracker.data.repository.MeterRepository;
import com.metertracker.util.DateUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class HomeViewModel extends AndroidViewModel {

    private final MeterRepository repository;
    private final LiveData<List<MeterReading>> recentReadings;
    private final MutableLiveData<MeterReading> todayReading = new MutableLiveData<>();
    private final MutableLiveData<Double> weeklyUsage = new MutableLiveData<>();
    private final MutableLiveData<Double> monthlyUsage = new MutableLiveData<>();
    private final MutableLiveData<Integer> weeklyReadingCount = new MutableLiveData<>();
    private final MutableLiveData<Integer> monthlyReadingCount = new MutableLiveData<>();
    private final MutableLiveData<Double> totalDiscrepancy = new MutableLiveData<>();
    private final MutableLiveData<Double> averageRate = new MutableLiveData<>();
    private final MutableLiveData<List<MeterReading>> chartDataWeek = new MutableLiveData<>();
    private final MutableLiveData<List<MeterReading>> chartDataMonth = new MutableLiveData<>();

    public HomeViewModel(@NonNull Application application) {
        super(application);
        repository = new MeterRepository(application);
        recentReadings = repository.getRecentReadings(10);
    }

    public void loadData() {
        loadTodayReading();
        loadWeeklyUsage();
        loadMonthlyUsage();
        loadBillSummary();
        loadChartData();
    }

    private void loadChartData() {
        long today = DateUtils.getEndOfDay(System.currentTimeMillis());
        long weekStart = DateUtils.getWeekStart();
        long monthStart = DateUtils.getMonthStart();

        repository.getAllReadingsSync(allReadings -> {
            if (allReadings == null) {
                chartDataWeek.postValue(new ArrayList<>());
                chartDataMonth.postValue(new ArrayList<>());
                return;
            }

            // Filter for week
            List<MeterReading> weekData = new ArrayList<>();
            for (MeterReading r : allReadings) {
                if (r.getDate() >= weekStart && r.getDate() <= today && r.getTotalUsage() != null) {
                    weekData.add(r);
                }
            }
            // Sort by date ascending
            Collections.sort(weekData, (a, b) -> Long.compare(a.getDate(), b.getDate()));
            chartDataWeek.postValue(weekData);

            // Filter for month
            List<MeterReading> monthData = new ArrayList<>();
            for (MeterReading r : allReadings) {
                if (r.getDate() >= monthStart && r.getDate() <= today && r.getTotalUsage() != null) {
                    monthData.add(r);
                }
            }
            // Sort by date ascending
            Collections.sort(monthData, (a, b) -> Long.compare(a.getDate(), b.getDate()));
            chartDataMonth.postValue(monthData);
        });
    }

    private void loadTodayReading() {
        long todayStart = DateUtils.getTodayStart();
        repository.getReadingByDateSync(todayStart, todayReading::postValue);
    }

    private void loadWeeklyUsage() {
        long weekStart = DateUtils.getWeekStart();
        long today = DateUtils.getEndOfDay(System.currentTimeMillis());

        repository.getTotalUsageForPeriod(weekStart, today, usage -> {
            weeklyUsage.postValue(usage != null ? usage : 0.0);
        });

        // Count readings in this period
        repository.getAllReadingsSync(readings -> {
            int count = 0;
            if (readings != null) {
                for (MeterReading r : readings) {
                    if (r.getDate() >= weekStart && r.getDate() <= today && r.getTotalUsage() != null) {
                        count++;
                    }
                }
            }
            weeklyReadingCount.postValue(count);
        });
    }

    private void loadMonthlyUsage() {
        long monthStart = DateUtils.getMonthStart();
        long today = DateUtils.getEndOfDay(System.currentTimeMillis());

        repository.getTotalUsageForPeriod(monthStart, today, usage -> {
            monthlyUsage.postValue(usage != null ? usage : 0.0);
        });

        // Count readings in this period
        repository.getAllReadingsSync(readings -> {
            int count = 0;
            if (readings != null) {
                for (MeterReading r : readings) {
                    if (r.getDate() >= monthStart && r.getDate() <= today && r.getTotalUsage() != null) {
                        count++;
                    }
                }
            }
            monthlyReadingCount.postValue(count);
        });
    }

    private void loadBillSummary() {
        repository.getTotalDiscrepancy(totalDiscrepancy::postValue);
        repository.getAverageRate(averageRate::postValue);
    }

    // Getters
    public LiveData<List<MeterReading>> getRecentReadings() {
        return recentReadings;
    }

    public LiveData<MeterReading> getTodayReading() {
        return todayReading;
    }

    public LiveData<Double> getWeeklyUsage() {
        return weeklyUsage;
    }

    public LiveData<Double> getMonthlyUsage() {
        return monthlyUsage;
    }

    public LiveData<Integer> getWeeklyReadingCount() {
        return weeklyReadingCount;
    }

    public LiveData<Integer> getMonthlyReadingCount() {
        return monthlyReadingCount;
    }

    public LiveData<Double> getTotalDiscrepancy() {
        return totalDiscrepancy;
    }

    public LiveData<Double> getAverageRate() {
        return averageRate;
    }

    public LiveData<List<MeterReading>> getChartDataWeek() {
        return chartDataWeek;
    }

    public LiveData<List<MeterReading>> getChartDataMonth() {
        return chartDataMonth;
    }
}
