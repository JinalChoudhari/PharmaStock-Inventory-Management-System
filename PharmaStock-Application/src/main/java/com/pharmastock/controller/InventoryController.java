package com.pharmastock.controller;

import com.pharmastock.dto.AdjustmentForm;
import com.pharmastock.dto.BatchForm;
import com.pharmastock.entity.AdjustmentType;
import com.pharmastock.entity.MedicineBatch;
import com.pharmastock.exception.BusinessException;
import com.pharmastock.service.*;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;

@Controller
@RequestMapping("/inventory")
public class InventoryController {
    private final InventoryService inventoryService;
    private final CategoryService categoryService;
    private final MedicineService medicineService;
    private final SupplierService supplierService;
    private final ProfileService profileService;

    public InventoryController(InventoryService inventoryService, CategoryService categoryService, MedicineService medicineService,
                               SupplierService supplierService, ProfileService profileService) {
        this.inventoryService = inventoryService;
        this.categoryService = categoryService;
        this.medicineService = medicineService;
        this.supplierService = supplierService;
        this.profileService = profileService;
    }

    @GetMapping
    public String overview(@RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "0") Long categoryId, Model model) {
        model.addAttribute("rows", inventoryService.overview(q, categoryId));
        model.addAttribute("categories", categoryService.all());
        model.addAttribute("valuation", inventoryService.stockValuation());
        model.addAttribute("q", q);
        model.addAttribute("categoryId", categoryId);
        return "inventory/overview";
    }

    @GetMapping("/batches")
    public String batches(@RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "ALL") String status,
                          @RequestParam(required = false) Integer days, Model model) {
        int window = days == null ? profileService.get().getExpiryAlertDays() : days;
        model.addAttribute("batches", inventoryService.batches(q, status, window));
        model.addAttribute("q", q);
        model.addAttribute("status", status);
        model.addAttribute("days", window);
        return "inventory/batches";
    }

    @GetMapping("/batches/new")
    public String newBatch(Model model) {
        model.addAttribute("form", new BatchForm());
        addBatchFormData(model);
        return "inventory/batch-form";
    }

    @PostMapping("/batches/save")
    public String saveBatch(@Valid @ModelAttribute("form") BatchForm form, BindingResult result, Model model, RedirectAttributes ra) {
        addBatchFormData(model);
        if (result.hasErrors()) return "inventory/batch-form";
        try {
            MedicineBatch b = inventoryService.registerBatch(form);
            ra.addFlashAttribute("success", "Batch " + b.getBatchNumber() + " registered.");
            return "redirect:/inventory/batches/" + b.getId();
        } catch (BusinessException ex) {
            model.addAttribute("error", ex.getMessage());
            return "inventory/batch-form";
        }
    }

    @GetMapping("/batches/{id}")
    public String batch(@PathVariable Long id, Model model) {
        model.addAttribute("batch", inventoryService.getBatch(id));
        model.addAttribute("movements", inventoryService.batchMovements(id));
        model.addAttribute("sales", inventoryService.batchSales(id));
        return "inventory/batch-view";
    }

    @GetMapping("/adjustments")
    public String adjustments(Model model) {
        addAdjustmentData(model);
        model.addAttribute("form", new AdjustmentForm());
        return "inventory/adjustments";
    }

    @PostMapping("/adjustments/save")
    public String saveAdjustment(@Valid @ModelAttribute("form") AdjustmentForm form, BindingResult result, Model model, RedirectAttributes ra) {
        addAdjustmentData(model);
        if (result.hasErrors()) return "inventory/adjustments";
        try {
            inventoryService.adjust(form);
        } catch (BusinessException ex) {
            model.addAttribute("error", ex.getMessage());
            return "inventory/adjustments";
        }
        ra.addFlashAttribute("success", "Stock adjustment recorded and logged.");
        return "redirect:/inventory/adjustments";
    }

    @GetMapping("/movements")
    public String movements(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to, Model model) {
        LocalDate f = from == null ? LocalDate.now().minusDays(29) : from;
        LocalDate t = to == null ? LocalDate.now() : to;
        model.addAttribute("movements", inventoryService.movements(f, t, 500));
        model.addAttribute("from", f);
        model.addAttribute("to", t);
        return "inventory/movements";
    }

    private void addBatchFormData(Model model) {
        model.addAttribute("medicines", medicineService.activeMedicines());
        model.addAttribute("suppliers", supplierService.active());
    }

    private void addAdjustmentData(Model model) {
        model.addAttribute("batches", inventoryService.batches("", "ALL", 0));
        model.addAttribute("types", AdjustmentType.values());
        model.addAttribute("adjustments", inventoryService.recentAdjustments());
    }
}
