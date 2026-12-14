package com.pharmastock.dto;

/** All available reports. Purchase reports contain financial data and are Administrator-only. */
public enum ReportKey {
    CURRENT_STOCK("Current Stock", "Inventory", false, "Saleable, quarantined and damaged quantities per medicine"),
    LOW_STOCK("Low Stock", "Inventory", false, "Medicines at or below their reorder level"),
    OUT_OF_STOCK("Out of Stock", "Inventory", false, "Medicines with no saleable stock"),
    BATCH_STOCK("Batch-wise Stock", "Inventory", false, "Every batch with expiry and quantities"),
    EXPIRY("Near-expiry Stock", "Inventory", false, "Batches expiring within the selected number of days"),
    EXPIRED_STOCK("Expired Stock", "Inventory", false, "Expired batches that still hold units"),
    STOCK_MOVEMENT("Stock Movement", "Inventory", false, "Stock ledger for the selected period"),
    STOCK_VALUATION("Stock Valuation", "Inventory", true, "Saleable stock valued at cost and retail price"),

    SALES_SUMMARY("Sales Summary", "Sales", false, "Daily, weekly or monthly sales totals"),
    MEDICINE_SALES("Medicine-wise Sales", "Sales", false, "Units and revenue per medicine"),
    CATEGORY_SALES("Category-wise Sales", "Sales", false, "Units and revenue per category"),
    TOP_SELLING("Top-selling Medicines", "Sales", false, "Best sellers by units sold"),
    PAYMENT_METHOD("Payment-method Report", "Sales", false, "Collections and refunds by payment method"),
    RETURNS("Returns Report", "Sales", false, "Customer and supplier returns"),

    SUPPLIER_PURCHASES("Supplier-wise Purchases", "Purchases", true, "Purchase totals, payments and balances per supplier"),
    PURCHASE_HISTORY("Purchase History", "Purchases", true, "All purchase orders in the period"),
    PENDING_PO("Pending Purchase Orders", "Purchases", true, "Orders awaiting receipt"),
    PURCHASE_PAYMENTS("Purchase Payments", "Purchases", true, "Payments made to suppliers");

    private final String label;
    private final String group;
    private final boolean adminOnly;
    private final String description;

    ReportKey(String label, String group, boolean adminOnly, String description) {
        this.label = label;
        this.group = group;
        this.adminOnly = adminOnly;
        this.description = description;
    }

    public String getLabel() { return label; }
    public String getGroup() { return group; }
    public boolean isAdminOnly() { return adminOnly; }
    public String getDescription() { return description; }
}
