package com.pharmastock.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Decimal-safe money helpers (never use floating point for currency). */
public final class Money {
    public static final BigDecimal HUNDRED = new BigDecimal("100");

    private Money() {}

    public static BigDecimal round(BigDecimal v) {
        return v == null ? BigDecimal.ZERO.setScale(2) : v.setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal percentOf(BigDecimal amount, BigDecimal percent) {
        if (amount == null || percent == null) return BigDecimal.ZERO.setScale(2);
        return round(amount.multiply(percent).divide(HUNDRED, 6, RoundingMode.HALF_UP));
    }

    public static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }
}
