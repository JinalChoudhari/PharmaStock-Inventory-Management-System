package com.pharmastock.controller;

import com.pharmastock.dto.ReportData;
import com.pharmastock.dto.ReportFilter;
import com.pharmastock.dto.ReportKey;
import com.pharmastock.exception.ResourceNotFoundException;
import com.pharmastock.security.CurrentUser;
import com.pharmastock.service.*;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/reports")
public class ReportController {
    private final ReportService reportService;
    private final ExportService exportService;
    private final CategoryService categoryService;
    private final SupplierService supplierService;
    private final ProfileService profileService;

    public ReportController(ReportService reportService, ExportService exportService, CategoryService categoryService,
                            SupplierService supplierService, ProfileService profileService) {
        this.reportService = reportService;
        this.exportService = exportService;
        this.categoryService = categoryService;
        this.supplierService = supplierService;
        this.profileService = profileService;
    }

    private ReportKey resolve(String key) {
        ReportKey k;
        try {
            k = ReportKey.valueOf(key.toUpperCase().replace('-', '_'));
        } catch (IllegalArgumentException e) {
            throw new ResourceNotFoundException("Unknown report");
        }
        if (k.isAdminOnly() && !CurrentUser.isAdmin()) {
            throw new AccessDeniedException("This report is restricted to administrators");
        }
        return k;
    }

    @GetMapping
    public String index(Model model) {
        Map<String, List<ReportKey>> groups = new LinkedHashMap<>();
        for (ReportKey k : ReportKey.values()) {
            if (k.isAdminOnly() && !CurrentUser.isAdmin()) continue;
            groups.computeIfAbsent(k.getGroup(), g -> new java.util.ArrayList<>()).add(k);
        }
        model.addAttribute("groups", groups);
        return "reports/index";
    }

    @GetMapping("/{key}")
    public String show(@PathVariable String key, @ModelAttribute("filter") ReportFilter filter, Model model) {
        ReportKey k = resolve(key);
        ReportData data = reportService.build(k, filter);
        model.addAttribute("key", k);
        model.addAttribute("report", data);
        model.addAttribute("categories", categoryService.all());
        model.addAttribute("suppliers", supplierService.search(""));
        model.addAttribute("keyName", k.name().toLowerCase());
        return "reports/report";
    }

    @GetMapping("/{key}/export")
    public ResponseEntity<byte[]> export(@PathVariable String key, @RequestParam(defaultValue = "pdf") String format,
                                         @ModelAttribute("filter") ReportFilter filter) {
        ReportKey k = resolve(key);
        ReportData data = reportService.build(k, filter);
        String base = k.name().toLowerCase() + "-" + java.time.LocalDate.now();
        if ("xlsx".equalsIgnoreCase(format)) {
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + base + ".xlsx\"")
                    .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                    .body(exportService.toExcel(data));
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + base + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(exportService.toPdf(data, profileService.get()));
    }
}
