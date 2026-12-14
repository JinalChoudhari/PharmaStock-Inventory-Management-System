package com.pharmastock.util;

import com.pharmastock.util.FefoAllocator.Allocation;
import com.pharmastock.util.FefoAllocator.Slot;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FefoAllocatorTest {
    private final LocalDate today = LocalDate.of(2026, 6, 15);

    @Test
    void sellsEarliestExpiryFirst() {
        List<Slot> slots = List.of(
                new Slot(1L, today.plusDays(300), 100),
                new Slot(2L, today.plusDays(20), 100));
        List<Allocation> result = FefoAllocator.allocate(slots, 30, today);
        assertEquals(1, result.size());
        assertEquals(2L, (long) result.get(0).batchId());
        assertEquals(30, result.get(0).quantity());
    }

    @Test
    void splitsAcrossBatchesWhenEarliestIsNotEnough() {
        List<Slot> slots = List.of(
                new Slot(1L, today.plusDays(300), 100),
                new Slot(2L, today.plusDays(20), 10));
        List<Allocation> result = FefoAllocator.allocate(slots, 25, today);
        assertEquals(2, result.size());
        assertEquals(2L, (long) result.get(0).batchId());
        assertEquals(10, result.get(0).quantity());
        assertEquals(1L, (long) result.get(1).batchId());
        assertEquals(15, result.get(1).quantity());
        assertEquals(25, FefoAllocator.allocatedTotal(result));
    }

    @Test
    void neverUsesExpiredOrEmptyBatches() {
        List<Slot> slots = List.of(
                new Slot(1L, today.minusDays(1), 500),
                new Slot(2L, today.plusDays(10), 0),
                new Slot(3L, today.plusDays(50), 5));
        List<Allocation> result = FefoAllocator.allocate(slots, 10, today);
        assertEquals(1, result.size());
        assertEquals(3L, (long) result.get(0).batchId());
        assertEquals(5, FefoAllocator.allocatedTotal(result));          // short -> caller rejects the sale
        assertEquals(5, FefoAllocator.totalAvailable(slots, today));
    }

    @Test
    void batchExpiringTodayIsStillSaleable() {
        List<Slot> slots = List.of(new Slot(1L, today, 4));
        assertEquals(4, FefoAllocator.allocatedTotal(FefoAllocator.allocate(slots, 4, today)));
    }

    @Test
    void emptyStockAllocatesNothing() {
        assertTrue(FefoAllocator.allocate(List.of(), 5, today).isEmpty());
    }
}
