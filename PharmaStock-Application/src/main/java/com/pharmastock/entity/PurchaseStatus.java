package com.pharmastock.entity;

public enum PurchaseStatus {
    DRAFT("Draft"), PENDING("Pending"), PARTIALLY_RECEIVED("Partially Received"), RECEIVED("Received"), CANCELLED("Cancelled");
    private final String label;
    PurchaseStatus(String label) { this.label = label; }
    public String getLabel() { return label; }
}
