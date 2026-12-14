package com.pharmastock.controller;

import com.pharmastock.service.InventoryService;
import com.pharmastock.service.ProfileService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/alerts")
public class AlertController {
    private final InventoryService inventoryService;
    private final ProfileService profileService;

    public AlertController(InventoryService inventoryService, ProfileService profileService) {
        this.inventoryService = inventoryService;
        this.profileService = profileService;
    }

    @GetMapping("/low-stock")
    public String lowStock(Model model) {
        model.addAttribute("low", inventoryService.lowStock());
        model.addAttribute("out", inventoryService.outOfStock());
        return "alerts/low-stock";
    }

    @GetMapping("/expiry")
    public String expiry(@RequestParam(required = false) Integer days, Model model) {
        int window = days == null ? profileService.get().getExpiryAlertDays() : days;
        model.addAttribute("days", window);
        model.addAttribute("near", inventoryService.batches("", "NEAR", window));
        model.addAttribute("expired", inventoryService.batches("", "EXPIRED", 0).stream()
                .filter(b -> b.getSaleableQty() + b.getQuarantinedQty() > 0).toList());
        return "alerts/expiry";
    }
}
