package com.pharmastock.util;

import java.math.BigDecimal;

/** Line pricing: gross - discount = net; tax is charged on net; total = net + tax. */
public final class BillCalculator {

    public record Line(BigDecimal gross, BigDecimal discount, BigDecimal net, BigDecimal tax, BigDecimal total) {}

    private BillCalculator() {}

    public static Line calculate(BigDecimal unitPrice, int quantity, BigDecimal discountPercent, BigDecimal taxRate) {
        BigDecimal gross = Money.round(Money.nz(unitPrice).multiply(BigDecimal.valueOf(quantity)));
        BigDecimal discount = Money.percentOf(gross, Money.nz(discountPercent));
        BigDecimal net = gross.subtract(discount);
        BigDecimal tax = Money.percentOf(net, Money.nz(taxRate));
        return new Line(gross, discount, net, tax, net.add(tax));
    }

    /** Pro-rata refund for returning part of a sold line. */
    public static BigDecimal proRata(BigDecimal lineTotal, int lineQuantity, int returnQuantity) {
        if (lineQuantity <= 0) return BigDecimal.ZERO.setScale(2);
        return Money.round(lineTotal.multiply(BigDecimal.valueOf(returnQuantity))
                .divide(BigDecimal.valueOf(lineQuantity), 6, java.math.RoundingMode.HALF_UP));
    }
}
