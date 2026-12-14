package com.pharmastock.controller;

import com.pharmastock.dto.PurchaseForm;
import com.pharmastock.dto.ReceiveForm;
import com.pharmastock.entity.PaymentMethod;
import com.pharmastock.entity.PurchaseOrder;
import com.pharmastock.entity.PurchaseStatus;
import com.pharmastock.exception.BusinessException;
import com.pharmastock.service.MedicineService;
import com.pharmastock.service.PurchaseService;
import com.pharmastock.service.SupplierService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;

@Controller
@RequestMapping("/purchases")
public class PurchaseController {
    private final PurchaseService purchaseService;
    private final SupplierService supplierService;
    private final MedicineService medicineService;

    public PurchaseController(PurchaseService purchaseService, SupplierService supplierService, MedicineService medicineService) {
        this.purchaseService = purchaseService;
        this.supplierService = supplierService;
        this.medicineService = medicineService;
    }

    @GetMapping
    public String list(@RequestParam(required = false) String status, @RequestParam(required = false) Long supplierId, Model model) {
        PurchaseStatus st = null;
        if (status != null && !status.isBlank()) {
            try {
                st = PurchaseStatus.valueOf(status);
            } catch (IllegalArgumentException ignored) {
                // unknown filter value: show all
            }
        }
        model.addAttribute("orders", purchaseService.list(st, supplierId));
        model.addAttribute("suppliers", supplierService.search(""));
        model.addAttribute("statuses", PurchaseStatus.values());
        model.addAttribute("status", status == null ? "" : status);
        model.addAttribute("supplierId", supplierId);
        return "purchases/list";
    }

    private void formData(Model model) {
        model.addAttribute("suppliers", supplierService.active());
        model.addAttribute("medicines", medicineService.activeMedicines());
    }

    @GetMapping("/new")
    public String create(Model model) {
        formData(model);
        model.addAttribute("form", new PurchaseForm());
        return "purchases/form";
    }

    @GetMapping("/{id}/edit")
    public String edit(@PathVariable Long id, Model model, RedirectAttributes ra) {
        PurchaseOrder po = purchaseService.get(id);
        if (!po.isEditable()) {
            ra.addFlashAttribute("error", "Only draft purchase orders can be edited.");
            return "redirect:/purchases/" + id;
        }
        formData(model);
        model.addAttribute("form", purchaseService.toForm(po));
        return "purchases/form";
    }

    @PostMapping("/save")
    public String save(@Valid @ModelAttribute("form") PurchaseForm form, BindingResult result, Model model, RedirectAttributes ra) {
        formData(model);
        if (result.hasErrors()) return "purchases/form";
        try {
            PurchaseOrder po = purchaseService.save(form);
            ra.addFlashAttribute("success", "Purchase order " + po.getPoNumber() + " saved as " + po.getStatus().getLabel() + ".");
            return "redirect:/purchases/" + po.getId();
        } catch (BusinessException ex) {
            model.addAttribute("error", ex.getMessage());
            return "purchases/form";
        }
    }

    @GetMapping("/{id}")
    public String view(@PathVariable Long id, Model model) {
        model.addAttribute("po", purchaseService.get(id));
        model.addAttribute("payments", purchaseService.payments(id));
        model.addAttribute("methods", PaymentMethod.values());
        return "purchases/view";
    }

    @PostMapping("/{id}/confirm")
    public String confirm(@PathVariable Long id, RedirectAttributes ra) {
        purchaseService.confirm(id);
        ra.addFlashAttribute("success", "Order confirmed. Stock increases only after goods are received.");
        return "redirect:/purchases/" + id;
    }

    @PostMapping("/{id}/cancel")
    public String cancel(@PathVariable Long id, RedirectAttributes ra) {
        purchaseService.cancel(id);
        ra.addFlashAttribute("success", "Purchase order cancelled.");
        return "redirect:/purchases/" + id;
    }

    @GetMapping("/{id}/receive")
    public String receiveForm(@PathVariable Long id, Model model, RedirectAttributes ra) {
        PurchaseOrder po = purchaseService.get(id);
        if (!po.isReceivable()) {
            ra.addFlashAttribute("error", "This order is not awaiting receipt.");
            return "redirect:/purchases/" + id;
        }
        model.addAttribute("po", po);
        return "purchases/receive";
    }

    @PostMapping("/{id}/receive")
    public String receive(@PathVariable Long id, @ModelAttribute ReceiveForm form, Model model, RedirectAttributes ra) {
        try {
            PurchaseOrder po = purchaseService.receive(id, form);
            ra.addFlashAttribute("success", "Stock received. Order is now " + po.getStatus().getLabel() + ".");
            return "redirect:/purchases/" + id;
        } catch (BusinessException ex) {
            model.addAttribute("po", purchaseService.get(id));
            model.addAttribute("error", ex.getMessage());
            return "purchases/receive";
        }
    }

    @PostMapping("/{id}/payment")
    public String payment(@PathVariable Long id, @RequestParam BigDecimal amount, @RequestParam PaymentMethod method,
                          @RequestParam(required = false) String reference, RedirectAttributes ra) {
        purchaseService.addPayment(id, amount, method, reference);
        ra.addFlashAttribute("success", "Payment recorded.");
        return "redirect:/purchases/" + id;
    }
}
