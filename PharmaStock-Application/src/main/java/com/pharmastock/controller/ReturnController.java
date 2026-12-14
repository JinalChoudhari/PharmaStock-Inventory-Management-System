package com.pharmastock.controller;

import com.pharmastock.dto.CustomerReturnForm;
import com.pharmastock.dto.SupplierReturnForm;
import com.pharmastock.entity.*;
import com.pharmastock.exception.BusinessException;
import com.pharmastock.service.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/returns")
public class ReturnController {
    private final ReturnService returnService;
    private final SupplierService supplierService;
    private final InventoryService inventoryService;
    private final PurchaseService purchaseService;

    public ReturnController(ReturnService returnService, SupplierService supplierService, InventoryService inventoryService,
                            PurchaseService purchaseService) {
        this.returnService = returnService;
        this.supplierService = supplierService;
        this.inventoryService = inventoryService;
        this.purchaseService = purchaseService;
    }

    // ---- customer returns (all roles; approval is manager/admin) ----

    @GetMapping("/customer")
    public String customerList(Model model) {
        model.addAttribute("returns", returnService.customerReturns());
        return "returns/customer-list";
    }

    @GetMapping("/customer/new")
    public String customerForm(@RequestParam(required = false) String invoice, Model model) {
        model.addAttribute("windowDays", returnService.getReturnWindowDays());
        model.addAttribute("methods", PaymentMethod.values());
        model.addAttribute("invoice", invoice == null ? "" : invoice);
        if (invoice != null && !invoice.isBlank()) {
            Sale sale = returnService.findSaleByInvoice(invoice);
            if (sale == null) model.addAttribute("error", "No invoice found with number " + invoice.trim());
            model.addAttribute("sale", sale);
        }
        return "returns/customer-form";
    }

    @PostMapping("/customer/save")
    public String customerSave(@ModelAttribute CustomerReturnForm form, RedirectAttributes ra) {
        ReturnTransaction r = returnService.createCustomerReturn(form);
        ra.addFlashAttribute("success", "Return " + r.getReturnNumber() + " raised. A manager must inspect and approve it before stock or refund changes.");
        return "redirect:/returns/" + r.getId();
    }

    @GetMapping("/{id}")
    public String view(@PathVariable Long id, Model model) {
        model.addAttribute("ret", returnService.get(id));
        model.addAttribute("dispositions", ReturnDisposition.values());
        return "returns/view";
    }

    @PostMapping("/manage/{id}/approve")
    public String approve(@PathVariable Long id, @RequestParam Map<String, String> params, RedirectAttributes ra) {
        Map<Long, ReturnDisposition> map = new HashMap<>();
        for (Map.Entry<String, String> e : params.entrySet()) {
            if (e.getKey().startsWith("disp_") && !e.getValue().isBlank()) {
                try {
                    map.put(Long.valueOf(e.getKey().substring(5)), ReturnDisposition.valueOf(e.getValue()));
                } catch (IllegalArgumentException ex) {
                    throw new BusinessException("Invalid inspection outcome");
                }
            }
        }
        returnService.approve(id, map);
        ra.addFlashAttribute("success", "Return approved. Refund recorded and stock updated according to inspection.");
        return "redirect:/returns/" + id;
    }

    @PostMapping("/manage/{id}/reject")
    public String reject(@PathVariable Long id, @RequestParam(required = false) String remarks, RedirectAttributes ra) {
        returnService.reject(id, remarks);
        ra.addFlashAttribute("success", "Return rejected.");
        return "redirect:/returns/" + id;
    }

    // ---- supplier returns (manager / admin) ----

    @GetMapping("/supplier")
    public String supplierList(Model model) {
        model.addAttribute("returns", returnService.supplierReturns());
        return "returns/supplier-list";
    }

    @GetMapping("/supplier/new")
    public String supplierForm(@RequestParam(required = false) Long supplierId, Model model) {
        model.addAttribute("suppliers", supplierService.active());
        model.addAttribute("supplierId", supplierId);
        if (supplierId != null) {
            List<MedicineBatch> batches = inventoryService.batchesForSupplier(supplierId).stream()
                    .filter(b -> b.getSaleableQty() + b.getQuarantinedQty() + b.getDamagedQty() + b.getExpiredQty() > 0).toList();
            model.addAttribute("batches", batches);
            model.addAttribute("orders", purchaseService.list(null, supplierId));
        }
        model.addAttribute("sources", StockSource.values());
        return "returns/supplier-form";
    }

    @PostMapping("/supplier/save")
    public String supplierSave(@ModelAttribute SupplierReturnForm form, RedirectAttributes ra) {
        ReturnTransaction r = returnService.createSupplierReturn(form);
        ra.addFlashAttribute("success", "Supplier return " + r.getReturnNumber() + " completed. Credit recorded.");
        return "redirect:/returns/" + r.getId();
    }
}
