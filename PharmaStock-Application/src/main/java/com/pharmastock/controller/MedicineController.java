package com.pharmastock.controller;

import com.pharmastock.dto.ImportResult;
import com.pharmastock.dto.MedicineForm;
import com.pharmastock.entity.Medicine;
import com.pharmastock.exception.BusinessException;
import com.pharmastock.service.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/medicines")
public class MedicineController {
    private final MedicineService medicineService;
    private final CategoryService categoryService;
    private final InventoryService inventoryService;
    private final MedicineExcelService excelService;

    public MedicineController(MedicineService medicineService, CategoryService categoryService,
                              InventoryService inventoryService, MedicineExcelService excelService) {
        this.medicineService = medicineService;
        this.categoryService = categoryService;
        this.inventoryService = inventoryService;
        this.excelService = excelService;
    }

    @GetMapping
    public String list(@RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "0") Long categoryId,
                       @RequestParam(defaultValue = "") String manufacturer, @RequestParam(defaultValue = "1") int status,
                       Model model) {
        model.addAttribute("medicines", medicineService.search(q, categoryId, manufacturer, status));
        model.addAttribute("stock", medicineService.stockMap());
        model.addAttribute("categories", categoryService.all());
        model.addAttribute("q", q);
        model.addAttribute("categoryId", categoryId);
        model.addAttribute("manufacturer", manufacturer);
        model.addAttribute("status", status);
        return "medicines/list";
    }

    @GetMapping("/{id}")
    public String view(@PathVariable Long id, Model model) {
        Medicine m = medicineService.get(id);
        model.addAttribute("medicine", m);
        model.addAttribute("batches", inventoryService.batchesForMedicine(id));
        model.addAttribute("movements", inventoryService.medicineMovements(id, 25));
        model.addAttribute("saleable", medicineService.stockMap().getOrDefault(id, 0L));
        return "medicines/view";
    }

    @GetMapping("/manage/new")
    public String create(Model model) {
        model.addAttribute("form", medicineService.newForm());
        model.addAttribute("categories", categoryService.active());
        return "medicines/form";
    }

    @GetMapping("/manage/{id}/edit")
    public String edit(@PathVariable Long id, Model model) {
        model.addAttribute("form", medicineService.toForm(medicineService.get(id)));
        model.addAttribute("categories", categoryService.active());
        return "medicines/form";
    }

    @PostMapping("/manage/save")
    public String save(@Valid @ModelAttribute("form") MedicineForm form, BindingResult result, Model model, RedirectAttributes ra) {
        model.addAttribute("categories", categoryService.active());
        if (result.hasErrors()) return "medicines/form";
        try {
            Medicine m = medicineService.save(form);
            ra.addFlashAttribute("success", "Medicine " + m.getName() + " saved (" + m.getCode() + ").");
            return "redirect:/medicines/" + m.getId();
        } catch (BusinessException ex) {
            model.addAttribute("error", ex.getMessage());
            return "medicines/form";
        }
    }

    @PostMapping("/manage/{id}/toggle")
    public String toggle(@PathVariable Long id, RedirectAttributes ra) {
        medicineService.toggleActive(id);
        ra.addFlashAttribute("success", "Medicine status updated. Historical records are preserved.");
        return "redirect:/medicines?status=0";
    }

    @PostMapping("/manage/import")
    public String importExcel(@RequestParam("file") MultipartFile file, RedirectAttributes ra) {
        ImportResult result = excelService.importFile(file);
        ra.addFlashAttribute("success", "Import finished: " + result.getCreated() + " medicines added, " + result.getSkipped() + " skipped.");
        if (!result.getErrors().isEmpty()) ra.addFlashAttribute("importErrors", result.getErrors());
        return "redirect:/medicines";
    }

    @GetMapping("/manage/export")
    public ResponseEntity<byte[]> export() {
        byte[] data = excelService.export(medicineService.search("", 0L, "", 0), medicineService.stockMap());
        return xlsx(data, "medicines.xlsx");
    }

    @GetMapping("/manage/template")
    public ResponseEntity<byte[]> template() {
        return xlsx(excelService.template(), "medicine-import-template.xlsx");
    }

    @GetMapping("/manage/{id}/barcode")
    public String barcode(@PathVariable Long id, @RequestParam(defaultValue = "12") int copies, Model model) {
        model.addAttribute("medicine", medicineService.get(id));
        model.addAttribute("copies", Math.max(1, Math.min(copies, 200)));
        return "medicines/barcode";
    }

    private ResponseEntity<byte[]> xlsx(byte[] data, String filename) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(data);
    }
}
