package com.metertracker.ui.history;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;

import com.metertracker.data.entity.MeterReading;
import com.metertracker.data.repository.MeterRepository;

import java.util.List;

public class HistoryViewModel extends AndroidViewModel {

    private final MeterRepository repository;
    private final MediatorLiveData<List<MeterReading>> readings = new MediatorLiveData<>();
    private final MutableLiveData<Long> startDate = new MutableLiveData<>();
    private final MutableLiveData<Long> endDate = new MutableLiveData<>();

    private LiveData<List<MeterReading>> currentSource;

    public HistoryViewModel(@NonNull Application application) {
        super(application);
        repository = new MeterRepository(application);

        // Default: show all readings
        loadAllReadings();
    }

    private void loadAllReadings() {
        if (currentSource != null) {
            readings.removeSource(currentSource);
        }
        currentSource = repository.getAllReadings();
        readings.addSource(currentSource, readings::setValue);
    }

    public void setDateRange(long start, long end) {
        startDate.setValue(start);
        endDate.setValue(end);

        if (currentSource != null) {
            readings.removeSource(currentSource);
        }
        currentSource = repository.getReadingsBetweenDates(start, end);
        readings.addSource(currentSource, readings::setValue);
    }

    public void clearDateFilter() {
        startDate.setValue(null);
        endDate.setValue(null);
        loadAllReadings();
    }

    public LiveData<List<MeterReading>> getReadings() {
        return readings;
    }

    public LiveData<Long> getStartDate() {
        return startDate;
    }

    public LiveData<Long> getEndDate() {
        return endDate;
    }
}
