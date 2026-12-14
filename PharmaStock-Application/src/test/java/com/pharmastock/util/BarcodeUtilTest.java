package com.pharmastock.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BarcodeUtilTest {

    @Test
    void knownEan13CheckDigit() {
        assertEquals(1, BarcodeUtil.checkDigit("400638133393"));
    }

    @Test
    void generatedCodesAreThirteenDigitsAndUnique() {
        String a = BarcodeUtil.fromId(1);
        String b = BarcodeUtil.fromId(2);
        assertEquals(13, a.length());
        assertTrue(a.startsWith("890"));
        assertTrue(!a.equals(b));
        assertEquals(BarcodeUtil.checkDigit(a.substring(0, 12)), a.charAt(12) - '0');
    }
}
