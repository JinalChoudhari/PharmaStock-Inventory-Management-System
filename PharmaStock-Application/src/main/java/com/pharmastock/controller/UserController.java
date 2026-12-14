package com.pharmastock.controller;

import com.pharmastock.dto.UserForm;
import com.pharmastock.entity.User;
import com.pharmastock.exception.BusinessException;
import com.pharmastock.service.UserService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/users")
public class UserController {
    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("users", userService.list());
        return "users/list";
    }

    @GetMapping("/new")
    public String create(Model model) {
        model.addAttribute("form", new UserForm());
        model.addAttribute("roles", userService.roles());
        return "users/form";
    }

    @GetMapping("/{id}/edit")
    public String edit(@PathVariable Long id, Model model) {
        model.addAttribute("form", userService.toForm(userService.get(id)));
        model.addAttribute("roles", userService.roles());
        return "users/form";
    }

    @PostMapping("/save")
    public String save(@Valid @ModelAttribute("form") UserForm form, BindingResult result, Model model, RedirectAttributes ra) {
        model.addAttribute("roles", userService.roles());
        if (result.hasErrors()) return "users/form";
        try {
            User u = userService.save(form);
            ra.addFlashAttribute("success", "User " + u.getUsername() + " saved.");
            return "redirect:/users";
        } catch (BusinessException ex) {
            model.addAttribute("error", ex.getMessage());
            return "users/form";
        }
    }

    @PostMapping("/{id}/toggle")
    public String toggle(@PathVariable Long id, RedirectAttributes ra) {
        userService.toggleActive(id);
        ra.addFlashAttribute("success", "User status updated.");
        return "redirect:/users";
    }

    @PostMapping("/{id}/reset-password")
    public String reset(@PathVariable Long id, @RequestParam String newPassword, RedirectAttributes ra) {
        userService.resetPassword(id, newPassword);
        ra.addFlashAttribute("success", "Password reset. The user's active sessions were ended.");
        return "redirect:/users";
    }
}
