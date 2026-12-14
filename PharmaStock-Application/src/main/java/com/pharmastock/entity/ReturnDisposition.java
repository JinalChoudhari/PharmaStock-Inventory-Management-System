package com.pharmastock.entity;

public enum ReturnDisposition {
    RESTOCK("Restock (saleable)"), QUARANTINE("Quarantine"), DISPOSE("Dispose / damaged");
    private final String label;
    ReturnDisposition(String label) { this.label = label; }
    public String getLabel() { return label; }
}
