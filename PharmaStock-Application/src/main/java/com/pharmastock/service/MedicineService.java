package com.pharmastock.service;

import com.pharmastock.dto.MedicineForm;
import com.pharmastock.entity.Medicine;
import com.pharmastock.entity.MedicineBatch;
import com.pharmastock.entity.MedicineCategory;
import com.pharmastock.exception.BusinessException;
import com.pharmastock.exception.ResourceNotFoundException;
import com.pharmastock.repository.BatchRepository;
import com.pharmastock.repository.CategoryRepository;
import com.pharmastock.repository.MedicineRepository;
import com.pharmastock.util.BarcodeUtil;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class MedicineService {
    private final MedicineRepository repository;
    private final CategoryRepository categoryRepository;
    private final BatchRepository batchRepository;
    private final ProfileService profileService;
    private final AuditService auditService;

    public MedicineService(MedicineRepository repository, CategoryRepository categoryRepository,
                           BatchRepository batchRepository, ProfileService profileService, AuditService auditService) {
        this.repository = repository;
        this.categoryRepository = categoryRepository;
        this.batchRepository = batchRepository;
        this.profileService = profileService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<Medicine> search(String q, Long categoryId, String manufacturer, int activeFilter) {
        return repository.search(q == null ? "" : q.trim(), categoryId == null ? 0L : categoryId,
                manufacturer == null ? "" : manufacturer.trim(), activeFilter);
    }

    @Transactional(readOnly = true)
    public List<Medicine> activeMedicines() { return repository.findByActiveTrueOrderByNameAsc(); }

    @Transactional(readOnly = true)
    public Medicine get(Long id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Medicine not found"));
    }

    @Transactional(readOnly = true)
    public Medicine findByBarcode(String barcode) {
        return repository.findByBarcode(barcode.trim()).orElse(null);
    }

    /** Saleable (non-expired) units per medicine id. */
    @Transactional(readOnly = true)
    public Map<Long, Long> stockMap() {
        Map<Long, Long> map = new HashMap<>();
        for (Object[] row : batchRepository.saleableTotals(LocalDate.now())) {
            map.put((Long) row[0], ((Number) row[1]).longValue());
        }
        return map;
    }

    public MedicineForm newForm() {
        MedicineForm f = new MedicineForm();
        f.setReorderLevel(profileService.get().getDefaultReorderLevel());
        return f;
    }

    public MedicineForm toForm(Medicine m) {
        MedicineForm f = new MedicineForm();
        f.setId(m.getId());
        f.setCode(m.getCode());
        f.setName(m.getName());
        f.setGenericName(m.getGenericName());
        f.setBrand(m.getBrand());
        f.setManufacturer(m.getManufacturer());
        f.setCategoryId(m.getCategory() == null ? null : m.getCategory().getId());
        f.setStrength(m.getStrength());
        f.setDosageForm(m.getDosageForm());
        f.setHsnCode(m.getHsnCode());
        f.setTaxRate(m.getTaxRate());
        f.setPurchasePrice(m.getPurchasePrice());
        f.setSellingPrice(m.getSellingPrice());
        f.setReorderLevel(m.getReorderLevel());
        f.setBarcode(m.getBarcode());
        f.setDescription(m.getDescription());
        f.setRequiresPrescription(m.isRequiresPrescription());
        f.setActive(m.isActive());
        return f;
    }

    @Transactional
    public Medicine save(MedicineForm f) {
        MedicineCategory category = categoryRepository.findById(f.getCategoryId())
                .orElseThrow(() -> new BusinessException("Selected category does not exist"));
        String barcode = blankToNull(f.getBarcode());
        if (barcode != null) {
            repository.findByBarcode(barcode).filter(o -> f.getId() == null || !o.getId().equals(f.getId()))
                    .ifPresent(o -> { throw new BusinessException("Barcode " + f.getBarcode().trim() + " is already registered to " + o.getName()); });
        }
        Medicine m;
        boolean created = f.getId() == null;
        if (created) {
            m = new Medicine();
            m.setCode("TMP-" + UUID.randomUUID().toString().substring(0, 12));
        } else {
            m = get(f.getId());
        }
        m.setName(f.getName().trim());
        m.setGenericName(blankToNull(f.getGenericName()));
        m.setBrand(blankToNull(f.getBrand()));
        m.setManufacturer(blankToNull(f.getManufacturer()));
        m.setCategory(category);
        m.setStrength(blankToNull(f.getStrength()));
        m.setDosageForm(blankToNull(f.getDosageForm()));
        m.setHsnCode(blankToNull(f.getHsnCode()));
        m.setTaxRate(f.getTaxRate());
        m.setPurchasePrice(f.getPurchasePrice());
        m.setSellingPrice(f.getSellingPrice());
        m.setReorderLevel(f.getReorderLevel());
        m.setBarcode(barcode);
        m.setDescription(blankToNull(f.getDescription()));
        m.setRequiresPrescription(f.isRequiresPrescription());
        m.setActive(f.isActive());
        m = repository.save(m);
        if (created) {
            m.setCode(String.format("MED-%05d", m.getId()));
        }
        if (m.getBarcode() == null) {
            m.setBarcode(BarcodeUtil.fromId(m.getId()));
        }
        m = repository.save(m);
        auditService.log(created ? "MEDICINE_CREATE" : "MEDICINE_UPDATE",
                (created ? "Added medicine " : "Updated medicine ") + m.getName() + " (" + m.getCode() + ")", "medicine:" + m.getId());
        return m;
    }

    /** Deactivation keeps all historical purchases, sales and invoices intact. */
    @Transactional
    public void toggleActive(Long id) {
        Medicine m = get(id);
        m.setActive(!m.isActive());
        repository.save(m);
        auditService.log(m.isActive() ? "MEDICINE_ACTIVATE" : "MEDICINE_DEACTIVATE",
                (m.isActive() ? "Activated " : "Deactivated ") + m.getName(), "medicine:" + id);
    }

    /** Compact medicine info for the billing screen: stock, next-to-expire batch price and expiry. */
    @Transactional(readOnly = true)
    public Map<String, Object> toLookup(Medicine m) {
        LocalDate today = LocalDate.now();
        long stock = 0;
        MedicineBatch next = null;
        for (MedicineBatch b : batchRepository.findByMedicineIdOrderByExpiryDateAsc(m.getId())) {
            if (b.getSaleableQty() > 0 && !b.getExpiryDate().isBefore(today)) {
                stock += b.getSaleableQty();
                if (next == null) next = b;
            }
        }
        BigDecimal price = next != null && next.getSellingPrice().compareTo(BigDecimal.ZERO) > 0 ? next.getSellingPrice() : m.getSellingPrice();
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", m.getId());
        map.put("code", m.getCode());
        map.put("name", m.getName());
        map.put("generic", m.getGenericName() == null ? "" : m.getGenericName());
        map.put("strength", m.getStrength() == null ? "" : m.getStrength());
        map.put("form", m.getDosageForm() == null ? "" : m.getDosageForm());
        map.put("price", price);
        map.put("taxRate", m.getTaxRate());
        map.put("stock", stock);
        map.put("rx", m.isRequiresPrescription());
        map.put("nextExpiry", next == null ? "" : next.getExpiryDate().toString());
        return map;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> lookup(String q, int limit) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (Medicine m : repository.search(q == null ? "" : q.trim(), 0L, "", 1)) {
            result.add(toLookup(m));
            if (result.size() >= limit) break;
        }
        return result;
    }

    private String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
