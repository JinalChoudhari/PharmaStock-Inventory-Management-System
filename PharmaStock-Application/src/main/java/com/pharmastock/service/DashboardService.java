package com.pharmastock.service;

import com.pharmastock.entity.*;
import com.pharmastock.repository.*;
import com.pharmastock.util.Money;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.*;

@Service
public class DashboardService {
    private final MedicineRepository medicineRepository;
    private final BatchRepository batchRepository;
    private final SaleRepository saleRepository;
    private final SaleItemRepository saleItemRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final PaymentRepository paymentRepository;
    private final StockAdjustmentRepository adjustmentRepository;
    private final ActivityLogRepository activityLogRepository;
    private final ReturnRepository returnRepository;
    private final ProfileService profileService;

    public DashboardService(MedicineRepository medicineRepository, BatchRepository batchRepository, SaleRepository saleRepository,
                            SaleItemRepository saleItemRepository, PurchaseOrderRepository purchaseOrderRepository,
                            PaymentRepository paymentRepository, StockAdjustmentRepository adjustmentRepository,
                            ActivityLogRepository activityLogRepository, ReturnRepository returnRepository, ProfileService profileService) {
        this.medicineRepository = medicineRepository;
        this.batchRepository = batchRepository;
        this.saleRepository = saleRepository;
        this.saleItemRepository = saleItemRepository;
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.paymentRepository = paymentRepository;
        this.adjustmentRepository = adjustmentRepository;
        this.activityLogRepository = activityLogRepository;
        this.returnRepository = returnRepository;
        this.profileService = profileService;
    }

    /** Net sales = completed invoices minus refunds paid for approved customer returns. */
    private BigDecimal netSales(LocalDateTime from, LocalDateTime to) {
        BigDecimal gross = saleRepository.totalBetween(SaleStatus.COMPLETED, from, to);
        BigDecimal refunds = BigDecimal.ZERO;
        for (Payment p : paymentRepository.findByTypeBetween(PaymentType.REFUND, from, to)) {
            if (p.getReturnTransaction() != null) refunds = refunds.add(p.getAmount());
        }
        return Money.round(gross.subtract(refunds));
    }

    @Transactional(readOnly = true)
    public Map<String, Object> build(boolean staffView, Long userId) {
        Map<String, Object> m = new LinkedHashMap<>();
        LocalDate today = LocalDate.now();
        LocalDateTime dayStart = today.atStartOfDay();
        LocalDateTime dayEnd = today.plusDays(1).atStartOfDay();
        int nearDays = profileService.get().getExpiryAlertDays();

        Map<Long, Long> stock = new HashMap<>();
        for (Object[] row : batchRepository.saleableTotals(today)) stock.put((Long) row[0], ((Number) row[1]).longValue());
        int inStock = 0, low = 0, out = 0;
        long units = 0;
        Map<String, Integer> categoryCounts = new TreeMap<>();
        List<Medicine> medicines = medicineRepository.findByActiveTrueOrderByNameAsc();
        for (Medicine med : medicines) {
            long s = stock.getOrDefault(med.getId(), 0L);
            units += s;
            if (s <= 0) out++; else if (s <= med.getReorderLevel()) low++; else inStock++;
            String cat = med.getCategory() == null ? "Uncategorised" : med.getCategory().getName();
            categoryCounts.merge(cat, 1, Integer::sum);
        }
        m.put("totalMedicines", medicines.size());
        m.put("totalStock", units);
        m.put("lowStock", low);
        m.put("outOfStock", out);
        m.put("inStockCount", inStock);
        m.put("nearExpiry", batchRepository.countExpiringBetween(today, today.plusDays(nearDays)));
        m.put("expired", batchRepository.countExpiredWithStock(today));
        m.put("pendingPOs", purchaseOrderRepository.countByStatusIn(List.of(PurchaseStatus.PENDING, PurchaseStatus.PARTIALLY_RECEIVED)));
        m.put("pendingReturns", returnRepository.countByTypeAndStatus(ReturnType.CUSTOMER, ReturnStatus.PENDING));
        m.put("stockLabels", List.of("In stock", "Low stock", "Out of stock"));
        m.put("stockData", List.of(inStock, low, out));
        m.put("catLabels", new ArrayList<>(categoryCounts.keySet()));
        m.put("catData", new ArrayList<>(categoryCounts.values()));

        if (staffView) {
            m.put("todaySales", saleRepository.totalBetweenForUser(SaleStatus.COMPLETED, dayStart, dayEnd, userId));
            m.put("todayBills", saleRepository.countBetweenForUser(SaleStatus.COMPLETED, dayStart, dayEnd, userId));
            m.put("recentSales", saleRepository.findTop8ByCreatedByIdOrderByIdDesc(userId));
            return m;
        }

        m.put("todaySales", netSales(dayStart, dayEnd));
        m.put("todayBills", saleRepository.countBetween(SaleStatus.COMPLETED, dayStart, dayEnd));
        LocalDateTime monthStart = today.withDayOfMonth(1).atStartOfDay();
        m.put("monthRevenue", netSales(monthStart, dayEnd));

        List<String> labels = new ArrayList<>();
        List<BigDecimal> salesData = new ArrayList<>();
        List<BigDecimal> purchaseData = new ArrayList<>();
        YearMonth now = YearMonth.from(today);
        for (int i = 5; i >= 0; i--) {
            YearMonth ym = now.minusMonths(i);
            labels.add(ym.getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH) + " " + ym.getYear());
            salesData.add(netSales(ym.atDay(1).atStartOfDay(), ym.plusMonths(1).atDay(1).atStartOfDay()));
            BigDecimal purchased = BigDecimal.ZERO;
            for (PurchaseOrder po : purchaseOrderRepository.findByOrderDateBetweenOrderByIdDesc(ym.atDay(1), ym.atEndOfMonth())) {
                if (po.getStatus() != PurchaseStatus.DRAFT && po.getStatus() != PurchaseStatus.CANCELLED) purchased = purchased.add(po.getGrandTotal());
            }
            purchaseData.add(purchased);
        }
        m.put("monthLabels", labels);
        m.put("salesData", salesData);
        m.put("purchaseData", purchaseData);

        List<String> topLabels = new ArrayList<>();
        List<Long> topData = new ArrayList<>();
        for (Object[] row : saleItemRepository.topSelling(monthStart, dayEnd, PageRequest.of(0, 5))) {
            topLabels.add((String) row[1]);
            topData.add(((Number) row[2]).longValue());
        }
        m.put("topLabels", topLabels);
        m.put("topData", topData);

        m.put("recentSales", saleRepository.findTop8ByOrderByIdDesc());
        m.put("recentMedicines", medicineRepository.findTop5ByOrderByIdDesc());
        m.put("recentAdjustments", adjustmentRepository.findTop8ByOrderByIdDesc());
        m.put("recentLogs", activityLogRepository.findTop8ByOrderByIdDesc());
        List<PurchaseOrder> pos = purchaseOrderRepository.findAllByOrderByIdDesc();
        m.put("recentPurchases", pos.size() > 5 ? pos.subList(0, 5) : pos);
        return m;
    }
}
