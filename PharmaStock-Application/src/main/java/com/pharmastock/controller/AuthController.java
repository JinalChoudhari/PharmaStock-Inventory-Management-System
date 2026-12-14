package com.pharmastock.controller;

import com.pharmastock.dto.PasswordForm;
import com.pharmastock.exception.BusinessException;
import com.pharmastock.security.CurrentUser;
import com.pharmastock.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AuthController {
    private final UserService userService;

    public AuthController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/")
    public String root() {
        return "redirect:/dashboard";
    }

    @GetMapping("/login")
    public String login() {
        if (CurrentUser.details() != null) return "redirect:/dashboard";
        return "login";
    }

    @GetMapping("/access-denied")
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public String accessDenied() {
        return "error/403";
    }

    @GetMapping("/account")
    public String account(Model model) {
        model.addAttribute("user", userService.current());
        model.addAttribute("passwordForm", new PasswordForm());
        return "account/profile";
    }

    @PostMapping("/account/password")
    public String changePassword(@ModelAttribute PasswordForm form, Model model, RedirectAttributes ra) {
        try {
            userService.changeOwnPassword(form.getCurrentPassword(), form.getNewPassword(), form.getConfirmPassword());
        } catch (BusinessException ex) {
            model.addAttribute("user", userService.current());
            model.addAttribute("passwordForm", new PasswordForm());
            model.addAttribute("error", ex.getMessage());
            return "account/profile";
        }
        ra.addFlashAttribute("success", "Your password was changed.");
        return "redirect:/account";
    }
}
