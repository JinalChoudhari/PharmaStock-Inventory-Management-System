package com.pharmastock.service;

import com.pharmastock.dto.AdjustmentForm;
import com.pharmastock.dto.BatchForm;
import com.pharmastock.dto.StockSummaryRow;
import com.pharmastock.entity.*;
import com.pharmastock.exception.BusinessException;
import com.pharmastock.exception.ResourceNotFoundException;
import com.pharmastock.repository.*;
import com.pharmastock.util.Money;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class InventoryService {
    private final BatchRepository batchRepository;
    private final MedicineRepository medicineRepository;
    private final SupplierRepository supplierRepository;
    private final StockAdjustmentRepository adjustmentRepository;
    private final StockMovementRepository movementRepository;
    private final StockService stockService;
    private final UserService userService;
    private final AuditService auditService;
    private final NotificationService notificationService;
    private final SaleItemRepository saleItemRepository;

    public InventoryService(BatchRepository batchRepository, MedicineRepository medicineRepository,
                            SupplierRepository supplierRepository, StockAdjustmentRepository adjustmentRepository,
                            StockMovementRepository movementRepository, StockService stockService, UserService userService,
                            AuditService auditService, NotificationService notificationService,
                            SaleItemRepository saleItemRepository) {
        this.batchRepository = batchRepository;
        this.medicineRepository = medicineRepository;
        this.supplierRepository = supplierRepository;
        this.adjustmentRepository = adjustmentRepository;
        this.movementRepository = movementRepository;
        this.stockService = stockService;
        this.userService = userService;
        this.auditService = auditService;
        this.notificationService = notificationService;
        this.saleItemRepository = saleItemRepository;
    }

    // ---------- stock overview ----------

    /** One row per active medicine, derived from batch quantities (batch level is the source of truth). */
    @Transactional(readOnly = true)
    public List<StockSummaryRow> overview(String q, Long categoryId) {
        LocalDate today = LocalDate.now();
        Map<Long, int[]> agg = new HashMap<>(); // [saleable, expiredOnShelf, quarantined, damaged]
        Map<Long, BigDecimal> value = new HashMap<>();
        for (MedicineBatch b : batchRepository.findAll()) {
            int[] a = agg.computeIfAbsent(b.getMedicine().getId(), k -> new int[4]);
            if (b.isExpired()) a[1] += b.getSaleableQty(); else a[0] += b.getSaleableQty();
            a[2] += b.getQuarantinedQty();
            a[3] += b.getDamagedQty();
            if (!b.isExpired()) {
                value.merge(b.getMedicine().getId(), b.getPurchasePrice().multiply(BigDecimal.valueOf(b.getSaleableQty())), BigDecimal::add);
            }
        }
        List<StockSummaryRow> rows = new ArrayList<>();
        for (Medicine m : medicineRepository.search(q == null ? "" : q.trim(), categoryId == null ? 0L : categoryId, "", 1)) {
            int[] a = agg.getOrDefault(m.getId(), new int[4]);
            rows.add(new StockSummaryRow(m, a[0], a[1], a[2], a[3], Money.round(value.getOrDefault(m.getId(), BigDecimal.ZERO))));
        }
        return rows;
    }

    @Transactional(readOnly = true)
    public List<StockSummaryRow> lowStock() {
        return overview("", 0L).stream().filter(r -> "LOW".equals(r.getStatus())).toList();
    }

    @Transactional(readOnly = true)
    public List<StockSummaryRow> outOfStock() {
        return overview("", 0L).stream().filter(r -> "OUT".equals(r.getStatus())).toList();
    }

    @Transactional(readOnly = true)
    public BigDecimal stockValuation() {
        BigDecimal total = BigDecimal.ZERO;
        for (MedicineBatch b : batchRepository.findAll()) {
            if (!b.isExpired()) total = total.add(b.getPurchasePrice().multiply(BigDecimal.valueOf(b.getSaleableQty())));
        }
        return Money.round(total);
    }

    // ---------- batches ----------

    /** status: ALL, SALEABLE, NEAR, EXPIRED, QUARANTINED, EMPTY. */
    @Transactional(readOnly = true)
    public List<MedicineBatch> batches(String q, String status, int nearDays) {
        String needle = q == null ? "" : q.trim().toLowerCase();
        LocalDate today = LocalDate.now();
        List<MedicineBatch> result = new ArrayList<>();
        for (MedicineBatch b : batchRepository.findAllByOrderByExpiryDateAsc()) {
            if (!needle.isEmpty() && !(b.getMedicine().getName().toLowerCase().contains(needle)
                    || b.getBatchNumber().toLowerCase().contains(needle)
                    || b.getMedicine().getCode().toLowerCase().contains(needle))) continue;
            boolean keep = switch (status == null ? "ALL" : status) {
                case "SALEABLE" -> !b.isExpired() && b.getSaleableQty() > 0;
                case "NEAR" -> !b.isExpired() && b.getSaleableQty() > 0 && !b.getExpiryDate().isAfter(today.plusDays(nearDays));
                case "EXPIRED" -> b.isExpired();
                case "QUARANTINED" -> b.getQuarantinedQty() > 0;
                case "EMPTY" -> b.getSaleableQty() == 0 && b.getQuarantinedQty() == 0;
                default -> true;
            };
            if (keep) result.add(b);
        }
        return result;
    }

    @Transactional(readOnly = true)
    public MedicineBatch getBatch(Long id) {
        return batchRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Batch not found"));
    }

    @Transactional(readOnly = true)
    public List<MedicineBatch> batchesForMedicine(Long medicineId) {
        return batchRepository.findByMedicineIdOrderByExpiryDateAsc(medicineId);
    }

    @Transactional(readOnly = true)
    public List<MedicineBatch> batchesForSupplier(Long supplierId) {
        return batchRepository.findBySupplierIdOrderByExpiryDateAsc(supplierId);
    }

    @Transactional(readOnly = true)
    public List<SaleItem> batchSales(Long batchId) {
        return saleItemRepository.findByBatchIdOrderByIdDesc(batchId);
    }

    @Transactional(readOnly = true)
    public List<StockMovement> batchMovements(Long batchId) {
        return movementRepository.findByBatchIdOrderByIdDesc(batchId);
    }

    @Transactional(readOnly = true)
    public List<StockMovement> medicineMovements(Long medicineId, int limit) {
        return movementRepository.findByMedicineIdOrderByIdDesc(medicineId, PageRequest.of(0, limit));
    }

    @Transactional(readOnly = true)
    public List<StockMovement> movements(LocalDate from, LocalDate to, int limit) {
        return movementRepository.findBetween(from.atStartOfDay(), to.plusDays(1).atStartOfDay(), PageRequest.of(0, limit));
    }

    /** Registers a batch directly (opening stock). Received purchases create batches through PurchaseService. */
    @Transactional
    public MedicineBatch registerBatch(BatchForm f) {
        Medicine m = medicineRepository.findById(f.getMedicineId()).orElseThrow(() -> new BusinessException("Medicine not found"));
        if (!m.isActive()) throw new BusinessException("Medicine is inactive");
        Supplier supplier = null;
        if (f.getSupplierId() != null) {
            supplier = supplierRepository.findById(f.getSupplierId()).orElseThrow(() -> new BusinessException("Supplier not found"));
        }
        String batchNo = f.getBatchNumber().trim();
        if (f.getExpiryDate().isBefore(LocalDate.now())) throw new BusinessException("Cannot register a batch that is already expired");
        if (f.getManufacturingDate() != null && !f.getManufacturingDate().isBefore(f.getExpiryDate()))
            throw new BusinessException("Manufacturing date must be before the expiry date");
        Optional<MedicineBatch> dup = supplier == null
                ? batchRepository.findDuplicateNoSupplier(m.getId(), batchNo)
                : batchRepository.findDuplicate(m.getId(), supplier.getId(), batchNo);
        if (dup.isPresent()) throw new BusinessException("Batch " + batchNo + " already exists for this medicine and supplier");

        MedicineBatch b = new MedicineBatch();
        b.setMedicine(m);
        b.setSupplier(supplier);
        b.setBatchNumber(batchNo);
        b.setManufacturingDate(f.getManufacturingDate());
        b.setExpiryDate(f.getExpiryDate());
        b.setPurchasePrice(f.getPurchasePrice());
        b.setSellingPrice(f.getSellingPrice());
        b.setQuantityReceived(f.getQuantity());
        b.setSaleableQty(f.getQuantity());
        b = batchRepository.save(b);
        stockService.record(b, f.getQuantity(), MovementType.OPENING_STOCK, "BATCH", b.getId(), "Batch registered manually");
        auditService.log("BATCH_CREATE", "Registered batch " + batchNo + " of " + m.getName() + " (" + f.getQuantity() + " units)", "batch:" + b.getId());
        return b;
    }

    // ---------- adjustments ----------

    @Transactional(readOnly = true)
    public List<StockAdjustment> recentAdjustments() {
        return adjustmentRepository.findTop200ByOrderByIdDesc();
    }

    @Transactional
    public StockAdjustment adjust(AdjustmentForm f) {
        MedicineBatch b = batchRepository.lockById(f.getBatchId()).orElseThrow(() -> new BusinessException("Batch not found"));
        int q = f.getQuantity();
        int delta;
        MovementType mt;
        switch (f.getType()) {
            case INCREASE -> {
                if (b.isExpired()) throw new BusinessException("Cannot add saleable stock to an expired batch");
                b.setSaleableQty(b.getSaleableQty() + q);
                delta = q;
                mt = MovementType.ADJUSTMENT_IN;
            }
            case DECREASE -> {
                requireSaleable(b, q);
                b.setSaleableQty(b.getSaleableQty() - q);
                delta = -q;
                mt = MovementType.ADJUSTMENT_OUT;
            }
            case DAMAGED -> {
                requireSaleable(b, q);
                b.setSaleableQty(b.getSaleableQty() - q);
                b.setDamagedQty(b.getDamagedQty() + q);
                delta = -q;
                mt = MovementType.DAMAGED;
            }
            case EXPIRED_WRITE_OFF -> {
                requireSaleable(b, q);
                b.setSaleableQty(b.getSaleableQty() - q);
                b.setExpiredQty(b.getExpiredQty() + q);
                delta = -q;
                mt = MovementType.EXPIRED_WRITE_OFF;
            }
            case QUARANTINE -> {
                requireSaleable(b, q);
                b.setSaleableQty(b.getSaleableQty() - q);
                b.setQuarantinedQty(b.getQuarantinedQty() + q);
                delta = -q;
                mt = MovementType.QUARANTINED;
            }
            case RELEASE -> {
                if (b.getQuarantinedQty() < q) throw new BusinessException("Only " + b.getQuarantinedQty() + " units are quarantined");
                if (b.isExpired()) throw new BusinessException("Expired stock cannot be released to saleable");
                b.setQuarantinedQty(b.getQuarantinedQty() - q);
                b.setSaleableQty(b.getSaleableQty() + q);
                delta = q;
                mt = MovementType.QUARANTINE_RELEASED;
            }
            case DISPOSE_QUARANTINED -> {
                if (b.getQuarantinedQty() < q) throw new BusinessException("Only " + b.getQuarantinedQty() + " units are quarantined");
                b.setQuarantinedQty(b.getQuarantinedQty() - q);
                b.setDamagedQty(b.getDamagedQty() + q);
                delta = 0;
                mt = MovementType.DISPOSED;
            }
            default -> throw new BusinessException("Unsupported adjustment type");
        }
        StockAdjustment adj = new StockAdjustment();
        adj.setBatch(b);
        adj.setMedicine(b.getMedicine());
        adj.setType(f.getType());
        adj.setQuantity(q);
        adj.setReason(f.getReason().trim());
        adj.setPerformedBy(userService.current());
        adj = adjustmentRepository.save(adj);
        stockService.record(b, delta, mt, "ADJUSTMENT", adj.getId(), f.getType().getLabel() + ": " + adj.getReason());
        String desc = f.getType().getLabel() + " - " + q + " units of " + b.getMedicine().getName() + " batch " + b.getBatchNumber() + ". Reason: " + adj.getReason();
        auditService.log("STOCK_ADJUSTMENT", desc, "adjustment:" + adj.getId());
        notificationService.notifyRoles(Set.of("ADMIN", "MANAGER"), NotificationType.STOCK_ADJUSTMENT, NotificationPriority.MEDIUM,
                "Stock adjustment", desc + " (by " + adj.getPerformedBy().getFullName() + ")", "/inventory/adjustments", null);
        notificationService.checkStockLevel(b.getMedicine());
        return adj;
    }

    private void requireSaleable(MedicineBatch b, int q) {
        if (b.getSaleableQty() < q) {
            throw new BusinessException("Only " + b.getSaleableQty() + " saleable units in batch " + b.getBatchNumber() + "; stock cannot become negative");
        }
    }
}
