package com.pharmastock.dto;

import com.pharmastock.entity.PaymentMethod;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter @Setter @NoArgsConstructor
public class CustomerReturnForm {
    private Long saleId;
    private String reason;
    private PaymentMethod refundMethod;
    private List<Line> lines = new ArrayList<>();

    @Getter @Setter @NoArgsConstructor
    public static class Line {
        private Long saleItemId;
        private Integer quantity;
    }
}
