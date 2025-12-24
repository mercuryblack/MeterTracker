package com.metertracker.data.entity;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "power_bill_claims")
public class PowerBillClaim {

    @PrimaryKey(autoGenerate = true)
    private long id;

    private long startDate; // Billing period start

    private long endDate; // Billing period end

    private double claimedKwh; // Power company's claimed usage

    private double amountCharged; // Amount billed ($)

    private Double ratePerKwh; // Calculated rate ($/kWh)

    private Double actualKwh; // Our calculated usage for period

    private Double discrepancy; // Difference (claimed - actual)

    private String evidencePath; // Path to bill photo/PDF

    private String notes; // Optional notes

    private long createdAt; // Entry creation timestamp

    // Constructor
    public PowerBillClaim() {
        this.createdAt = System.currentTimeMillis();
    }

    // Getters and Setters
    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public long getStartDate() {
        return startDate;
    }

    public void setStartDate(long startDate) {
        this.startDate = startDate;
    }

    public long getEndDate() {
        return endDate;
    }

    public void setEndDate(long endDate) {
        this.endDate = endDate;
    }

    public double getClaimedKwh() {
        return claimedKwh;
    }

    public void setClaimedKwh(double claimedKwh) {
        this.claimedKwh = claimedKwh;
    }

    public double getAmountCharged() {
        return amountCharged;
    }

    public void setAmountCharged(double amountCharged) {
        this.amountCharged = amountCharged;
    }

    public Double getRatePerKwh() {
        return ratePerKwh;
    }

    public void setRatePerKwh(Double ratePerKwh) {
        this.ratePerKwh = ratePerKwh;
    }

    public Double getActualKwh() {
        return actualKwh;
    }

    public void setActualKwh(Double actualKwh) {
        this.actualKwh = actualKwh;
    }

    public Double getDiscrepancy() {
        return discrepancy;
    }

    public void setDiscrepancy(Double discrepancy) {
        this.discrepancy = discrepancy;
    }

    public String getEvidencePath() {
        return evidencePath;
    }

    public void setEvidencePath(String evidencePath) {
        this.evidencePath = evidencePath;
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

    // Helper method to calculate rate
    public void calculateRate() {
        if (claimedKwh > 0) {
            this.ratePerKwh = amountCharged / claimedKwh;
        }
    }

    // Helper method to calculate discrepancy
    public void calculateDiscrepancy() {
        if (actualKwh != null) {
            this.discrepancy = claimedKwh - actualKwh;
        }
    }
}
