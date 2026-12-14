package com.pharmastock.dto;

import com.pharmastock.entity.StockSource;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter @Setter @NoArgsConstructor
public class SupplierReturnForm {
    private Long supplierId;
    private Long purchaseOrderId;
    private String reason;
    private List<Line> lines = new ArrayList<>();

    @Getter @Setter @NoArgsConstructor
    public static class Line {
        private Long batchId;
        private Integer quantity;
        private StockSource source = StockSource.SALEABLE;
    }
}
