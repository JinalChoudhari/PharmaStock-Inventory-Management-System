package com.pharmastock.service;

import com.pharmastock.entity.*;
import com.pharmastock.exception.ResourceNotFoundException;
import com.pharmastock.repository.PurchaseOrderRepository;
import com.pharmastock.repository.ReturnRepository;
import com.pharmastock.repository.SupplierRepository;
import com.pharmastock.util.Money;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class SupplierService {

    public record SupplierSummary(int orders, BigDecimal totalPurchases, BigDecimal paid, BigDecimal credits, BigDecimal outstanding) {
        public int getOrders() { return orders; }
        public BigDecimal getTotalPurchases() { return totalPurchases; }
        public BigDecimal getPaid() { return paid; }
        public BigDecimal getCredits() { return credits; }
        public BigDecimal getOutstanding() { return outstanding; }
    }

    private final SupplierRepository repository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final ReturnRepository returnRepository;
    private final AuditService auditService;

    public SupplierService(SupplierRepository repository, PurchaseOrderRepository purchaseOrderRepository,
                           ReturnRepository returnRepository, AuditService auditService) {
        this.repository = repository;
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.returnRepository = returnRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<Supplier> search(String q) { return repository.search(q == null ? "" : q.trim()); }

    @Transactional(readOnly = true)
    public List<Supplier> active() { return repository.findByActiveTrueOrderByNameAsc(); }

    @Transactional(readOnly = true)
    public Supplier get(Long id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Supplier not found"));
    }

    @Transactional
    public Supplier save(Supplier form) {
        Supplier s = form.getId() == null ? new Supplier() : get(form.getId());
        boolean created = s.getId() == null;
        s.setName(form.getName().trim());
        s.setContactPerson(trim(form.getContactPerson()));
        s.setPhone(form.getPhone().trim());
        s.setEmail(trim(form.getEmail()));
        s.setAddress(trim(form.getAddress()));
        s.setGstNumber(trim(form.getGstNumber()));
        s.setLicenseNumber(trim(form.getLicenseNumber()));
        s.setPaymentTerms(trim(form.getPaymentTerms()));
        repository.save(s);
        auditService.log(created ? "SUPPLIER_CREATE" : "SUPPLIER_UPDATE", (created ? "Added supplier " : "Updated supplier ") + s.getName(), "supplier:" + s.getId());
        return s;
    }

    @Transactional
    public void toggle(Long id) {
        Supplier s = get(id);
        s.setActive(!s.isActive());
        repository.save(s);
        auditService.log("SUPPLIER_TOGGLE", (s.isActive() ? "Activated " : "Deactivated ") + "supplier " + s.getName(), "supplier:" + id);
    }

    @Transactional(readOnly = true)
    public SupplierSummary summary(Long supplierId) {
        BigDecimal total = BigDecimal.ZERO;
        BigDecimal paid = BigDecimal.ZERO;
        int orders = 0;
        for (PurchaseOrder po : purchaseOrderRepository.findBySupplierIdOrderByIdDesc(supplierId)) {
            if (po.getStatus() == PurchaseStatus.CANCELLED || po.getStatus() == PurchaseStatus.DRAFT) continue;
            orders++;
            total = total.add(po.getGrandTotal());
            paid = paid.add(po.getPaidAmount());
        }
        BigDecimal credits = BigDecimal.ZERO;
        for (ReturnTransaction r : returnRepository.findBySupplierIdAndTypeOrderByIdDesc(supplierId, ReturnType.SUPPLIER)) {
            credits = credits.add(Money.nz(r.getRefundAmount()));
        }
        BigDecimal outstanding = total.subtract(paid).subtract(credits);
        return new SupplierSummary(orders, total, paid, credits, outstanding);
    }

    private String trim(String s) { return s == null || s.isBlank() ? null : s.trim(); }
}
