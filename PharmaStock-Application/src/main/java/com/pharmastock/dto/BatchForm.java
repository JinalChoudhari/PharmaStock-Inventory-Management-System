package com.pharmastock.dto;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter @Setter @NoArgsConstructor
public class BatchForm {
    @NotNull(message = "Select a medicine")
    private Long medicineId;

    private Long supplierId;

    @NotBlank(message = "Batch number is required")
    @Size(max = 50)
    private String batchNumber;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate manufacturingDate;

    @NotNull(message = "Expiry date is required")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate expiryDate;

    @NotNull(message = "Purchase price is required")
    @DecimalMin("0.00")
    private BigDecimal purchasePrice;

    @NotNull(message = "Selling price is required")
    @DecimalMin("0.00")
    private BigDecimal sellingPrice;

    @NotNull(message = "Quantity is required")
    @Min(value = 1, message = "Quantity must be at least 1")
    private Integer quantity;
}
