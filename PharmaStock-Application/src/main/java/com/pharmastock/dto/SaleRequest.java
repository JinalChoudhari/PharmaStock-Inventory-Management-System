package com.pharmastock.dto;

import com.pharmastock.entity.PaymentMethod;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** JSON body posted by the billing screen. Prices are never trusted from the client. */
@Getter @Setter @NoArgsConstructor
public class SaleRequest {
    private Long customerId;
    private BigDecimal discountPercent;
    private PaymentMethod paymentMethod;
    private String notes;
    private boolean prescriptionVerified;
    private List<Line> lines = new ArrayList<>();

    @Getter @Setter @NoArgsConstructor
    public static class Line {
        private Long medicineId;
        private Integer quantity;
    }
}
