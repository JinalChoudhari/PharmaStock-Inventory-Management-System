package com.pharmastock.service;

import com.pharmastock.dto.PurchaseForm;
import com.pharmastock.dto.ReceiveForm;
import com.pharmastock.entity.*;
import com.pharmastock.exception.BusinessException;
import com.pharmastock.exception.ResourceNotFoundException;
import com.pharmastock.repository.*;
import com.pharmastock.util.BillCalculator;
import com.pharmastock.util.Money;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class PurchaseService {
    private final PurchaseOrderRepository orderRepository;
    private final SupplierRepository supplierRepository;
    private final MedicineRepository medicineRepository;
    private final BatchRepository batchRepository;
    private final PaymentRepository paymentRepository;
    private final ProfileService profileService;
    private final StockService stockService;
    private final UserService userService;
    private final AuditService auditService;
    private final NotificationService notificationService;

    public PurchaseService(PurchaseOrderRepository orderRepository, SupplierRepository supplierRepository,
                           MedicineRepository medicineRepository, BatchRepository batchRepository,
                           PaymentRepository paymentRepository, ProfileService profileService, StockService stockService,
                           UserService userService, AuditService auditService, NotificationService notificationService) {
        this.orderRepository = orderRepository;
        this.supplierRepository = supplierRepository;
        this.medicineRepository = medicineRepository;
        this.batchRepository = batchRepository;
        this.paymentRepository = paymentRepository;
        this.profileService = profileService;
        this.stockService = stockService;
        this.userService = userService;
        this.auditService = auditService;
        this.notificationService = notificationService;
    }

    @Transactional(readOnly = true)
    public List<PurchaseOrder> list(PurchaseStatus status, Long supplierId) {
        List<PurchaseOrder> base = supplierId != null
                ? orderRepository.findBySupplierIdOrderByIdDesc(supplierId)
                : (status != null ? orderRepository.findByStatusOrderByIdDesc(status) : orderRepository.findAllByOrderByIdDesc());
        if (supplierId != null && status != null) {
            return base.stream().filter(p -> p.getStatus() == status).toList();
        }
        return base;
    }

    @Transactional(readOnly = true)
    public PurchaseOrder get(Long id) {
        PurchaseOrder po = orderRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Purchase order not found"));
        po.getItems().size(); // initialise lazy collection
        return po;
    }

    @Transactional(readOnly = true)
    public List<Payment> payments(Long poId) {
        return paymentRepository.findByPurchaseOrderIdOrderByIdDesc(poId);
    }

    @Transactional(readOnly = true)
    public long pendingCount() {
        return orderRepository.countByStatusIn(List.of(PurchaseStatus.PENDING, PurchaseStatus.PARTIALLY_RECEIVED));
    }

    public PurchaseForm toForm(PurchaseOrder po) {
        PurchaseForm f = new PurchaseForm();
        f.setId(po.getId());
        f.setSupplierId(po.getSupplier().getId());
        f.setExpectedDate(po.getExpectedDate());
        f.setSupplierInvoiceNumber(po.getSupplierInvoiceNumber());
        f.setNotes(po.getNotes());
        for (PurchaseItem i : po.getItems()) {
            PurchaseForm.Item it = new PurchaseForm.Item();
            it.setMedicineId(i.getMedicine().getId());
            it.setQuantity(i.getQuantityOrdered());
            it.setUnitPrice(i.getUnitPrice());
            it.setDiscountPercent(i.getDiscountPercent());
            it.setTaxRate(i.getTaxRate());
            f.getItems().add(it);
        }
        return f;
    }

    @Transactional
    public PurchaseOrder save(PurchaseForm f) {
        Supplier supplier = supplierRepository.findById(f.getSupplierId()).orElseThrow(() -> new BusinessException("Supplier not found"));
        if (!supplier.isActive()) throw new BusinessException("Supplier is inactive");
        PurchaseOrder po;
        boolean created = f.getId() == null;
        if (created) {
            po = new PurchaseOrder();
            po.setPoNumber(profileService.nextPoNumber());
            po.setOrderDate(LocalDate.now());
            po.setCreatedBy(userService.current());
        } else {
            po = get(f.getId());
            if (!po.isEditable()) throw new BusinessException("Only draft purchase orders can be edited");
        }
        po.setSupplier(supplier);
        po.setExpectedDate(f.getExpectedDate());
        po.setSupplierInvoiceNumber(blankToNull(f.getSupplierInvoiceNumber()));
        po.setNotes(blankToNull(f.getNotes()));

        List<PurchaseForm.Item> lines = f.getItems().stream().filter(i -> i != null && i.getMedicineId() != null).toList();
        if (lines.isEmpty()) throw new BusinessException("Add at least one medicine to the purchase order");
        po.getItems().clear();
        Set<Long> seen = new HashSet<>();
        BigDecimal subtotal = BigDecimal.ZERO, discount = BigDecimal.ZERO, tax = BigDecimal.ZERO, grand = BigDecimal.ZERO;
        for (PurchaseForm.Item line : lines) {
            Medicine m = medicineRepository.findById(line.getMedicineId()).orElseThrow(() -> new BusinessException("Medicine not found"));
            if (!seen.add(m.getId())) throw new BusinessException(m.getName() + " is listed more than once");
            if (line.getQuantity() == null || line.getQuantity() < 1) throw new BusinessException("Quantity for " + m.getName() + " must be at least 1");
            if (line.getUnitPrice() == null || line.getUnitPrice().compareTo(BigDecimal.ZERO) < 0) throw new BusinessException("Invalid price for " + m.getName());
            BigDecimal disc = line.getDiscountPercent() == null ? BigDecimal.ZERO : line.getDiscountPercent();
            BigDecimal taxRate = line.getTaxRate() == null ? m.getTaxRate() : line.getTaxRate();
            if (disc.compareTo(BigDecimal.ZERO) < 0 || disc.compareTo(Money.HUNDRED) > 0) throw new BusinessException("Discount for " + m.getName() + " must be 0-100%");
            if (taxRate.compareTo(BigDecimal.ZERO) < 0 || taxRate.compareTo(Money.HUNDRED) > 0) throw new BusinessException("Tax for " + m.getName() + " must be 0-100%");
            BillCalculator.Line calc = BillCalculator.calculate(line.getUnitPrice(), line.getQuantity(), disc, taxRate);
            PurchaseItem item = new PurchaseItem();
            item.setPurchaseOrder(po);
            item.setMedicine(m);
            item.setQuantityOrdered(line.getQuantity());
            item.setUnitPrice(Money.round(line.getUnitPrice()));
            item.setDiscountPercent(disc);
            item.setTaxRate(taxRate);
            item.setLineTotal(calc.total());
            po.getItems().add(item);
            subtotal = subtotal.add(calc.gross());
            discount = discount.add(calc.discount());
            tax = tax.add(calc.tax());
            grand = grand.add(calc.total());
        }
        po.setSubtotal(subtotal);
        po.setDiscountTotal(discount);
        po.setTaxTotal(tax);
        po.setGrandTotal(grand);
        po.setStatus(f.isConfirm() ? PurchaseStatus.PENDING : PurchaseStatus.DRAFT);
        po = orderRepository.save(po);
        auditService.log(created ? "PURCHASE_CREATE" : "PURCHASE_UPDATE",
                (created ? "Created " : "Updated ") + "purchase order " + po.getPoNumber() + " (" + po.getStatus().getLabel() + ", total " + po.getGrandTotal() + ")", "purchase:" + po.getId());
        return po;
    }

    @Transactional
    public void confirm(Long id) {
        PurchaseOrder po = get(id);
        if (po.getStatus() != PurchaseStatus.DRAFT) throw new BusinessException("Only draft orders can be confirmed");
        po.setStatus(PurchaseStatus.PENDING);
        orderRepository.save(po);
        auditService.log("PURCHASE_CONFIRM", "Confirmed purchase order " + po.getPoNumber(), "purchase:" + id);
    }

    @Transactional
    public void cancel(Long id) {
        PurchaseOrder po = get(id);
        if (po.getStatus() != PurchaseStatus.DRAFT && po.getStatus() != PurchaseStatus.PENDING)
            throw new BusinessException("Only draft or pending orders with no received stock can be cancelled");
        po.setStatus(PurchaseStatus.CANCELLED);
        orderRepository.save(po);
        auditService.log("PURCHASE_CANCEL", "Cancelled purchase order " + po.getPoNumber(), "purchase:" + id);
    }

    /**
     * Verified receipt: creates (or tops up) batch records and increases inventory. Stock only increases here -
     * creating an order never changes stock.
     */
    @Transactional
    public PurchaseOrder receive(Long id, ReceiveForm form) {
        PurchaseOrder po = get(id);
        if (!po.isReceivable()) throw new BusinessException("Only pending or partially received orders can receive stock");
        List<ReceiveForm.Line> lines = form.getLines().stream()
                .filter(l -> l != null && l.getQuantity() != null && l.getQuantity() > 0).toList();
        if (lines.isEmpty()) throw new BusinessException("Enter a received quantity for at least one item");
        Map<Long, PurchaseItem> byId = new HashMap<>();
        for (PurchaseItem i : po.getItems()) byId.put(i.getId(), i);
        LocalDate today = LocalDate.now();
        int totalUnits = 0;

        for (ReceiveForm.Line line : lines) {
            PurchaseItem item = byId.get(line.getItemId());
            if (item == null) throw new BusinessException("Invalid purchase item in receipt");
            Medicine m = item.getMedicine();
            int qty = line.getQuantity();
            if (qty > item.getRemaining())
                throw new BusinessException("Cannot receive " + qty + " of " + m.getName() + "; only " + item.getRemaining() + " still expected");
            if (line.getBatchNumber() == null || line.getBatchNumber().isBlank())
                throw new BusinessException("Batch number is required for " + m.getName());
            if (line.getExpiryDate() == null) throw new BusinessException("Expiry date is required for " + m.getName());
            if (line.getExpiryDate().isBefore(today)) throw new BusinessException("Cannot receive expired stock (" + m.getName() + ")");
            if (line.getManufacturingDate() != null && !line.getManufacturingDate().isBefore(line.getExpiryDate()))
                throw new BusinessException("Manufacturing date must be before expiry for " + m.getName());
            String batchNo = line.getBatchNumber().trim();
            BigDecimal sellPrice = line.getSellingPrice() != null && line.getSellingPrice().compareTo(BigDecimal.ZERO) > 0
                    ? Money.round(line.getSellingPrice()) : m.getSellingPrice();
            BigDecimal unitCost = Money.round(item.getUnitPrice().subtract(Money.percentOf(item.getUnitPrice(), item.getDiscountPercent())));

            Optional<MedicineBatch> existing = batchRepository.findDuplicate(m.getId(), po.getSupplier().getId(), batchNo);
            MedicineBatch batch;
            if (existing.isPresent()) {
                batch = batchRepository.lockById(existing.get().getId()).orElseThrow();
                if (!batch.getExpiryDate().equals(line.getExpiryDate()))
                    throw new BusinessException("Batch " + batchNo + " of " + m.getName() + " already exists with expiry " + batch.getExpiryDate());
                batch.setSaleableQty(batch.getSaleableQty() + qty);
                batch.setQuantityReceived(batch.getQuantityReceived() + qty);
                batch.setSellingPrice(sellPrice);
                batch.setPurchasePrice(unitCost);
            } else {
                batch = new MedicineBatch();
                batch.setMedicine(m);
                batch.setSupplier(po.getSupplier());
                batch.setPurchaseOrder(po);
                batch.setBatchNumber(batchNo);
                batch.setManufacturingDate(line.getManufacturingDate());
                batch.setExpiryDate(line.getExpiryDate());
                batch.setPurchasePrice(unitCost);
                batch.setSellingPrice(sellPrice);
                batch.setQuantityReceived(qty);
                batch.setSaleableQty(qty);
                batch = batchRepository.save(batch);
            }
            stockService.record(batch, qty, MovementType.PURCHASE_IN, "PURCHASE", po.getId(),
                    "Received against " + po.getPoNumber() + ", batch " + batchNo);
            item.setQuantityReceived(item.getQuantityReceived() + qty);
            m.setPurchasePrice(unitCost);
            medicineRepository.save(m);
            totalUnits += qty;
        }
        boolean complete = po.getItems().stream().allMatch(i -> i.getRemaining() <= 0);
        po.setStatus(complete ? PurchaseStatus.RECEIVED : PurchaseStatus.PARTIALLY_RECEIVED);
        po = orderRepository.save(po);
        auditService.log("PURCHASE_RECEIVE", "Received " + totalUnits + " units against " + po.getPoNumber() + " (" + po.getStatus().getLabel() + ")", "purchase:" + id);
        return po;
    }

    @Transactional
    public Payment addPayment(Long id, BigDecimal amount, PaymentMethod method, String reference) {
        PurchaseOrder po = get(id);
        if (po.getStatus() == PurchaseStatus.CANCELLED || po.getStatus() == PurchaseStatus.DRAFT)
            throw new BusinessException("Payments can only be recorded on confirmed orders");
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) throw new BusinessException("Payment amount must be greater than zero");
        amount = Money.round(amount);
        if (amount.compareTo(po.getBalance()) > 0) throw new BusinessException("Payment exceeds the outstanding balance of " + po.getBalance());
        Payment p = new Payment();
        p.setType(PaymentType.PURCHASE);
        p.setPurchaseOrder(po);
        p.setAmount(amount);
        p.setMethod(method == null ? PaymentMethod.BANK_TRANSFER : method);
        p.setReference(blankToNull(reference));
        p.setPaidAt(LocalDateTime.now());
        p.setRecordedBy(userService.current());
        paymentRepository.save(p);
        po.setPaidAmount(po.getPaidAmount().add(amount));
        orderRepository.save(po);
        auditService.log("PURCHASE_PAYMENT", "Recorded payment of " + amount + " on " + po.getPoNumber(), "purchase:" + id);
        return p;
    }

    private String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
