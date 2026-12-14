package com.pharmastock.util;

public final class BarcodeUtil {
    private BarcodeUtil() {}

    /** Builds a unique EAN-13 style code ("890" + 9-digit id + check digit) from a database id. */
    public static String fromId(long id) {
        String base = "890" + String.format("%09d", id % 1_000_000_000L);
        return base + checkDigit(base);
    }

    public static int checkDigit(String twelveDigits) {
        int sum = 0;
        for (int i = 0; i < 12; i++) {
            int d = twelveDigits.charAt(i) - '0';
            sum += (i % 2 == 0) ? d : d * 3;
        }
        return (10 - (sum % 10)) % 10;
    }
}
