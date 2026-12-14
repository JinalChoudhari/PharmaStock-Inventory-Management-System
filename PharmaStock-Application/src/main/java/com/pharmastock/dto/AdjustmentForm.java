package com.pharmastock.dto;

import com.pharmastock.entity.AdjustmentType;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter @Setter @NoArgsConstructor
public class AdjustmentForm {
    @NotNull(message = "Select a batch")
    private Long batchId;

    @NotNull(message = "Select an adjustment type")
    private AdjustmentType type;

    @NotNull(message = "Quantity is required")
    @Min(value = 1, message = "Quantity must be at least 1")
    private Integer quantity;

    @NotBlank(message = "A reason is required")
    @Size(max = 255)
    private String reason;
}
