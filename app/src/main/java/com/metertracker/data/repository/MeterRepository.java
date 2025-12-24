package com.metertracker.data.repository;

import android.app.Application;

import androidx.lifecycle.LiveData;

import com.metertracker.data.database.AppDatabase;
import com.metertracker.data.database.MeterReadingDao;
import com.metertracker.data.database.PowerBillDao;
import com.metertracker.data.entity.MeterReading;
import com.metertracker.data.entity.PowerBillClaim;
import com.metertracker.util.DateUtils;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MeterRepository {

    private final MeterReadingDao meterReadingDao;
    private final PowerBillDao powerBillDao;
    private final ExecutorService executorService;

    public MeterRepository(Application application) {
        AppDatabase db = AppDatabase.getInstance(application);
        meterReadingDao = db.meterReadingDao();
        powerBillDao = db.powerBillDao();
        executorService = Executors.newFixedThreadPool(4);
    }

    // ==================== Meter Reading Operations ====================

    public LiveData<List<MeterReading>> getAllReadings() {
        return meterReadingDao.getAllReadings();
    }

    public LiveData<MeterReading> getReadingById(long id) {
        return meterReadingDao.getById(id);
    }

    public LiveData<MeterReading> getReadingByDate(long date) {
        return meterReadingDao.getByDate(date);
    }

    public LiveData<List<MeterReading>> getReadingsBetweenDates(long startDate, long endDate) {
        return meterReadingDao.getReadingsBetweenDates(startDate, endDate);
    }

    public LiveData<List<MeterReading>> getRecentReadings(int limit) {
        return meterReadingDao.getRecentReadings(limit);
    }

    public void insertReading(MeterReading reading, OnCompleteListener<Long> listener) {
        executorService.execute(() -> {
            // Calculate usage from previous reading
            calculateUsage(reading);
            long id = meterReadingDao.insert(reading);

            // Update next day's usage if it exists
            updateNextDayUsage(reading);

            if (listener != null) {
                listener.onComplete(id);
            }
        });
    }

    public void updateReading(MeterReading reading, OnCompleteListener<Void> listener) {
        executorService.execute(() -> {
            calculateUsage(reading);
            meterReadingDao.update(reading);

            // Update next day's usage
            updateNextDayUsage(reading);

            if (listener != null) {
                listener.onComplete(null);
            }
        });
    }

    public void deleteReading(MeterReading reading, OnCompleteListener<Void> listener) {
        executorService.execute(() -> {
            meterReadingDao.delete(reading);

            // Update next day's usage if it exists
            MeterReading nextReading = meterReadingDao.getNextReading(reading.getDate());
            if (nextReading != null) {
                calculateUsage(nextReading);
                meterReadingDao.update(nextReading);
            }

            if (listener != null) {
                listener.onComplete(null);
            }
        });
    }

    private void calculateUsage(MeterReading reading) {
        MeterReading previousReading = meterReadingDao.getPreviousReading(reading.getDate());

        if (previousReading != null) {
            // Calculate circuit 1 usage
            double circuit1Usage = reading.getCircuit1Reading() - previousReading.getCircuit1Reading();
            reading.setCircuit1Usage(Math.max(0, circuit1Usage));

            // Calculate circuit 2 usage if both readings have circuit 2
            if (reading.getCircuit2Reading() != null && previousReading.getCircuit2Reading() != null) {
                double circuit2Usage = reading.getCircuit2Reading() - previousReading.getCircuit2Reading();
                reading.setCircuit2Usage(Math.max(0, circuit2Usage));
            } else {
                reading.setCircuit2Usage(null);
            }

            // Calculate total usage
            double totalUsage = reading.getCircuit1Usage();
            if (reading.getCircuit2Usage() != null) {
                totalUsage += reading.getCircuit2Usage();
            }
            reading.setTotalUsage(totalUsage);
        } else {
            // First reading - no usage can be calculated
            reading.setCircuit1Usage(null);
            reading.setCircuit2Usage(null);
            reading.setTotalUsage(null);
        }
    }

    private void updateNextDayUsage(MeterReading reading) {
        MeterReading nextReading = meterReadingDao.getNextReading(reading.getDate());
        if (nextReading != null) {
            calculateUsage(nextReading);
            meterReadingDao.update(nextReading);
        }
    }

    public void getTotalUsageForPeriod(long startDate, long endDate, OnCompleteListener<Double> listener) {
        executorService.execute(() -> {
            Double usage = meterReadingDao.getTotalUsageBetweenDates(startDate, endDate);
            if (listener != null) {
                listener.onComplete(usage);
            }
        });
    }

    public void getReadingByDateSync(long date, OnCompleteListener<MeterReading> listener) {
        executorService.execute(() -> {
            MeterReading reading = meterReadingDao.getByDateSync(date);
            if (listener != null) {
                listener.onComplete(reading);
            }
        });
    }

    // ==================== Power Bill Operations ====================

    public LiveData<List<PowerBillClaim>> getAllBills() {
        return powerBillDao.getAllBills();
    }

    public LiveData<PowerBillClaim> getBillById(long id) {
        return powerBillDao.getById(id);
    }

    public void insertBill(PowerBillClaim bill, OnCompleteListener<Long> listener) {
        executorService.execute(() -> {
            // Calculate rate
            bill.calculateRate();

            // Calculate actual usage from our readings
            Double actualUsage = meterReadingDao.getTotalUsageBetweenDates(bill.getStartDate(), bill.getEndDate());
            if (actualUsage != null) {
                bill.setActualKwh(actualUsage);
                bill.calculateDiscrepancy();
            }

            long id = powerBillDao.insert(bill);
            if (listener != null) {
                listener.onComplete(id);
            }
        });
    }

    public void updateBill(PowerBillClaim bill, OnCompleteListener<Void> listener) {
        executorService.execute(() -> {
            bill.calculateRate();

            Double actualUsage = meterReadingDao.getTotalUsageBetweenDates(bill.getStartDate(), bill.getEndDate());
            if (actualUsage != null) {
                bill.setActualKwh(actualUsage);
                bill.calculateDiscrepancy();
            }

            powerBillDao.update(bill);
            if (listener != null) {
                listener.onComplete(null);
            }
        });
    }

    public void deleteBill(PowerBillClaim bill, OnCompleteListener<Void> listener) {
        executorService.execute(() -> {
            powerBillDao.delete(bill);
            if (listener != null) {
                listener.onComplete(null);
            }
        });
    }

    public void getAverageRate(OnCompleteListener<Double> listener) {
        executorService.execute(() -> {
            Double rate = powerBillDao.getAverageRate();
            if (listener != null) {
                listener.onComplete(rate);
            }
        });
    }

    public void getTotalDiscrepancy(OnCompleteListener<Double> listener) {
        executorService.execute(() -> {
            Double discrepancy = powerBillDao.getTotalDiscrepancy();
            if (listener != null) {
                listener.onComplete(discrepancy);
            }
        });
    }

    // ==================== Export Operations ====================

    public void getAllReadingsSync(OnCompleteListener<List<MeterReading>> listener) {
        executorService.execute(() -> {
            List<MeterReading> readings = meterReadingDao.getAllReadingsSync();
            if (listener != null) {
                listener.onComplete(readings);
            }
        });
    }

    public void getAllBillsSync(OnCompleteListener<List<PowerBillClaim>> listener) {
        executorService.execute(() -> {
            List<PowerBillClaim> bills = powerBillDao.getAllBillsSync();
            if (listener != null) {
                listener.onComplete(bills);
            }
        });
    }

    // Callback interface
    public interface OnCompleteListener<T> {
        void onComplete(T result);
    }
}
