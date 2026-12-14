package com.pharmastock.service;

import com.pharmastock.entity.PharmacyProfile;
import com.pharmastock.exception.BusinessException;
import com.pharmastock.repository.PharmacyProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

@Service
public class ProfileService {
    private final PharmacyProfileRepository repository;
    private final AuditService auditService;

    public ProfileService(PharmacyProfileRepository repository, AuditService auditService) {
        this.repository = repository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PharmacyProfile get() {
        return repository.findById(1L).orElseGet(PharmacyProfile::new);
    }

    /** Pharmacy identity shown on invoices. Only editable fields are copied (counters cannot be tampered with). */
    @Transactional
    public PharmacyProfile updateProfile(PharmacyProfile form) {
        if (form.getName() == null || form.getName().isBlank()) throw new BusinessException("Pharmacy name is required");
        PharmacyProfile p = repository.findById(1L).orElseGet(PharmacyProfile::new);
        p.setName(form.getName().trim());
        p.setAddress(blankToNull(form.getAddress()));
        p.setPhone(blankToNull(form.getPhone()));
        p.setEmail(blankToNull(form.getEmail()));
        p.setGstin(blankToNull(form.getGstin()));
        p.setDrugLicense(blankToNull(form.getDrugLicense()));
        p.setInvoiceFooter(blankToNull(form.getInvoiceFooter()));
        repository.save(p);
        auditService.log("SETTINGS_UPDATE", "Pharmacy profile updated", "pharmacy_profile:1");
        return p;
    }

    /** Numbering prefixes, alert thresholds and discount limits. */
    @Transactional
    public PharmacyProfile updateSystem(PharmacyProfile form) {
        if (form.getExpiryAlertDays() < 1 || form.getExpiryAlertDays() > 365)
            throw new BusinessException("Expiry alert period must be between 1 and 365 days");
        if (form.getDefaultReorderLevel() < 0) throw new BusinessException("Default reorder level cannot be negative");
        checkPercent(form.getMaxStaffDiscountPercent(), "Staff discount limit");
        checkPercent(form.getMaxManagerDiscountPercent(), "Manager discount limit");
        if (form.getMaxStaffDiscountPercent().compareTo(form.getMaxManagerDiscountPercent()) > 0)
            throw new BusinessException("Staff discount limit cannot exceed the manager limit");
        PharmacyProfile p = repository.findById(1L).orElseGet(PharmacyProfile::new);
        if (form.getInvoicePrefix() != null && form.getInvoicePrefix().trim().matches("[A-Za-z0-9]{1,10}")) p.setInvoicePrefix(form.getInvoicePrefix().trim().toUpperCase());
        else throw new BusinessException("Invoice prefix must be 1-10 letters or digits");
        if (form.getPoPrefix() != null && form.getPoPrefix().trim().matches("[A-Za-z0-9]{1,10}")) p.setPoPrefix(form.getPoPrefix().trim().toUpperCase());
        else throw new BusinessException("PO prefix must be 1-10 letters or digits");
        p.setExpiryAlertDays(form.getExpiryAlertDays());
        p.setDefaultReorderLevel(form.getDefaultReorderLevel());
        p.setMaxStaffDiscountPercent(form.getMaxStaffDiscountPercent());
        p.setMaxManagerDiscountPercent(form.getMaxManagerDiscountPercent());
        repository.save(p);
        auditService.log("SETTINGS_UPDATE", "System settings updated", "pharmacy_profile:1");
        return p;
    }

    private void checkPercent(BigDecimal v, String label) {
        if (v == null || v.compareTo(BigDecimal.ZERO) < 0 || v.compareTo(new BigDecimal("100")) > 0)
            throw new BusinessException(label + " must be between 0 and 100");
    }

    private String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    // ---- numbering (row-locked so numbers are unique under concurrency) ----

    @Transactional
    public String nextInvoiceNumber() {
        PharmacyProfile p = lock();
        p.setInvoiceCounter(p.getInvoiceCounter() + 1);
        repository.save(p);
        return String.format("%s-%d-%06d", p.getInvoicePrefix(), LocalDate.now().getYear(), p.getInvoiceCounter());
    }

    @Transactional
    public String nextPoNumber() {
        PharmacyProfile p = lock();
        p.setPoCounter(p.getPoCounter() + 1);
        repository.save(p);
        return String.format("%s-%d-%05d", p.getPoPrefix(), LocalDate.now().getYear(), p.getPoCounter());
    }

    @Transactional
    public String nextReturnNumber() {
        PharmacyProfile p = lock();
        p.setReturnCounter(p.getReturnCounter() + 1);
        repository.save(p);
        return String.format("%s-%d-%05d", p.getReturnPrefix(), LocalDate.now().getYear(), p.getReturnCounter());
    }

    private PharmacyProfile lock() {
        return repository.findWithLockingById(1L).orElseThrow(() -> new BusinessException("Pharmacy profile is not configured"));
    }
}
