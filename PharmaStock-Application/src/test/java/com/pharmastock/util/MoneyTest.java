package com.pharmastock.util;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MoneyTest {

    @Test
    void roundsHalfUp() {
        assertEquals(new BigDecimal("2.35"), Money.round(new BigDecimal("2.345")));
        assertEquals(new BigDecimal("0.00"), Money.round(null));
    }

    @Test
    void percentOf() {
        assertEquals(new BigDecimal("12.50"), Money.percentOf(new BigDecimal("250.00"), new BigDecimal("5")));
    }
}
