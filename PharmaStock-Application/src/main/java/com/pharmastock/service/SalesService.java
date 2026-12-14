package com.pharmastock.service;

import com.pharmastock.dto.SaleRequest;
import com.pharmastock.entity.*;
import com.pharmastock.exception.BusinessException;
import com.pharmastock.exception.ResourceNotFoundException;
import com.pharmastock.repository.*;
import com.pharmastock.security.CurrentUser;
import com.pharmastock.util.BillCalculator;
import com.pharmastock.util.FefoAllocator;
import com.pharmastock.util.Money;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class SalesService {
    private record Deduction(MedicineBatch batch, int quantity) {}

    private final SaleRepository saleRepository;
    private final MedicineRepository medicineRepository;
    private final BatchRepository batchRepository;
    private final CustomerRepository customerRepository;
    private final PaymentRepository paymentRepository;
    private final ProfileService profileService;
    private final StockService stockService;
    private final UserService userService;
    private final AuditService auditService;
    private final NotificationService notificationService;

    public SalesService(SaleRepository saleRepository, MedicineRepository medicineRepository, BatchRepository batchRepository,
                        CustomerRepository customerRepository, PaymentRepository paymentRepository, ProfileService profileService,
                        StockService stockService, UserService userService, AuditService auditService,
                        NotificationService notificationService) {
        this.saleRepository = saleRepository;
        this.medicineRepository = medicineRepository;
        this.batchRepository = batchRepository;
        this.customerRepository = customerRepository;
        this.paymentRepository = paymentRepository;
        this.profileService = profileService;
        this.stockService = stockService;
        this.userService = userService;
        this.auditService = auditService;
        this.notificationService = notificationService;
    }

    /**
     * Creates a sale atomically: validates stock, allocates batches FEFO (batch rows are locked), computes the bill
     * server-side, deducts stock and writes the ledger, payment and audit records in one transaction.
     */
    @Transactional
    public Sale createSale(SaleRequest req) {
        if (req.getLines() == null || req.getLines().isEmpty()) throw new BusinessException("Add at least one medicine to the bill");
        PharmacyProfile profile = profileService.get();
        BigDecimal discount = req.getDiscountPercent() == null ? BigDecimal.ZERO : req.getDiscountPercent();
        if (discount.compareTo(BigDecimal.ZERO) < 0 || discount.compareTo(Money.HUNDRED) > 0) throw new BusinessException("Discount must be between 0 and 100%");
        BigDecimal limit = CurrentUser.isManagerOrAdmin() ? profile.getMaxManagerDiscountPercent() : profile.getMaxStaffDiscountPercent();
        if (discount.compareTo(limit) > 0) throw new BusinessException("Your role may give a discount of up to " + limit + "% only");

        // merge duplicate lines, keep order
        Map<Long, Integer> wanted = new LinkedHashMap<>();
        for (SaleRequest.Line l : req.getLines()) {
            if (l == null || l.getMedicineId() == null || l.getQuantity() == null || l.getQuantity() < 1)
                throw new BusinessException("Each bill line needs a medicine and a quantity of at least 1");
            if (l.getQuantity() > 100000) throw new BusinessException("Quantity is unrealistically large");
            wanted.merge(l.getMedicineId(), l.getQuantity(), Integer::sum);
        }

        Customer customer = null;
        if (req.getCustomerId() != null) {
            customer = customerRepository.findById(req.getCustomerId()).orElseThrow(() -> new BusinessException("Customer not found"));
        }

        // medicines + prescription rule
        Map<Long, Medicine> medicines = new LinkedHashMap<>();
        boolean needsRx = false;
        for (Long medId : wanted.keySet()) {
            Medicine m = medicineRepository.findById(medId).orElseThrow(() -> new BusinessException("Medicine not found"));
            if (!m.isActive()) throw new BusinessException(m.getName() + " is inactive and cannot be sold");
            if (m.isRequiresPrescription()) needsRx = true;
            medicines.put(medId, m);
        }
        if (needsRx && !req.isPrescriptionVerified())
            throw new BusinessException("The bill contains prescription-only medicine. The pharmacist must verify the prescription before billing.");

        LocalDate today = LocalDate.now();
        User user = userService.current();
        Sale sale = new Sale();
        sale.setInvoiceNumber(profileService.nextInvoiceNumber());
        sale.setCustomer(customer);
        sale.setSaleDate(LocalDateTime.now());
        sale.setDiscountPercent(discount);
        sale.setPaymentMethod(req.getPaymentMethod() == null ? PaymentMethod.CASH : req.getPaymentMethod());
        sale.setNotes(req.getNotes() == null || req.getNotes().isBlank() ? null : req.getNotes().trim());
        sale.setPrescriptionVerified(req.isPrescriptionVerified());
        sale.setCreatedBy(user);

        List<Deduction> deductions = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO, discountAmt = BigDecimal.ZERO, taxAmt = BigDecimal.ZERO, total = BigDecimal.ZERO;

        for (Map.Entry<Long, Integer> e : wanted.entrySet()) {
            Medicine m = medicines.get(e.getKey());
            int qty = e.getValue();
            List<MedicineBatch> batches = batchRepository.lockSaleableBatches(m.getId(), today);
            List<FefoAllocator.Slot> slots = new ArrayList<>();
            Map<Long, MedicineBatch> byId = new HashMap<>();
            for (MedicineBatch b : batches) {
                slots.add(new FefoAllocator.Slot(b.getId(), b.getExpiryDate(), b.getSaleableQty()));
                byId.put(b.getId(), b);
            }
            List<FefoAllocator.Allocation> allocations = FefoAllocator.allocate(slots, qty, today);
            if (FefoAllocator.allocatedTotal(allocations) < qty) {
                throw new BusinessException("Insufficient stock for " + m.getName() + ": requested " + qty + ", available "
                        + FefoAllocator.totalAvailable(slots, today) + " (expired, quarantined or damaged stock cannot be sold)");
            }
            for (FefoAllocator.Allocation a : allocations) {
                MedicineBatch batch = byId.get(a.batchId());
                BigDecimal unitPrice = batch.getSellingPrice() != null && batch.getSellingPrice().compareTo(BigDecimal.ZERO) > 0
                        ? batch.getSellingPrice() : m.getSellingPrice();
                BillCalculator.Line calc = BillCalculator.calculate(unitPrice, a.quantity(), discount, m.getTaxRate());
                SaleItem item = new SaleItem();
                item.setSale(sale);
                item.setMedicine(m);
                item.setBatch(batch);
                item.setQuantity(a.quantity());
                item.setUnitPrice(Money.round(unitPrice));
                item.setTaxRate(m.getTaxRate());
                item.setDiscountAmount(calc.discount());
                item.setTaxAmount(calc.tax());
                item.setLineTotal(calc.total());
                sale.getItems().add(item);
                batch.setSaleableQty(batch.getSaleableQty() - a.quantity());
                deductions.add(new Deduction(batch, a.quantity()));
                subtotal = subtotal.add(calc.gross());
                discountAmt = discountAmt.add(calc.discount());
                taxAmt = taxAmt.add(calc.tax());
                total = total.add(calc.total());
            }
        }
        sale.setSubtotal(subtotal);
        sale.setDiscountAmount(discountAmt);
        sale.setTaxAmount(taxAmt);
        sale.setGrandTotal(total);
        sale = saleRepository.save(sale);

        for (Deduction d : deductions) {
            stockService.record(d.batch(), -d.quantity(), MovementType.SALE_OUT, "SALE", sale.getId(),
                    "Sold on " + sale.getInvoiceNumber());
        }
        Payment payment = new Payment();
        payment.setType(PaymentType.SALE);
        payment.setSale(sale);
        payment.setAmount(total);
        payment.setMethod(sale.getPaymentMethod());
        payment.setPaidAt(sale.getSaleDate());
        payment.setRecordedBy(user);
        paymentRepository.save(payment);

        auditService.log("SALE_CREATE", "Sale " + sale.getInvoiceNumber() + " created, total " + total + " (" + sale.getPaymentMethod().getLabel() + ")", "sale:" + sale.getId());
        notificationService.notifyUser(user, NotificationType.SALE, NotificationPriority.LOW, "Sale completed",
                "Invoice " + sale.getInvoiceNumber() + " for " + total + " was completed.", "/sales/" + sale.getId());
        for (Medicine m : medicines.values()) notificationService.checkStockLevel(m);
        return sale;
    }

    @Transactional(readOnly = true)
    public List<Sale> history(LocalDate from, LocalDate to) {
        LocalDateTime start = from.atStartOfDay();
        LocalDateTime end = to.plusDays(1).atStartOfDay();
        if (CurrentUser.isManagerOrAdmin()) return saleRepository.findBetween(start, end);
        return saleRepository.findBetweenForUser(start, end, CurrentUser.id());
    }

    /** Staff may only open their own invoices. */
    @Transactional(readOnly = true)
    public Sale get(Long id) {
        Sale s = saleRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));
        if (!CurrentUser.isManagerOrAdmin() && (s.getCreatedBy() == null || !s.getCreatedBy().getId().equals(CurrentUser.id())))
            throw new AccessDeniedException("You can only view invoices you created");
        s.getItems().size();
        return s;
    }

    /** Controlled reversal: goods never left, so stock goes back into the original batches. */
    @Transactional
    public void cancel(Long id, String reason) {
        if (reason == null || reason.isBlank()) throw new BusinessException("A cancellation reason is required");
        Sale sale = saleRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));
        if (sale.getStatus() != SaleStatus.COMPLETED) throw new BusinessException("Invoice is already cancelled");
        for (SaleItem i : sale.getItems()) {
            if (i.getReturnedQty() > 0) throw new BusinessException("This invoice has returns and cannot be cancelled");
        }
        for (SaleItem i : sale.getItems()) {
            MedicineBatch b = batchRepository.lockById(i.getBatch().getId()).orElseThrow();
            int delta;
            if (b.isExpired()) {
                b.setQuarantinedQty(b.getQuarantinedQty() + i.getQuantity());
                delta = 0;
            } else {
                b.setSaleableQty(b.getSaleableQty() + i.getQuantity());
                delta = i.getQuantity();
            }
            stockService.record(b, delta, MovementType.SALE_CANCEL_IN, "SALE", sale.getId(), "Cancelled invoice " + sale.getInvoiceNumber());
        }
        sale.setStatus(SaleStatus.CANCELLED);
        sale.setCancelReason(reason.trim());
        saleRepository.save(sale);
        Payment refund = new Payment();
        refund.setType(PaymentType.REFUND);
        refund.setSale(sale);
        refund.setAmount(sale.getGrandTotal());
        refund.setMethod(sale.getPaymentMethod());
        refund.setReference("Cancellation");
        refund.setPaidAt(LocalDateTime.now());
        refund.setRecordedBy(userService.current());
        paymentRepository.save(refund);
        auditService.log("SALE_CANCEL", "Cancelled invoice " + sale.getInvoiceNumber() + ". Reason: " + reason.trim(), "sale:" + id);
    }
}
