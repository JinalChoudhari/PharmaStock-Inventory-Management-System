package com.pharmastock.service;

import com.pharmastock.dto.ReportData;
import com.pharmastock.dto.ReportFilter;
import com.pharmastock.dto.ReportKey;
import com.pharmastock.dto.StockSummaryRow;
import com.pharmastock.entity.*;
import com.pharmastock.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.*;

/** Builds every report as generic tabular data (shown in HTML and exported to PDF / Excel). */
@Service
public class ReportService {
    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm");

    private final InventoryService inventoryService;
    private final SaleRepository saleRepository;
    private final SaleItemRepository saleItemRepository;
    private final PaymentRepository paymentRepository;
    private final ReturnRepository returnRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;

    public ReportService(InventoryService inventoryService, SaleRepository saleRepository, SaleItemRepository saleItemRepository,
                         PaymentRepository paymentRepository, ReturnRepository returnRepository,
                         PurchaseOrderRepository purchaseOrderRepository) {
        this.inventoryService = inventoryService;
        this.saleRepository = saleRepository;
        this.saleItemRepository = saleItemRepository;
        this.paymentRepository = paymentRepository;
        this.returnRepository = returnRepository;
        this.purchaseOrderRepository = purchaseOrderRepository;
    }

    private static String n(BigDecimal v) {
        return (v == null ? BigDecimal.ZERO : v).setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
    }

    private static String range(ReportFilter f) {
        return f.getFrom() + " to " + f.getTo();
    }

    private static boolean inCategory(Medicine m, Long categoryId) {
        return categoryId == null || categoryId == 0L || (m.getCategory() != null && m.getCategory().getId().equals(categoryId));
    }

    private static String catName(Medicine m) {
        return m.getCategory() == null ? "-" : m.getCategory().getName();
    }

    @Transactional(readOnly = true)
    public ReportData build(ReportKey key, ReportFilter f) {
        return switch (key) {
            case CURRENT_STOCK -> stockReport(key.getLabel(), f, null);
            case LOW_STOCK -> stockReport(key.getLabel(), f, "LOW");
            case OUT_OF_STOCK -> stockReport(key.getLabel(), f, "OUT");
            case BATCH_STOCK -> batchReport(f);
            case EXPIRY -> expiryReport(f, false);
            case EXPIRED_STOCK -> expiryReport(f, true);
            case STOCK_MOVEMENT -> movementReport(f);
            case STOCK_VALUATION -> valuationReport(f);
            case SALES_SUMMARY -> salesSummary(f);
            case MEDICINE_SALES -> medicineSales(f, false);
            case CATEGORY_SALES -> categorySales(f);
            case TOP_SELLING -> medicineSales(f, true);
            case PAYMENT_METHOD -> paymentMethod(f);
            case RETURNS -> returnsReport(f);
            case SUPPLIER_PURCHASES -> supplierPurchases(f);
            case PURCHASE_HISTORY -> purchaseHistory(f);
            case PENDING_PO -> pendingPurchases();
            case PURCHASE_PAYMENTS -> purchasePayments(f);
        };
    }

    // ---------------- inventory ----------------

    private ReportData stockReport(String title, ReportFilter f, String statusFilter) {
        ReportData r = new ReportData(title, "As of " + LocalDate.now(),
                List.of("Code", "Medicine", "Category", "Saleable", "Expired on shelf", "Quarantined", "Damaged", "Reorder level", "Status"));
        long total = 0;
        for (StockSummaryRow row : inventoryService.overview(f.getQ(), f.getCategoryId())) {
            if (statusFilter != null && !statusFilter.equals(row.getStatus())) continue;
            Medicine m = row.getMedicine();
            r.addRow(m.getCode(), m.getName(), catName(m), row.getSaleable(), row.getExpiredOnShelf(), row.getQuarantined(),
                    row.getDamaged(), m.getReorderLevel(), row.getStatus());
            total += row.getSaleable();
        }
        r.setFooter(List.of("", "Total saleable units", "", String.valueOf(total), "", "", "", "", ""));
        return r;
    }

