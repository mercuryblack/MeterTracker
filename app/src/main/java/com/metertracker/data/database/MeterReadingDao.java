package com.metertracker.data.database;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import com.metertracker.data.entity.MeterReading;

import java.util.List;

@Dao
public interface MeterReadingDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insert(MeterReading reading);

    @Update
    void update(MeterReading reading);

    @Delete
    void delete(MeterReading reading);

    @Query("SELECT * FROM meter_readings WHERE id = :id")
    LiveData<MeterReading> getById(long id);

    @Query("SELECT * FROM meter_readings WHERE id = :id")
    MeterReading getByIdSync(long id);

    @Query("SELECT * FROM meter_readings WHERE date = :date LIMIT 1")
    LiveData<MeterReading> getByDate(long date);

    @Query("SELECT * FROM meter_readings WHERE date = :date LIMIT 1")
    MeterReading getByDateSync(long date);

    @Query("SELECT * FROM meter_readings ORDER BY date DESC")
    LiveData<List<MeterReading>> getAllReadings();

    @Query("SELECT * FROM meter_readings ORDER BY date DESC")
    List<MeterReading> getAllReadingsSync();

    @Query("SELECT * FROM meter_readings WHERE date BETWEEN :startDate AND :endDate ORDER BY date ASC")
    LiveData<List<MeterReading>> getReadingsBetweenDates(long startDate, long endDate);

    @Query("SELECT * FROM meter_readings WHERE date BETWEEN :startDate AND :endDate ORDER BY date ASC")
    List<MeterReading> getReadingsBetweenDatesSync(long startDate, long endDate);

    @Query("SELECT * FROM meter_readings WHERE date < :date ORDER BY date DESC LIMIT 1")
    MeterReading getPreviousReading(long date);

    @Query("SELECT * FROM meter_readings WHERE date > :date ORDER BY date ASC LIMIT 1")
    MeterReading getNextReading(long date);

    @Query("SELECT SUM(totalUsage) FROM meter_readings WHERE date BETWEEN :startDate AND :endDate")
    Double getTotalUsageBetweenDates(long startDate, long endDate);

    @Query("SELECT SUM(circuit1Usage) FROM meter_readings WHERE date BETWEEN :startDate AND :endDate")
    Double getCircuit1UsageBetweenDates(long startDate, long endDate);

    @Query("SELECT SUM(circuit2Usage) FROM meter_readings WHERE date BETWEEN :startDate AND :endDate")
    Double getCircuit2UsageBetweenDates(long startDate, long endDate);

    @Query("SELECT COUNT(*) FROM meter_readings")
    int getReadingCount();

    @Query("SELECT * FROM meter_readings ORDER BY date DESC LIMIT :limit")
    LiveData<List<MeterReading>> getRecentReadings(int limit);

    @Query("DELETE FROM meter_readings")
    void deleteAll();
}
