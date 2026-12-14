package com.pharmastock.service;

import com.pharmastock.entity.MedicineCategory;
import com.pharmastock.exception.BusinessException;
import com.pharmastock.exception.ResourceNotFoundException;
import com.pharmastock.repository.CategoryRepository;
import com.pharmastock.repository.MedicineRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class CategoryService {
    private final CategoryRepository repository;
    private final MedicineRepository medicineRepository;
    private final AuditService auditService;

    public CategoryService(CategoryRepository repository, MedicineRepository medicineRepository, AuditService auditService) {
        this.repository = repository;
        this.medicineRepository = medicineRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<MedicineCategory> all() { return repository.findAllByOrderByNameAsc(); }

    @Transactional(readOnly = true)
    public List<MedicineCategory> active() { return repository.findByActiveTrueOrderByNameAsc(); }

    @Transactional(readOnly = true)
    public MedicineCategory get(Long id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Category not found"));
    }

    @Transactional(readOnly = true)
    public Map<Long, Long> medicineCounts() {
        Map<Long, Long> counts = new HashMap<>();
        for (MedicineCategory c : repository.findAll()) {
            counts.put(c.getId(), medicineRepository.countByCategoryId(c.getId()));
        }
        return counts;
    }

    @Transactional
    public MedicineCategory save(MedicineCategory form) {
        String name = form.getName().trim();
        MedicineCategory c;
        if (form.getId() == null) {
            c = new MedicineCategory();
        } else {
            c = get(form.getId());
        }
        final Long selfId = c.getId();
        repository.findByNameIgnoreCase(name).filter(o -> !o.getId().equals(selfId))
                .ifPresent(o -> { throw new BusinessException("A category named '" + name + "' already exists"); });
        c.setName(name);
        c.setDescription(form.getDescription() == null || form.getDescription().isBlank() ? null : form.getDescription().trim());
        boolean created = c.getId() == null;
        repository.save(c);
        auditService.log(created ? "CATEGORY_CREATE" : "CATEGORY_UPDATE", (created ? "Created" : "Updated") + " category " + name, "category:" + c.getId());
        return c;
    }

    @Transactional
    public void toggle(Long id) {
        MedicineCategory c = get(id);
        c.setActive(!c.isActive());
        repository.save(c);
        auditService.log("CATEGORY_TOGGLE", (c.isActive() ? "Activated" : "Deactivated") + " category " + c.getName(), "category:" + id);
    }
}
