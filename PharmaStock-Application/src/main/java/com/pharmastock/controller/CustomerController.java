package com.pharmastock.controller;

import com.pharmastock.entity.Customer;
import com.pharmastock.exception.BusinessException;
import com.pharmastock.service.CustomerService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/customers")
public class CustomerController {
    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @GetMapping
    public String list(@RequestParam(defaultValue = "") String q, Model model) {
        model.addAttribute("customers", customerService.search(q, 300));
        model.addAttribute("q", q);
        return "customers/list";
    }

    @GetMapping("/new")
    public String create(Model model) {
        model.addAttribute("customer", new Customer());
        return "customers/form";
    }

    @GetMapping("/{id}/edit")
    public String edit(@PathVariable Long id, Model model) {
        model.addAttribute("customer", customerService.get(id));
        return "customers/form";
    }

    @GetMapping("/{id}")
    public String view(@PathVariable Long id, Model model) {
        model.addAttribute("customer", customerService.get(id));
        model.addAttribute("sales", customerService.history(id));
        model.addAttribute("total", customerService.totalPurchases(id));
        return "customers/view";
    }

    @PostMapping("/save")
    public String save(@Valid @ModelAttribute("customer") Customer customer, BindingResult result, Model model, RedirectAttributes ra) {
        if (result.hasErrors()) return "customers/form";
        try {
            Customer saved = customerService.save(customer);
            ra.addFlashAttribute("success", "Customer " + saved.getName() + " saved.");
            return "redirect:/customers/" + saved.getId();
        } catch (BusinessException ex) {
            model.addAttribute("error", ex.getMessage());
            return "customers/form";
        }
    }
}
