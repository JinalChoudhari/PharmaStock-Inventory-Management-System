package com.pharmastock.controller;

import com.pharmastock.entity.Supplier;
import com.pharmastock.entity.ReturnType;
import com.pharmastock.exception.BusinessException;
import com.pharmastock.service.PurchaseService;
import com.pharmastock.service.SupplierService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/suppliers")
public class SupplierController {
    private final SupplierService supplierService;
    private final PurchaseService purchaseService;

    public SupplierController(SupplierService supplierService, PurchaseService purchaseService) {
        this.supplierService = supplierService;
        this.purchaseService = purchaseService;
    }

    @GetMapping
    public String list(@RequestParam(defaultValue = "") String q, Model model) {
        model.addAttribute("suppliers", supplierService.search(q));
        model.addAttribute("q", q);
        return "suppliers/list";
    }

    @GetMapping("/new")
    public String create(Model model) {
        model.addAttribute("supplier", new Supplier());
        return "suppliers/form";
    }

    @GetMapping("/{id}/edit")
    public String edit(@PathVariable Long id, Model model) {
        model.addAttribute("supplier", supplierService.get(id));
        return "suppliers/form";
    }

    @GetMapping("/{id}")
    public String view(@PathVariable Long id, Model model) {
        model.addAttribute("supplier", supplierService.get(id));
        model.addAttribute("summary", supplierService.summary(id));
        model.addAttribute("orders", purchaseService.list(null, id));
        return "suppliers/view";
    }

    @PostMapping("/save")
    public String save(@Valid @ModelAttribute("supplier") Supplier supplier, BindingResult result, Model model, RedirectAttributes ra) {
        if (result.hasErrors()) return "suppliers/form";
        try {
            Supplier saved = supplierService.save(supplier);
            ra.addFlashAttribute("success", "Supplier " + saved.getName() + " saved.");
            return "redirect:/suppliers/" + saved.getId();
        } catch (BusinessException ex) {
            model.addAttribute("error", ex.getMessage());
            return "suppliers/form";
        }
    }

    @PostMapping("/{id}/toggle")
    public String toggle(@PathVariable Long id, RedirectAttributes ra) {
        supplierService.toggle(id);
        ra.addFlashAttribute("success", "Supplier status updated.");
        return "redirect:/suppliers";
    }
}
