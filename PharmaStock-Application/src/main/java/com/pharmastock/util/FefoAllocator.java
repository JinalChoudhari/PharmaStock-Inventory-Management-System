package com.pharmastock.util;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** First-Expiry-First-Out allocation across batches. Expired or empty batches are never used. */
public final class FefoAllocator {

    public record Slot(Long batchId, LocalDate expiry, int available) {}

    public record Allocation(Long batchId, int quantity) {}

    private FefoAllocator() {}

    public static int totalAvailable(List<Slot> slots, LocalDate today) {
        int total = 0;
        for (Slot s : slots) {
            if (!s.expiry().isBefore(today) && s.available() > 0) total += s.available();
        }
        return total;
    }

    /**
     * Allocates up to {@code quantity} units, earliest expiry first. The caller must compare the
     * allocated total with the requested quantity to detect insufficient stock.
     */
    public static List<Allocation> allocate(List<Slot> slots, int quantity, LocalDate today) {
        List<Slot> sorted = new ArrayList<>(slots);
        sorted.sort(Comparator.comparing(Slot::expiry));
        List<Allocation> result = new ArrayList<>();
        int remaining = quantity;
        for (Slot s : sorted) {
            if (remaining <= 0) break;
            if (s.expiry().isBefore(today) || s.available() <= 0) continue;
            int take = Math.min(remaining, s.available());
            result.add(new Allocation(s.batchId(), take));
            remaining -= take;
        }
        return result;
    }

    public static int allocatedTotal(List<Allocation> allocations) {
        return allocations.stream().mapToInt(Allocation::quantity).sum();
    }
}
