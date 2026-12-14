package com.pharmastock.util;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BillCalculatorTest {

    @Test
    void calculatesDiscountThenTax() {
        BillCalculator.Line line = BillCalculator.calculate(new BigDecimal("100.00"), 3, new BigDecimal("10"), new BigDecimal("12"));
        assertEquals(new BigDecimal("300.00"), line.gross());
        assertEquals(new BigDecimal("30.00"), line.discount());
        assertEquals(new BigDecimal("270.00"), line.net());
        assertEquals(new BigDecimal("32.40"), line.tax());
        assertEquals(new BigDecimal("302.40"), line.total());
    }

    @Test
    void noDiscountNoTax() {
        BillCalculator.Line line = BillCalculator.calculate(new BigDecimal("2.00"), 10, BigDecimal.ZERO, BigDecimal.ZERO);
        assertEquals(new BigDecimal("20.00"), line.total());
    }

    @Test
    void roundsHalfUpToTwoDecimals() {
        // 1.10 * 3 = 3.30; tax 12% = 0.396 -> 0.40
        BillCalculator.Line line = BillCalculator.calculate(new BigDecimal("1.10"), 3, BigDecimal.ZERO, new BigDecimal("12"));
        assertEquals(new BigDecimal("0.40"), line.tax());
        assertEquals(new BigDecimal("3.70"), line.total());
    }

    @Test
    void proRataRefund() {
        assertEquals(new BigDecimal("100.80"), BillCalculator.proRata(new BigDecimal("302.40"), 3, 1));
        assertEquals(new BigDecimal("302.40"), BillCalculator.proRata(new BigDecimal("302.40"), 3, 3));
    }
}
