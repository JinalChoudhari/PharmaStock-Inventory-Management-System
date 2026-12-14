package com.pharmastock.dto;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter @Setter @NoArgsConstructor
public class MedicineForm {
    private Long id;
    private String code;

    @NotBlank(message = "Medicine name is required")
    @Size(max = 150)
    private String name;

    @Size(max = 150) private String genericName;
    @Size(max = 100) private String brand;
    @Size(max = 120) private String manufacturer;

    @NotNull(message = "Select a category")
    private Long categoryId;

    @Size(max = 60) private String strength;
    @Size(max = 60) private String dosageForm;
    @Size(max = 20) private String hsnCode;

    @NotNull(message = "Tax rate is required")
    @DecimalMin(value = "0.00", message = "Tax rate cannot be negative")
    @DecimalMax(value = "100.00", message = "Tax rate cannot exceed 100")
    private BigDecimal taxRate = BigDecimal.ZERO;

    @NotNull(message = "Purchase price is required")
    @DecimalMin(value = "0.00", message = "Price cannot be negative")
    @Digits(integer = 10, fraction = 2)
    private BigDecimal purchasePrice = BigDecimal.ZERO;

    @NotNull(message = "Selling price is required")
    @DecimalMin(value = "0.00", message = "Price cannot be negative")
    @Digits(integer = 10, fraction = 2)
    private BigDecimal sellingPrice = BigDecimal.ZERO;

    @Min(value = 0, message = "Reorder level cannot be negative")
    private int reorderLevel = 10;

    @Size(max = 50) private String barcode;
    @Size(max = 500) private String description;
    private boolean requiresPrescription;
    private boolean active = true;
}
