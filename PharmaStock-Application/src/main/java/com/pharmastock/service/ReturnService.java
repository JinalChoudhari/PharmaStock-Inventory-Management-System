package com.pharmastock.service;

import com.pharmastock.dto.CustomerReturnForm;
import com.pharmastock.dto.SupplierReturnForm;
import com.pharmastock.entity.*;
import com.pharmastock.exception.BusinessException;
import com.pharmastock.exception.ResourceNotFoundException;
import com.pharmastock.repository.*;
import com.pharmastock.security.CurrentUser;
import com.pharmastock.util.BillCalculator;
import com.pharmastock.util.Money;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class ReturnService {
    private final ReturnRepository returnRepository;
    private final SaleRepository saleRepository;
    private final BatchRepository batchRepository;
    private final SupplierRepository supplierRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final PaymentRepository paymentRepository;
    private final ProfileService profileService;
    private final StockService stockService;
    private final UserService userService;
    private final AuditService auditService;
    private final NotificationService notificationService;

    @Value("${pharmastock.return-window-days:30}")
    private int returnWindowDays;

    public ReturnService(ReturnRepository returnRepository, SaleRepository saleRepository, BatchRepository batchRepository,
                         SupplierRepository supplierRepository, PurchaseOrderRepository purchaseOrderRepository,
                         PaymentRepository paymentRepository, ProfileService profileService, StockService stockService,
                         UserService userService, AuditService auditService, NotificationService notificationService) {
        this.returnRepository = returnRepository;
        this.saleRepository = saleRepository;
        this.batchRepository = batchRepository;
        this.supplierRepository = supplierRepository;
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.paymentRepository = paymentRepository;
        this.profileService = profileService;
        this.stockService = stockService;
        this.userService = userService;
        this.auditService = auditService;
        this.notificationService = notificationService;
    }

    public int getReturnWindowDays() { return returnWindowDays; }

    @Transactional(readOnly = true)
    public List<ReturnTransaction> customerReturns() {
        if (CurrentUser.isManagerOrAdmin()) return returnRepository.findByTypeOrderByIdDesc(ReturnType.CUSTOMER);
        return returnRepository.findByTypeAndCreatedByIdOrderByIdDesc(ReturnType.CUSTOMER, CurrentUser.id());
    }

    @Transactional(readOnly = true)
    public List<ReturnTransaction> supplierReturns() {
        return returnRepository.findByTypeOrderByIdDesc(ReturnType.SUPPLIER);
    }

    @Transactional(readOnly = true)
    public ReturnTransaction get(Long id) {
        ReturnTransaction r = returnRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Return not found"));
        if (r.getType() == ReturnType.CUSTOMER && !CurrentUser.isManagerOrAdmin()
                && (r.getCreatedBy() == null || !r.getCreatedBy().getId().equals(CurrentUser.id())))
            throw new org.springframework.security.access.AccessDeniedException("Not allowed");
        if (r.getType() == ReturnType.SUPPLIER && !CurrentUser.isManagerOrAdmin())
            throw new org.springframework.security.access.AccessDeniedException("Not allowed");
        r.getItems().size();
        return r;
    }

    @Transactional(readOnly = true)
    public Sale findSaleByInvoice(String invoiceNumber) {
        Sale s = saleRepository.findByInvoiceNumber(invoiceNumber.trim()).orElse(null);
        if (s != null) s.getItems().size();
        return s;
    }

    // ---------------- customer returns ----------------

    /** Staff/managers raise a return against the original invoice; stock is untouched until it is approved. */
    @Transactional
    public ReturnTransaction createCustomerReturn(CustomerReturnForm f) {
        Sale sale = saleRepository.findById(f.getSaleId()).orElseThrow(() -> new BusinessException("Original invoice not found"));
        if (sale.getStatus() != SaleStatus.COMPLETED) throw new BusinessException("Returns are only possible on completed invoices");
        if (sale.getSaleDate().plusDays(returnWindowDays).isBefore(LocalDateTime.now()))
            throw new BusinessException("The " + returnWindowDays + "-day return window for this invoice has expired");
        if (f.getReason() == null || f.getReason().trim().length() < 3) throw new BusinessException("Enter the reason for the return");
        List<CustomerReturnForm.Line> lines = f.getLines().stream()
                .filter(l -> l != null && l.getQuantity() != null && l.getQuantity() > 0).toList();
        if (lines.isEmpty()) throw new BusinessException("Enter a return quantity for at least one item");

        Map<Long, SaleItem> items = new HashMap<>();
        for (SaleItem i : sale.getItems()) items.put(i.getId(), i);

        ReturnTransaction r = new ReturnTransaction();
        r.setReturnNumber(profileService.nextReturnNumber());
        r.setType(ReturnType.CUSTOMER);
        r.setSale(sale);
        r.setReason(f.getReason().trim());
        r.setStatus(ReturnStatus.PENDING);
        r.setRefundMethod(f.getRefundMethod() == null ? sale.getPaymentMethod() : f.getRefundMethod());
        r.setCreatedBy(userService.current());
        BigDecimal total = BigDecimal.ZERO;
        for (CustomerReturnForm.Line l : lines) {
            SaleItem si = items.get(l.getSaleItemId());
            if (si == null) throw new BusinessException("Item does not belong to this invoice");
            if (l.getQuantity() > si.getReturnable())
                throw new BusinessException("Cannot return " + l.getQuantity() + " of " + si.getMedicine().getName() + "; only " + si.getReturnable() + " remain returnable");
            BigDecimal amount = BillCalculator.proRata(si.getLineTotal(), si.getQuantity(), l.getQuantity());
            ReturnItem ri = new ReturnItem();
            ri.setReturnTransaction(r);
            ri.setMedicine(si.getMedicine());
            ri.setBatch(si.getBatch());
            ri.setSaleItem(si);
            ri.setQuantity(l.getQuantity());
            ri.setAmount(amount);
            r.getItems().add(ri);
            si.setReturnedQty(si.getReturnedQty() + l.getQuantity()); // reserve so it cannot be returned twice
            total = total.add(amount);
        }
        r.setRefundAmount(total);
        r = returnRepository.save(r);
        auditService.log("RETURN_REQUEST", "Customer return " + r.getReturnNumber() + " raised against " + sale.getInvoiceNumber() + " (refund " + total + ")", "return:" + r.getId());
        notificationService.notifyRoles(Set.of("ADMIN", "MANAGER"), NotificationType.RETURN, NotificationPriority.MEDIUM,
                "Return awaiting approval", "Return " + r.getReturnNumber() + " for invoice " + sale.getInvoiceNumber() + " needs inspection and approval.",
                "/returns/" + r.getId(), null);
        return r;
    }

    /** Approval = inspection result. Each item is restocked, quarantined or disposed - never automatically saleable. */
    @Transactional
    public ReturnTransaction approve(Long id, Map<Long, ReturnDisposition> dispositions) {
        ReturnTransaction r = returnRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Return not found"));
        if (r.getType() != ReturnType.CUSTOMER || r.getStatus() != ReturnStatus.PENDING) throw new BusinessException("Only pending customer returns can be approved");
        for (ReturnItem item : r.getItems()) {
            ReturnDisposition d = dispositions.get(item.getId());
            if (d == null) throw new BusinessException("Choose an inspection outcome for " + item.getMedicine().getName());
            MedicineBatch b = batchRepository.lockById(item.getBatch().getId()).orElseThrow();
            int q = item.getQuantity();
            int delta = 0;
            switch (d) {
                case RESTOCK -> {
                    if (b.isExpired()) throw new BusinessException("Batch " + b.getBatchNumber() + " is expired - choose Quarantine or Dispose");
                    b.setSaleableQty(b.getSaleableQty() + q);
                    delta = q;
                }
                case QUARANTINE -> b.setQuarantinedQty(b.getQuarantinedQty() + q);
                case DISPOSE -> b.setDamagedQty(b.getDamagedQty() + q);
            }
            item.setDisposition(d);
            stockService.record(b, delta, MovementType.CUSTOMER_RETURN, "RETURN", r.getId(),
                    "Customer return " + r.getReturnNumber() + " - " + d.getLabel());
        }
        User approver = userService.current();
        r.setStatus(ReturnStatus.APPROVED);
        r.setApprovedBy(approver);
        r.setProcessedAt(LocalDateTime.now());
        returnRepository.save(r);

        Payment refund = new Payment();
        refund.setType(PaymentType.REFUND);
        refund.setSale(r.getSale());
        refund.setReturnTransaction(r);
        refund.setAmount(r.getRefundAmount());
        refund.setMethod(r.getRefundMethod() == null ? PaymentMethod.CASH : r.getRefundMethod());
        refund.setReference(r.getReturnNumber());
        refund.setPaidAt(LocalDateTime.now());
        refund.setRecordedBy(approver);
        paymentRepository.save(refund);

        auditService.log("RETURN_APPROVE", "Approved return " + r.getReturnNumber() + ", refund " + r.getRefundAmount(), "return:" + r.getId());
        if (r.getCreatedBy() != null) {
            notificationService.notifyUser(r.getCreatedBy(), NotificationType.RETURN, NotificationPriority.LOW, "Return completed",
                    "Return " + r.getReturnNumber() + " was approved. Refund " + r.getRefundAmount() + ".", "/returns/" + r.getId());
        }
        for (ReturnItem item : r.getItems()) notificationService.checkStockLevel(item.getMedicine());
        return r;
    }

    @Transactional
    public void reject(Long id, String remarks) {
        ReturnTransaction r = returnRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Return not found"));
        if (r.getType() != ReturnType.CUSTOMER || r.getStatus() != ReturnStatus.PENDING) throw new BusinessException("Only pending customer returns can be rejected");
        for (ReturnItem item : r.getItems()) {
            SaleItem si = item.getSaleItem();
            if (si != null) si.setReturnedQty(Math.max(0, si.getReturnedQty() - item.getQuantity()));
        }
        r.setStatus(ReturnStatus.REJECTED);
        r.setRemarks(remarks == null || remarks.isBlank() ? null : remarks.trim());
        r.setApprovedBy(userService.current());
        r.setProcessedAt(LocalDateTime.now());
        returnRepository.save(r);
        auditService.log("RETURN_REJECT", "Rejected return " + r.getReturnNumber(), "return:" + id);
    }

    // ---------------- supplier returns ----------------

    @Transactional
    public ReturnTransaction createSupplierReturn(SupplierReturnForm f) {
        Supplier supplier = supplierRepository.findById(f.getSupplierId()).orElseThrow(() -> new BusinessException("Select a supplier"));
        if (f.getReason() == null || f.getReason().trim().length() < 3) throw new BusinessException("Enter the reason for the return");
        PurchaseOrder po = null;
        if (f.getPurchaseOrderId() != null) {
            po = purchaseOrderRepository.findById(f.getPurchaseOrderId()).orElseThrow(() -> new BusinessException("Purchase order not found"));
            if (!po.getSupplier().getId().equals(supplier.getId())) throw new BusinessException("Purchase order belongs to a different supplier");
        }
        List<SupplierReturnForm.Line> lines = f.getLines().stream()
                .filter(l -> l != null && l.getBatchId() != null && l.getQuantity() != null && l.getQuantity() > 0).toList();
        if (lines.isEmpty()) throw new BusinessException("Add at least one batch with a quantity");

        User user = userService.current();
        ReturnTransaction r = new ReturnTransaction();
        r.setReturnNumber(profileService.nextReturnNumber());
        r.setType(ReturnType.SUPPLIER);
        r.setSupplier(supplier);
        r.setPurchaseOrder(po);
        r.setReason(f.getReason().trim());
        r.setStatus(ReturnStatus.COMPLETED);
        r.setCreatedBy(user);
        r.setApprovedBy(user);
        r.setProcessedAt(LocalDateTime.now());
        BigDecimal credit = BigDecimal.ZERO;
        List<MedicineBatch> touched = new ArrayList<>();
        List<Integer> deltas = new ArrayList<>();
        for (SupplierReturnForm.Line l : lines) {
            MedicineBatch b = batchRepository.lockById(l.getBatchId()).orElseThrow(() -> new BusinessException("Batch not found"));
            if (b.getSupplier() != null && !b.getSupplier().getId().equals(supplier.getId()))
                throw new BusinessException("Batch " + b.getBatchNumber() + " was not supplied by " + supplier.getName());
            int q = l.getQuantity();
            StockSource source = l.getSource() == null ? StockSource.SALEABLE : l.getSource();
            if (q > b.getQuantityReceived() - b.getReturnedToSupplierQty())
                throw new BusinessException("Cannot return more than was received for batch " + b.getBatchNumber());
            int delta = 0;
            switch (source) {
                case SALEABLE -> {
                    if (b.getSaleableQty() < q) throw new BusinessException("Only " + b.getSaleableQty() + " saleable units in batch " + b.getBatchNumber());
                    b.setSaleableQty(b.getSaleableQty() - q);
                    delta = -q;
                }
                case QUARANTINED -> {
                    if (b.getQuarantinedQty() < q) throw new BusinessException("Only " + b.getQuarantinedQty() + " quarantined units in batch " + b.getBatchNumber());
                    b.setQuarantinedQty(b.getQuarantinedQty() - q);
                }
                case DAMAGED -> {
                    if (b.getDamagedQty() < q) throw new BusinessException("Only " + b.getDamagedQty() + " damaged units in batch " + b.getBatchNumber());
                    b.setDamagedQty(b.getDamagedQty() - q);
                }
                case EXPIRED -> {
                    if (b.getExpiredQty() < q) throw new BusinessException("Only " + b.getExpiredQty() + " written-off expired units in batch " + b.getBatchNumber());
                    b.setExpiredQty(b.getExpiredQty() - q);
                }
            }
            b.setReturnedToSupplierQty(b.getReturnedToSupplierQty() + q);
            BigDecimal amount = Money.round(b.getPurchasePrice().multiply(BigDecimal.valueOf(q)));
            ReturnItem ri = new ReturnItem();
            ri.setReturnTransaction(r);
            ri.setMedicine(b.getMedicine());
            ri.setBatch(b);
            ri.setQuantity(q);
            ri.setAmount(amount);
            ri.setStockSource(source);
            r.getItems().add(ri);
            credit = credit.add(amount);
            touched.add(b);
            deltas.add(delta);
        }
        r.setRefundAmount(credit);
        r = returnRepository.save(r);
        for (int i = 0; i < touched.size(); i++) {
            stockService.record(touched.get(i), deltas.get(i), MovementType.SUPPLIER_RETURN, "RETURN", r.getId(),
                    "Returned to " + supplier.getName() + " (" + r.getReturnNumber() + ")");
            notificationService.checkStockLevel(touched.get(i).getMedicine());
        }
        auditService.log("SUPPLIER_RETURN", "Supplier return " + r.getReturnNumber() + " to " + supplier.getName() + ", credit " + credit, "return:" + r.getId());
        return r;
    }
}