    private ReportData batchReport(ReportFilter f) {
        ReportData r = new ReportData("Batch-wise Stock", "As of " + LocalDate.now(),
                List.of("Medicine", "Batch", "Supplier", "Mfg", "Expiry", "Days left", "Saleable", "Quarantined", "Damaged", "Cost", "Price"));
        for (MedicineBatch b : inventoryService.batches(f.getQ(), "ALL", 90)) {
            if (!inCategory(b.getMedicine(), f.getCategoryId())) continue;
            if (f.getSupplierId() != 0L && (b.getSupplier() == null || !b.getSupplier().getId().equals(f.getSupplierId()))) continue;
            r.addRow(b.getMedicine().getName(), b.getBatchNumber(), b.getSupplier() == null ? "-" : b.getSupplier().getName(),
                    b.getManufacturingDate() == null ? "-" : b.getManufacturingDate(), b.getExpiryDate(), b.getDaysToExpiry(),
                    b.getSaleableQty(), b.getQuarantinedQty(), b.getDamagedQty(), n(b.getPurchasePrice()), n(b.getSellingPrice()));
        }
        return r;
    }

    private ReportData expiryReport(ReportFilter f, boolean expiredOnly) {
        ReportData r = new ReportData(expiredOnly ? "Expired Stock" : "Near-expiry Stock",
                expiredOnly ? "Expired batches still holding units" : "Batches expiring within " + f.getDays() + " days",
                List.of("Medicine", "Batch", "Supplier", "Expiry", "Days left", "Saleable (blocked if expired)", "Quarantined", "Stock cost"));
        List<MedicineBatch> source = expiredOnly ? inventoryService.batches(f.getQ(), "EXPIRED", 0) : inventoryService.batches(f.getQ(), "NEAR", f.getDays());
        BigDecimal cost = BigDecimal.ZERO;
        for (MedicineBatch b : source) {
            if (!inCategory(b.getMedicine(), f.getCategoryId())) continue;
            int units = b.getSaleableQty() + b.getQuarantinedQty();
            if (expiredOnly && units == 0) continue;
            BigDecimal value = b.getPurchasePrice().multiply(BigDecimal.valueOf(units));
            cost = cost.add(value);
            r.addRow(b.getMedicine().getName(), b.getBatchNumber(), b.getSupplier() == null ? "-" : b.getSupplier().getName(),
                    b.getExpiryDate(), b.getDaysToExpiry(), b.getSaleableQty(), b.getQuarantinedQty(), n(value));
        }
        r.setFooter(List.of("Total", "", "", "", "", "", "", n(cost)));
        return r;
    }

    private ReportData movementReport(ReportFilter f) {
        ReportData r = new ReportData("Stock Movement", range(f),
                List.of("Date", "Medicine", "Batch", "Type", "Qty change", "Balance", "Reference", "User", "Note"));
        String needle = f.getQ().toLowerCase();
        for (StockMovement m : inventoryService.movements(f.getFrom(), f.getTo(), 2000)) {
            if (!needle.isEmpty() && !m.getMedicine().getName().toLowerCase().contains(needle)) continue;
            if (!inCategory(m.getMedicine(), f.getCategoryId())) continue;
            r.addRow(m.getCreatedAt().format(DT), m.getMedicine().getName(), m.getBatch() == null ? "-" : m.getBatch().getBatchNumber(),
                    m.getType(), m.getQuantity(), m.getBalanceAfter(), m.getReferenceType() == null ? "" : m.getReferenceType() + " #" + m.getReferenceId(),
                    m.getPerformedBy() == null ? "" : m.getPerformedBy().getUsername(), m.getNote() == null ? "" : m.getNote());
        }
        return r;
    }

