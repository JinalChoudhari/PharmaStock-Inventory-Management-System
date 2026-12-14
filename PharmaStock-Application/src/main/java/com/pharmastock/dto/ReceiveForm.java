package com.pharmastock.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Getter @Setter @NoArgsConstructor
public class ReceiveForm {
    private List<Line> lines = new ArrayList<>();

    @Getter @Setter @NoArgsConstructor
    public static class Line {
        private Long itemId;
        private Integer quantity;
        private String batchNumber;
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        private LocalDate manufacturingDate;
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        private LocalDate expiryDate;
        private BigDecimal sellingPrice;
    }
}
