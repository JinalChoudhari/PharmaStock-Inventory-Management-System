package com.pharmastock.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Getter @Setter @NoArgsConstructor
public class PurchaseForm {
    private Long id;

    @NotNull(message = "Select a supplier")
    private Long supplierId;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate expectedDate;

    private String supplierInvoiceNumber;
    private String notes;

    /** true = save as Pending (confirmed order), false = save as Draft. */
    private boolean confirm;

    private List<Item> items = new ArrayList<>();

    @Getter @Setter @NoArgsConstructor
    public static class Item {
        private Long medicineId;
        private Integer quantity;
        private BigDecimal unitPrice;
        private BigDecimal discountPercent;
        private BigDecimal taxRate;
    }
}
