package com.pharmastock.controller;

import com.pharmastock.entity.PaymentMethod;
import com.pharmastock.entity.Sale;
import com.pharmastock.security.CurrentUser;
import com.pharmastock.service.InvoicePdfService;
import com.pharmastock.service.ProfileService;
import com.pharmastock.service.ReturnService;
import com.pharmastock.service.SalesService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;

@Controller
@RequestMapping("/sales")
public class SalesController {
    private final SalesService salesService;
    private final ProfileService profileService;
    private final InvoicePdfService pdfService;
    private final ReturnService returnService;

    public SalesController(SalesService salesService, ProfileService profileService, InvoicePdfService pdfService, ReturnService returnService) {
        this.salesService = salesService;
        this.profileService = profileService;
        this.pdfService = pdfService;
        this.returnService = returnService;
    }

    @GetMapping("/new")
    public String newSale(Model model) {
        var profile = profileService.get();
        model.addAttribute("maxDiscount", CurrentUser.isManagerOrAdmin() ? profile.getMaxManagerDiscountPercent() : profile.getMaxStaffDiscountPercent());
        model.addAttribute("methods", PaymentMethod.values());
        return "sales/new";
    }

    @GetMapping
    public String history(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                          @RequestParam(defaultValue = "") String q, Model model) {
        LocalDate f = from == null ? LocalDate.now().minusDays(6) : from;
        LocalDate t = to == null ? LocalDate.now() : to;
        String needle = q.trim().toLowerCase();
        var sales = salesService.history(f, t).stream()
                .filter(s -> needle.isEmpty() || s.getInvoiceNumber().toLowerCase().contains(needle)
                        || s.getCustomerName().toLowerCase().contains(needle)).toList();
        model.addAttribute("sales", sales);
        model.addAttribute("from", f);
        model.addAttribute("to", t);
        model.addAttribute("q", q);
        return "sales/history";
    }

    @GetMapping("/{id}")
    public String invoice(@PathVariable Long id, Model model) {
        Sale sale = salesService.get(id);
        model.addAttribute("sale", sale);
        model.addAttribute("returnWindowDays", returnService.getReturnWindowDays());
        return "sales/invoice";
    }

    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable Long id) {
        Sale sale = salesService.get(id);
        byte[] data = pdfService.invoice(sale, profileService.get());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + sale.getInvoiceNumber() + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(data);
    }

    @PostMapping("/manage/cancel/{id}")
    public String cancel(@PathVariable Long id, @RequestParam String reason, RedirectAttributes ra) {
        salesService.cancel(id, reason);
        ra.addFlashAttribute("success", "Invoice cancelled and stock restored.");
        return "redirect:/sales/" + id;
    }
}
