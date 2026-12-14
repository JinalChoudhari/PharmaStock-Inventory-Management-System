package com.pharmastock.dto;

import com.pharmastock.entity.Medicine;

import java.math.BigDecimal;

/** Per-medicine stock summary built from batch records. */
public record StockSummaryRow(Medicine medicine, int saleable, int expiredOnShelf, int quarantined, int damaged,
                              BigDecimal value) {
    public String getStatus() {
        if (saleable <= 0) return "OUT";
        if (saleable <= medicine.getReorderLevel()) return "LOW";
        return "OK";
    }

    public Medicine getMedicine() { return medicine; }
    public int getSaleable() { return saleable; }
    public int getExpiredOnShelf() { return expiredOnShelf; }
    public int getQuarantined() { return quarantined; }
    public int getDamaged() { return damaged; }
    public BigDecimal getValue() { return value; }
}
