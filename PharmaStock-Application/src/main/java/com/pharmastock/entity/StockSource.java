package com.pharmastock.entity;

public enum StockSource {
    SALEABLE("Saleable"), QUARANTINED("Quarantined"), DAMAGED("Damaged"), EXPIRED("Expired (written off)");
    private final String label;
    StockSource(String label) { this.label = label; }
    public String getLabel() { return label; }
}
