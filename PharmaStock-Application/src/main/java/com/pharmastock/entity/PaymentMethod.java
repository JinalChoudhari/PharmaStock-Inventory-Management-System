package com.pharmastock.entity;

public enum PaymentMethod {
    CASH("Cash"), UPI("UPI"), DEBIT_CARD("Debit Card"), CREDIT_CARD("Credit Card"), BANK_TRANSFER("Bank Transfer"), OTHER("Other");
    private final String label;
    PaymentMethod(String label) { this.label = label; }
    public String getLabel() { return label; }
}
