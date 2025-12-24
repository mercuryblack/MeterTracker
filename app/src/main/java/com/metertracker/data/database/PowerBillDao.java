package com.metertracker.data.database;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import com.metertracker.data.entity.PowerBillClaim;

import java.util.List;

@Dao
public interface PowerBillDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insert(PowerBillClaim bill);

    @Update
    void update(PowerBillClaim bill);

    @Delete
    void delete(PowerBillClaim bill);

    @Query("SELECT * FROM power_bill_claims WHERE id = :id")
    LiveData<PowerBillClaim> getById(long id);

    @Query("SELECT * FROM power_bill_claims WHERE id = :id")
    PowerBillClaim getByIdSync(long id);

    @Query("SELECT * FROM power_bill_claims ORDER BY endDate DESC")
    LiveData<List<PowerBillClaim>> getAllBills();

    @Query("SELECT * FROM power_bill_claims ORDER BY endDate DESC")
    List<PowerBillClaim> getAllBillsSync();

    @Query("SELECT SUM(claimedKwh) FROM power_bill_claims")
    Double getTotalClaimedKwh();

    @Query("SELECT SUM(amountCharged) FROM power_bill_claims")
    Double getTotalAmountCharged();

    @Query("SELECT SUM(discrepancy) FROM power_bill_claims WHERE discrepancy IS NOT NULL")
    Double getTotalDiscrepancy();

    @Query("SELECT AVG(ratePerKwh) FROM power_bill_claims WHERE ratePerKwh IS NOT NULL")
    Double getAverageRate();

    @Query("SELECT COUNT(*) FROM power_bill_claims")
    int getBillCount();

    @Query("DELETE FROM power_bill_claims")
    void deleteAll();
}
