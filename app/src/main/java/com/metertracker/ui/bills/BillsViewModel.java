package com.metertracker.ui.bills;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.metertracker.data.entity.PowerBillClaim;
import com.metertracker.data.repository.MeterRepository;

import java.util.List;

public class BillsViewModel extends AndroidViewModel {

    private final MeterRepository repository;
    private final LiveData<List<PowerBillClaim>> allBills;
    private final MutableLiveData<Double> totalDiscrepancy = new MutableLiveData<>();
    private final MutableLiveData<Double> averageRate = new MutableLiveData<>();

    public BillsViewModel(@NonNull Application application) {
        super(application);
        repository = new MeterRepository(application);
        allBills = repository.getAllBills();

        loadSummary();
    }

    private void loadSummary() {
        repository.getTotalDiscrepancy(totalDiscrepancy::postValue);
        repository.getAverageRate(averageRate::postValue);
    }

    public void insertBill(PowerBillClaim bill) {
        repository.insertBill(bill, id -> loadSummary());
    }

    public void updateBill(PowerBillClaim bill) {
        repository.updateBill(bill, result -> loadSummary());
    }

    public void deleteBill(PowerBillClaim bill) {
        repository.deleteBill(bill, result -> loadSummary());
    }

    public LiveData<List<PowerBillClaim>> getAllBills() {
        return allBills;
    }

    public LiveData<Double> getTotalDiscrepancy() {
        return totalDiscrepancy;
    }

    public LiveData<Double> getAverageRate() {
        return averageRate;
    }
}
