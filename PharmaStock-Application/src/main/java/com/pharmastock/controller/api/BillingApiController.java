package com.pharmastock.controller.api;

import com.pharmastock.dto.SaleRequest;
import com.pharmastock.entity.Customer;
import com.pharmastock.entity.Medicine;
import com.pharmastock.entity.Sale;
import com.pharmastock.exception.BusinessException;
import com.pharmastock.exception.ResourceNotFoundException;
import com.pharmastock.service.CustomerService;
import com.pharmastock.service.MedicineService;
import com.pharmastock.service.SalesService;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** JSON endpoints used by the billing screen. All require login; CSRF token is sent as X-CSRF-TOKEN. */
@RestController
@RequestMapping("/api")
public class BillingApiController {
    private final MedicineService medicineService;
    private final CustomerService customerService;
    private final SalesService salesService;

    public BillingApiController(MedicineService medicineService, CustomerService customerService, SalesService salesService) {
        this.medicineService = medicineService;
        this.customerService = customerService;
        this.salesService = salesService;
    }

    @GetMapping("/medicines/search")
    public List<Map<String, Object>> searchMedicines(@RequestParam(defaultValue = "") String q) {
        if (q.trim().length() < 2) return List.of();
        return medicineService.lookup(q, 15);
    }

    @GetMapping("/medicines/barcode/{code}")
    public Map<String, Object> byBarcode(@PathVariable String code) {
        Medicine m = medicineService.findByBarcode(code);
        if (m == null || !m.isActive()) throw new ResourceNotFoundException("No active medicine with barcode " + code);
        return medicineService.toLookup(m);
    }

    @GetMapping("/customers/search")
    public List<Map<String, Object>> searchCustomers(@RequestParam(defaultValue = "") String q) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Customer c : customerService.search(q, 10)) out.add(customerMap(c));
        return out;
    }

    @PostMapping("/customers")
    public Map<String, Object> quickRegister(@RequestBody Map<String, String> body) {
        String name = body.getOrDefault("name", "").trim();
        String phone = body.getOrDefault("phone", "").trim();
        if (name.isEmpty() || phone.isEmpty()) throw new BusinessException("Customer name and phone are required");
        if (!phone.matches("[0-9+()\\- ]{6,20}")) throw new BusinessException("Enter a valid phone number");
        Customer c = new Customer();
        c.setName(name);
        c.setPhone(phone);
        return customerMap(customerService.save(c));
    }

    @PostMapping("/sales")
    public Map<String, Object> createSale(@RequestBody SaleRequest request) {
        Sale sale = salesService.createSale(request);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("saleId", sale.getId());
        out.put("invoiceNumber", sale.getInvoiceNumber());
        out.put("total", sale.getGrandTotal());
        out.put("redirect", "/sales/" + sale.getId());
        return out;
    }

    private Map<String, Object> customerMap(Customer c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("name", c.getName());
        m.put("phone", c.getPhone());
        return m;
    }
}
