package com.pharmastock.controller;

import com.pharmastock.entity.PharmacyProfile;
import com.pharmastock.exception.BusinessException;
import com.pharmastock.service.ProfileService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/settings")
public class SettingsController {
    private final ProfileService profileService;

    public SettingsController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping("/profile")
    public String profile(Model model) {
        model.addAttribute("form", profileService.get());
        return "settings/profile";
    }

    @PostMapping("/profile")
    public String saveProfile(@ModelAttribute("form") PharmacyProfile form, Model model, RedirectAttributes ra) {
        try {
            profileService.updateProfile(form);
        } catch (BusinessException ex) {
            model.addAttribute("error", ex.getMessage());
            return "settings/profile";
        }
        ra.addFlashAttribute("success", "Pharmacy profile saved.");
        return "redirect:/settings/profile";
    }

    @GetMapping("/system")
    public String system(Model model) {
        model.addAttribute("form", profileService.get());
        return "settings/system";
    }

    @PostMapping("/system")
    public String saveSystem(@ModelAttribute("form") PharmacyProfile form, Model model, RedirectAttributes ra) {
        try {
            profileService.updateSystem(form);
        } catch (BusinessException ex) {
            model.addAttribute("error", ex.getMessage());
            return "settings/system";
        }
        ra.addFlashAttribute("success", "System settings saved.");
        return "redirect:/settings/system";
    }
}