    private ReportData valuationReport(ReportFilter f) {
        ReportData r = new ReportData("Stock Valuation", "Saleable, non-expired stock as of " + LocalDate.now() + " (amounts in INR)",
                List.of("Code", "Medicine", "Category", "Saleable units", "Value at cost", "Value at selling price"));
        Map<Long, BigDecimal[]> values = new HashMap<>();
        Map<Long, Integer> units = new HashMap<>();
        Map<Long, Medicine> meds = new LinkedHashMap<>();
        for (MedicineBatch b : inventoryService.batches(f.getQ(), "SALEABLE", 0)) {
            Medicine m = b.getMedicine();
            if (!inCategory(m, f.getCategoryId())) continue;
            meds.put(m.getId(), m);
            BigDecimal[] v = values.computeIfAbsent(m.getId(), k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
            BigDecimal q = BigDecimal.valueOf(b.getSaleableQty());
            v[0] = v[0].add(b.getPurchasePrice().multiply(q));
            v[1] = v[1].add(b.getSellingPrice().multiply(q));
            units.merge(m.getId(), b.getSaleableQty(), Integer::sum);
        }
        BigDecimal tc = BigDecimal.ZERO, tr = BigDecimal.ZERO;
        long tu = 0;
        List<Medicine> sorted = new ArrayList<>(meds.values());
        sorted.sort(Comparator.comparing(Medicine::getName));
        for (Medicine m : sorted) {
            BigDecimal[] v = values.get(m.getId());
            r.addRow(m.getCode(), m.getName(), catName(m), units.get(m.getId()), n(v[0]), n(v[1]));
            tc = tc.add(v[0]);
            tr = tr.add(v[1]);
            tu += units.get(m.getId());
        }
        r.setFooter(List.of("", "Total", "", String.valueOf(tu), n(tc), n(tr)));
        return r;
    }

    // ---------------- sales ----------------

    private static LocalDateTime start(ReportFilter f) { return f.getFrom().atStartOfDay(); }
    private static LocalDateTime end(ReportFilter f) { return f.getTo().plusDays(1).atStartOfDay(); }

    private ReportData salesSummary(ReportFilter f) {
        String period = f.getPeriod();
        ReportData r = new ReportData("Sales Summary (" + period.toLowerCase() + ")", range(f) + " - completed invoices, amounts in INR",
                List.of("Period", "Invoices", "Subtotal", "Discount", "Tax", "Total"));
        Map<String, BigDecimal[]> groups = new TreeMap<>();
        Map<String, Integer> counts = new HashMap<>();
        for (Sale s : saleRepository.findBetween(start(f), end(f))) {
            if (s.getStatus() != SaleStatus.COMPLETED) continue;
            LocalDate d = s.getSaleDate().toLocalDate();
            String key = switch (period) {
                case "WEEKLY" -> "Week of " + d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                case "MONTHLY" -> YearMonth.from(d).toString();
                default -> d.toString();
            };
            BigDecimal[] g = groups.computeIfAbsent(key, k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
            g[0] = g[0].add(s.getSubtotal());
            g[1] = g[1].add(s.getDiscountAmount());
            g[2] = g[2].add(s.getTaxAmount());
            g[3] = g[3].add(s.getGrandTotal());
            counts.merge(key, 1, Integer::sum);
        }
        BigDecimal[] t = {BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO};
        int totalCount = 0;
        for (Map.Entry<String, BigDecimal[]> e : groups.entrySet()) {
            BigDecimal[] g = e.getValue();
            r.addRow(e.getKey(), counts.get(e.getKey()), n(g[0]), n(g[1]), n(g[2]), n(g[3]));
            for (int i = 0; i < 4; i++) t[i] = t[i].add(g[i]);
            totalCount += counts.get(e.getKey());
        }
        r.setFooter(List.of("Total", String.valueOf(totalCount), n(t[0]), n(t[1]), n(t[2]), n(t[3])));
        return r;
    }

    private ReportData medicineSales(ReportFilter f, boolean top) {
        ReportData r = new ReportData(top ? "Top-selling Medicines" : "Medicine-wise Sales", range(f) + " - net of returned units, amounts in INR",
                List.of("Medicine", "Category", "Units sold", "Revenue"));
        Map<Long, Object[]> map = new LinkedHashMap<>(); // [Medicine, units, revenue]
        for (SaleItem i : saleItemRepository.completedBetween(start(f), end(f))) {
            Medicine m = i.getMedicine();
            if (!inCategory(m, f.getCategoryId())) continue;
            if (!f.getQ().isEmpty() && !m.getName().toLowerCase().contains(f.getQ().toLowerCase())) continue;
            Object[] a = map.computeIfAbsent(m.getId(), k -> new Object[]{m, 0L, BigDecimal.ZERO});
            a[1] = (Long) a[1] + (i.getQuantity() - i.getReturnedQty());
            a[2] = ((BigDecimal) a[2]).add(i.getLineTotal());
        }
        List<Object[]> list = new ArrayList<>(map.values());
        if (top) list.sort((x, y) -> Long.compare((Long) y[1], (Long) x[1]));
        else list.sort(Comparator.comparing(x -> ((Medicine) x[0]).getName()));
        int count = 0;
        BigDecimal rev = BigDecimal.ZERO;
        long units = 0;
        for (Object[] a : list) {
            if (top && count >= 20) break;
            Medicine m = (Medicine) a[0];
            r.addRow(m.getName(), catName(m), a[1], n((BigDecimal) a[2]));
            rev = rev.add((BigDecimal) a[2]);
            units += (Long) a[1];
            count++;
        }
        r.setFooter(List.of("Total", "", String.valueOf(units), n(rev)));
        return r;
    }

    private ReportData categorySales(ReportFilter f) {
        ReportData r = new ReportData("Category-wise Sales", range(f) + " - amounts in INR", List.of("Category", "Units sold", "Revenue"));
        Map<String, Object[]> map = new TreeMap<>();
        for (SaleItem i : saleItemRepository.completedBetween(start(f), end(f))) {
            if (!inCategory(i.getMedicine(), f.getCategoryId())) continue;
            Object[] a = map.computeIfAbsent(catName(i.getMedicine()), k -> new Object[]{0L, BigDecimal.ZERO});
            a[0] = (Long) a[0] + (i.getQuantity() - i.getReturnedQty());
            a[1] = ((BigDecimal) a[1]).add(i.getLineTotal());
        }
        BigDecimal rev = BigDecimal.ZERO;
        long units = 0;
        for (Map.Entry<String, Object[]> e : map.entrySet()) {
            r.addRow(e.getKey(), e.getValue()[0], n((BigDecimal) e.getValue()[1]));
            rev = rev.add((BigDecimal) e.getValue()[1]);
            units += (Long) e.getValue()[0];
        }
        r.setFooter(List.of("Total", String.valueOf(units), n(rev)));
        return r;
    }

    private ReportData paymentMethod(ReportFilter f) {
        ReportData r = new ReportData("Payment-method Report", range(f) + " - amounts in INR",
                List.of("Payment method", "Collected", "Refunded", "Net"));
        Map<PaymentMethod, BigDecimal[]> map = new EnumMap<>(PaymentMethod.class);
        for (Payment p : paymentRepository.findByTypeBetween(PaymentType.SALE, start(f), end(f))) {
            BigDecimal[] v = map.computeIfAbsent(p.getMethod(), k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
            v[0] = v[0].add(p.getAmount());
        }
        for (Payment p : paymentRepository.findByTypeBetween(PaymentType.REFUND, start(f), end(f))) {
            BigDecimal[] v = map.computeIfAbsent(p.getMethod(), k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
            v[1] = v[1].add(p.getAmount());
        }
        BigDecimal tc = BigDecimal.ZERO, tr = BigDecimal.ZERO;
        for (Map.Entry<PaymentMethod, BigDecimal[]> e : map.entrySet()) {
            BigDecimal[] v = e.getValue();
            r.addRow(e.getKey().getLabel(), n(v[0]), n(v[1]), n(v[0].subtract(v[1])));
            tc = tc.add(v[0]);
            tr = tr.add(v[1]);
        }
        r.setFooter(List.of("Total", n(tc), n(tr), n(tc.subtract(tr))));
        return r;
    }

    private ReportData returnsReport(ReportFilter f) {
        ReportData r = new ReportData("Returns Report", range(f) + " - amounts in INR",
                List.of("Return no.", "Type", "Date", "Invoice / Supplier", "Status", "Amount", "Reason"));
        BigDecimal total = BigDecimal.ZERO;
        for (ReturnTransaction t : returnRepository.findBetween(start(f), end(f))) {
            if (t.getStatus() == ReturnStatus.REJECTED) continue;
            String ref = t.getType() == ReturnType.CUSTOMER ? (t.getSale() == null ? "" : t.getSale().getInvoiceNumber())
                    : (t.getSupplier() == null ? "" : t.getSupplier().getName());
            r.addRow(t.getReturnNumber(), t.getType(), t.getCreatedAt().format(DT), ref, t.getStatus(), n(t.getRefundAmount()), t.getReason());
            total = total.add(t.getRefundAmount());
        }
        r.setFooter(List.of("Total", "", "", "", "", n(total), ""));
        return r;
    }

    // ---------------- purchases ----------------

    private boolean supplierMatches(PurchaseOrder po, ReportFilter f) {
        return f.getSupplierId() == 0L || po.getSupplier().getId().equals(f.getSupplierId());
    }

    private ReportData supplierPurchases(ReportFilter f) {
        ReportData r = new ReportData("Supplier-wise Purchases", range(f) + " - confirmed orders, amounts in INR",
                List.of("Supplier", "Orders", "Total purchases", "Paid", "Balance"));
        Map<String, Object[]> map = new TreeMap<>();
        for (PurchaseOrder po : purchaseOrderRepository.findByOrderDateBetweenOrderByIdDesc(f.getFrom(), f.getTo())) {
            if (po.getStatus() == PurchaseStatus.DRAFT || po.getStatus() == PurchaseStatus.CANCELLED || !supplierMatches(po, f)) continue;
            Object[] a = map.computeIfAbsent(po.getSupplier().getName(), k -> new Object[]{0, BigDecimal.ZERO, BigDecimal.ZERO});
            a[0] = (Integer) a[0] + 1;
            a[1] = ((BigDecimal) a[1]).add(po.getGrandTotal());
            a[2] = ((BigDecimal) a[2]).add(po.getPaidAmount());
        }
        BigDecimal tt = BigDecimal.ZERO, tp = BigDecimal.ZERO;
        int orders = 0;
        for (Map.Entry<String, Object[]> e : map.entrySet()) {
            BigDecimal t = (BigDecimal) e.getValue()[1], p = (BigDecimal) e.getValue()[2];
            r.addRow(e.getKey(), e.getValue()[0], n(t), n(p), n(t.subtract(p)));
            tt = tt.add(t);
            tp = tp.add(p);
            orders += (Integer) e.getValue()[0];
        }
        r.setFooter(List.of("Total", String.valueOf(orders), n(tt), n(tp), n(tt.subtract(tp))));
        return r;
    }

    private ReportData purchaseHistory(ReportFilter f) {
        ReportData r = new ReportData("Purchase History", range(f) + " - amounts in INR",
                List.of("PO number", "Date", "Supplier", "Status", "Supplier invoice", "Total", "Paid", "Balance"));
        for (PurchaseOrder po : purchaseOrderRepository.findByOrderDateBetweenOrderByIdDesc(f.getFrom(), f.getTo())) {
            if (!supplierMatches(po, f)) continue;
            r.addRow(po.getPoNumber(), po.getOrderDate(), po.getSupplier().getName(), po.getStatus().getLabel(),
                    po.getSupplierInvoiceNumber() == null ? "" : po.getSupplierInvoiceNumber(), n(po.getGrandTotal()), n(po.getPaidAmount()), n(po.getBalance()));
        }
        return r;
    }

    private ReportData pendingPurchases() {
        ReportData r = new ReportData("Pending Purchase Orders", "Orders awaiting receipt as of " + LocalDate.now(),
                List.of("PO number", "Date", "Supplier", "Status", "Expected", "Units pending", "Total"));
        for (PurchaseOrder po : purchaseOrderRepository.findByStatusInOrderByIdDesc(List.of(PurchaseStatus.PENDING, PurchaseStatus.PARTIALLY_RECEIVED))) {
            int pending = po.getItems().stream().mapToInt(PurchaseItem::getRemaining).sum();
            r.addRow(po.getPoNumber(), po.getOrderDate(), po.getSupplier().getName(), po.getStatus().getLabel(),
                    po.getExpectedDate() == null ? "-" : po.getExpectedDate(), pending, n(po.getGrandTotal()));
        }
        return r;
    }

    private ReportData purchasePayments(ReportFilter f) {
        ReportData r = new ReportData("Purchase Payments", range(f) + " - amounts in INR",
                List.of("Date", "PO number", "Supplier", "Amount", "Method", "Reference"));
        BigDecimal total = BigDecimal.ZERO;
        for (Payment p : paymentRepository.findByTypeBetween(PaymentType.PURCHASE, start(f), end(f))) {
            PurchaseOrder po = p.getPurchaseOrder();
            if (po != null && !supplierMatches(po, f)) continue;
            r.addRow(p.getPaidAt().format(DT), po == null ? "" : po.getPoNumber(), po == null ? "" : po.getSupplier().getName(),
                    n(p.getAmount()), p.getMethod().getLabel(), p.getReference() == null ? "" : p.getReference());
            total = total.add(p.getAmount());
        }
        r.setFooter(List.of("Total", "", "", n(total), "", ""));
        return r;
    }
}
