package com.pharmastock.controller;

import com.pharmastock.entity.MedicineCategory;
import com.pharmastock.exception.BusinessException;
import com.pharmastock.service.CategoryService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/categories")
public class CategoryController {
    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    private String render(Model model, MedicineCategory form) {
        model.addAttribute("categories", categoryService.all());
        model.addAttribute("counts", categoryService.medicineCounts());
        model.addAttribute("form", form);
        return "categories/list";
    }

    @GetMapping
    public String list(Model model) {
        return render(model, new MedicineCategory());
    }

    @GetMapping("/{id}/edit")
    public String edit(@PathVariable Long id, Model model) {
        return render(model, categoryService.get(id));
    }

    @PostMapping("/save")
    public String save(@Valid @ModelAttribute("form") MedicineCategory form, BindingResult result, Model model, RedirectAttributes ra) {
        if (result.hasErrors()) {
            model.addAttribute("categories", categoryService.all());
            model.addAttribute("counts", categoryService.medicineCounts());
            return "categories/list";
        }
        try {
            categoryService.save(form);
        } catch (BusinessException ex) {
            model.addAttribute("error", ex.getMessage());
            return render(model, form);
        }
        ra.addFlashAttribute("success", "Category saved.");
        return "redirect:/categories";
    }

    @PostMapping("/{id}/toggle")
    public String toggle(@PathVariable Long id, RedirectAttributes ra) {
        categoryService.toggle(id);
        ra.addFlashAttribute("success", "Category status updated.");
        return "redirect:/categories";
    }
}
