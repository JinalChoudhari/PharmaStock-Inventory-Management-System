package com.pharmastock.entity;

public enum AdjustmentType {
    INCREASE("Increase saleable stock"), DECREASE("Decrease saleable stock (correction)"),
    DAMAGED("Mark as damaged"), EXPIRED_WRITE_OFF("Write off as expired"),
    QUARANTINE("Move to quarantine"), RELEASE("Release from quarantine"), DISPOSE_QUARANTINED("Dispose quarantined stock");
    private final String label;
    AdjustmentType(String label) { this.label = label; }
    public String getLabel() { return label; }
}
