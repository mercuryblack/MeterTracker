package com.metertracker.data.entity;

import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "meter_readings",
        indices = {@Index(value = "date", unique = true)})
public class MeterReading {

    @PrimaryKey(autoGenerate = true)
    private long id;

    private long date; // Start of day timestamp

    private double circuit1Reading; // Meter reading for circuit 1 (kWh)

    private Double circuit2Reading; // Meter reading for circuit 2 (kWh), nullable

    private Double circuit1Usage; // Calculated daily usage for circuit 1

    private Double circuit2Usage; // Calculated daily usage for circuit 2

    private Double totalUsage; // Sum of both circuits' daily usage

    private String circuit1PhotoPath; // Path to photo evidence for circuit 1

    private String circuit2PhotoPath; // Path to photo evidence for circuit 2

    private String videoPath; // Path to video evidence

    private String notes; // Optional notes

    private long createdAt; // Entry creation timestamp

    // Constructor
    public MeterReading() {
        this.createdAt = System.currentTimeMillis();
    }

    // Getters and Setters
    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public long getDate() {
        return date;
    }

    public void setDate(long date) {
        this.date = date;
    }

    public double getCircuit1Reading() {
        return circuit1Reading;
    }

    public void setCircuit1Reading(double circuit1Reading) {
        this.circuit1Reading = circuit1Reading;
    }

    public Double getCircuit2Reading() {
        return circuit2Reading;
    }

    public void setCircuit2Reading(Double circuit2Reading) {
        this.circuit2Reading = circuit2Reading;
    }

    public Double getCircuit1Usage() {
        return circuit1Usage;
    }

    public void setCircuit1Usage(Double circuit1Usage) {
        this.circuit1Usage = circuit1Usage;
    }

    public Double getCircuit2Usage() {
        return circuit2Usage;
    }

    public void setCircuit2Usage(Double circuit2Usage) {
        this.circuit2Usage = circuit2Usage;
    }

    public Double getTotalUsage() {
        return totalUsage;
    }

    public void setTotalUsage(Double totalUsage) {
        this.totalUsage = totalUsage;
    }

    public String getCircuit1PhotoPath() {
        return circuit1PhotoPath;
    }

    public void setCircuit1PhotoPath(String circuit1PhotoPath) {
        this.circuit1PhotoPath = circuit1PhotoPath;
    }

    public String getCircuit2PhotoPath() {
        return circuit2PhotoPath;
    }

    public void setCircuit2PhotoPath(String circuit2PhotoPath) {
        this.circuit2PhotoPath = circuit2PhotoPath;
    }

    public String getVideoPath() {
        return videoPath;
    }

    public void setVideoPath(String videoPath) {
        this.videoPath = videoPath;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }

    // Helper method to calculate total reading
    public double getTotalReading() {
        double total = circuit1Reading;
        if (circuit2Reading != null) {
            total += circuit2Reading;
        }
        return total;
    }
}
