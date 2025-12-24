package com.metertracker.ui.entry;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.metertracker.data.entity.MeterReading;
import com.metertracker.data.repository.MeterRepository;
import com.metertracker.util.DateUtils;

import java.util.ArrayList;
import java.util.List;

public class ReadingEntryViewModel extends AndroidViewModel {

    private final MeterRepository repository;
    private final MutableLiveData<MeterReading> currentReading = new MutableLiveData<>();
    private final MutableLiveData<List<String>> ocrResultsCircuit1 = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<List<String>> ocrResultsCircuit2 = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<Boolean> saveSuccess = new MutableLiveData<>();
    private final MutableLiveData<Boolean> deleteSuccess = new MutableLiveData<>();
    private final MutableLiveData<String> errorMessage = new MutableLiveData<>();

    private long selectedDate = DateUtils.getTodayStart();
    private String circuit1PhotoPath;
    private String circuit2PhotoPath;
    private String currentVideoPath;
    private boolean isEditMode = false;

    public ReadingEntryViewModel(@NonNull Application application) {
        super(application);
        repository = new MeterRepository(application);
    }

    public void loadReading(long readingId) {
        if (readingId > 0) {
            isEditMode = true;
            repository.getReadingById(readingId).observeForever(reading -> {
                if (reading != null) {
                    currentReading.setValue(reading);
                    selectedDate = reading.getDate();
                    circuit1PhotoPath = reading.getCircuit1PhotoPath();
                    circuit2PhotoPath = reading.getCircuit2PhotoPath();
                    currentVideoPath = reading.getVideoPath();
                }
            });
        }
    }

    public void loadReadingByDate(long date) {
        selectedDate = date;
        repository.getReadingByDateSync(date, reading -> {
            if (reading != null) {
                isEditMode = true;
                currentReading.postValue(reading);
                circuit1PhotoPath = reading.getCircuit1PhotoPath();
                circuit2PhotoPath = reading.getCircuit2PhotoPath();
                currentVideoPath = reading.getVideoPath();
            }
        });
    }

    public void saveReading(double circuit1, Double circuit2, String notes) {
        if (circuit1 <= 0) {
            errorMessage.setValue("Please enter a valid reading for Circuit 1");
            return;
        }

        MeterReading reading = currentReading.getValue();
        if (reading == null) {
            reading = new MeterReading();
        }

        reading.setDate(selectedDate);
        reading.setCircuit1Reading(circuit1);
        reading.setCircuit2Reading(circuit2);
        reading.setNotes(notes);
        reading.setCircuit1PhotoPath(circuit1PhotoPath);
        reading.setCircuit2PhotoPath(circuit2PhotoPath);
        reading.setVideoPath(currentVideoPath);

        if (isEditMode) {
            repository.updateReading(reading, result -> saveSuccess.postValue(true));
        } else {
            repository.insertReading(reading, id -> saveSuccess.postValue(true));
        }
    }

    public void deleteReading() {
        MeterReading reading = currentReading.getValue();
        if (reading != null) {
            repository.deleteReading(reading, result -> deleteSuccess.postValue(true));
        }
    }

    public void setCircuit1PhotoPath(String path) {
        this.circuit1PhotoPath = path;
    }

    public void setCircuit2PhotoPath(String path) {
        this.circuit2PhotoPath = path;
    }

    public void setVideoPath(String path) {
        this.currentVideoPath = path;
    }

    public void clearCircuit1Photo() {
        this.circuit1PhotoPath = null;
    }

    public void clearCircuit2Photo() {
        this.circuit2PhotoPath = null;
    }

    public void clearVideo() {
        this.currentVideoPath = null;
    }

    public void setSelectedDate(long date) {
        this.selectedDate = date;
        // Check if there's already a reading for this date
        repository.getReadingByDateSync(date, reading -> {
            if (reading != null) {
                isEditMode = true;
                currentReading.postValue(reading);
                circuit1PhotoPath = reading.getCircuit1PhotoPath();
                circuit2PhotoPath = reading.getCircuit2PhotoPath();
                currentVideoPath = reading.getVideoPath();
            } else {
                isEditMode = false;
                currentReading.postValue(null);
                circuit1PhotoPath = null;
                circuit2PhotoPath = null;
                currentVideoPath = null;
            }
        });
    }

    public void addOcrResultCircuit1(String value) {
        List<String> current = ocrResultsCircuit1.getValue();
        if (current == null) {
            current = new ArrayList<>();
        }
        if (!current.contains(value)) {
            current.add(value);
            ocrResultsCircuit1.setValue(current);
        }
    }

    public void addOcrResultCircuit2(String value) {
        List<String> current = ocrResultsCircuit2.getValue();
        if (current == null) {
            current = new ArrayList<>();
        }
        if (!current.contains(value)) {
            current.add(value);
            ocrResultsCircuit2.setValue(current);
        }
    }

    public void clearOcrResultsCircuit1() {
        ocrResultsCircuit1.setValue(new ArrayList<>());
    }

    public void clearOcrResultsCircuit2() {
        ocrResultsCircuit2.setValue(new ArrayList<>());
    }

    // Getters
    public LiveData<MeterReading> getCurrentReading() {
        return currentReading;
    }

    public LiveData<List<String>> getOcrResultsCircuit1() {
        return ocrResultsCircuit1;
    }

    public LiveData<List<String>> getOcrResultsCircuit2() {
        return ocrResultsCircuit2;
    }

    public LiveData<Boolean> getSaveSuccess() {
        return saveSuccess;
    }

    public LiveData<Boolean> getDeleteSuccess() {
        return deleteSuccess;
    }

    public LiveData<String> getErrorMessage() {
        return errorMessage;
    }

    public long getSelectedDate() {
        return selectedDate;
    }

    public String getCircuit1PhotoPath() {
        return circuit1PhotoPath;
    }

    public String getCircuit2PhotoPath() {
        return circuit2PhotoPath;
    }

    public String getCurrentVideoPath() {
        return currentVideoPath;
    }

    public boolean isEditMode() {
        return isEditMode;
    }
}
