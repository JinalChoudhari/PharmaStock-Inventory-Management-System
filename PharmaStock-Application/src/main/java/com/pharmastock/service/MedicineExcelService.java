package com.pharmastock.service;

import com.pharmastock.dto.ImportResult;
import com.pharmastock.dto.MedicineForm;
import com.pharmastock.entity.Medicine;
import com.pharmastock.entity.MedicineCategory;
import com.pharmastock.exception.BusinessException;
import com.pharmastock.repository.CategoryRepository;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Medicine catalogue import / export through Excel (.xlsx). */
@Service
public class MedicineExcelService {
    private static final String[] HEADERS = {"Name", "Generic Name", "Brand", "Manufacturer", "Category", "Strength",
            "Dosage Form", "HSN", "Tax Rate", "Purchase Price", "Selling Price", "Reorder Level", "Barcode", "Prescription Required"};

    private final MedicineService medicineService;
    private final CategoryRepository categoryRepository;
    private final AuditService auditService;

    public MedicineExcelService(MedicineService medicineService, CategoryRepository categoryRepository, AuditService auditService) {
        this.medicineService = medicineService;
        this.categoryRepository = categoryRepository;
        this.auditService = auditService;
    }

    public byte[] template() {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Medicines");
            Row h = sheet.createRow(0);
            for (int i = 0; i < HEADERS.length; i++) h.createCell(i).setCellValue(HEADERS[i]);
            Row ex = sheet.createRow(1);
            String[] sample = {"Paracetamol 500mg", "Paracetamol", "Calpol", "GSK", "Tablets", "500 mg", "Tablet", "30049099", "12", "1.20", "2.00", "50", "", "N"};
            for (int i = 0; i < sample.length; i++) ex.createCell(i).setCellValue(sample[i]);
            for (int i = 0; i < HEADERS.length; i++) sheet.autoSizeColumn(i);
            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    public byte[] export(List<Medicine> medicines, Map<Long, Long> stock) {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Medicines");
            String[] cols = {"Code", "Name", "Generic Name", "Brand", "Manufacturer", "Category", "Strength", "Dosage Form", "HSN",
                    "Tax Rate", "Purchase Price", "Selling Price", "Reorder Level", "Barcode", "Prescription Required", "Saleable Stock", "Status"};
            Row h = sheet.createRow(0);
            CellStyle bold = wb.createCellStyle();
            Font f = wb.createFont();
            f.setBold(true);
            bold.setFont(f);
            for (int i = 0; i < cols.length; i++) {
                Cell c = h.createCell(i);
                c.setCellValue(cols[i]);
                c.setCellStyle(bold);
            }
            int r = 1;
            for (Medicine m : medicines) {
                Row row = sheet.createRow(r++);
                int c = 0;
                row.createCell(c++).setCellValue(m.getCode());
                row.createCell(c++).setCellValue(m.getName());
                row.createCell(c++).setCellValue(nv(m.getGenericName()));
                row.createCell(c++).setCellValue(nv(m.getBrand()));
                row.createCell(c++).setCellValue(nv(m.getManufacturer()));
                row.createCell(c++).setCellValue(m.getCategory() == null ? "" : m.getCategory().getName());
                row.createCell(c++).setCellValue(nv(m.getStrength()));
                row.createCell(c++).setCellValue(nv(m.getDosageForm()));
                row.createCell(c++).setCellValue(nv(m.getHsnCode()));
                row.createCell(c++).setCellValue(m.getTaxRate().doubleValue());
                row.createCell(c++).setCellValue(m.getPurchasePrice().doubleValue());
                row.createCell(c++).setCellValue(m.getSellingPrice().doubleValue());
                row.createCell(c++).setCellValue(m.getReorderLevel());
                row.createCell(c++).setCellValue(nv(m.getBarcode()));
                row.createCell(c++).setCellValue(m.isRequiresPrescription() ? "Y" : "N");
                row.createCell(c++).setCellValue(stock.getOrDefault(m.getId(), 0L));
                row.createCell(c).setCellValue(m.isActive() ? "Active" : "Inactive");
            }
            for (int i = 0; i < cols.length; i++) sheet.autoSizeColumn(i);
            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Each row is saved in its own transaction so one bad row never blocks the rest. */
    public ImportResult importFile(MultipartFile file) {
        ImportResult result = new ImportResult();
        if (file == null || file.isEmpty()) throw new BusinessException("Choose an .xlsx file to import");
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
        if (!name.endsWith(".xlsx")) throw new BusinessException("Only .xlsx files are supported");
        DataFormatter fmt = new DataFormatter();
        try (InputStream in = file.getInputStream(); Workbook wb = new XSSFWorkbook(in)) {
            Sheet sheet = wb.getSheetAt(0);
            Row header = sheet.getRow(0);
            if (header == null) throw new BusinessException("The file is empty");
            Map<String, Integer> col = new HashMap<>();
            for (Cell c : header) col.put(fmt.formatCellValue(c).trim().toLowerCase().replace(" ", ""), c.getColumnIndex());
            if (!col.containsKey("name") || !col.containsKey("category"))
                throw new BusinessException("The first row must contain the columns 'Name' and 'Category' (see the template)");

            for (int r = 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (row == null) continue;
                String medName = get(row, col, "name", fmt);
                if (medName.isEmpty()) continue;
                int line = r + 1;
                try {
                    String catName = get(row, col, "category", fmt);
                    if (catName.isEmpty()) throw new BusinessException("Category is required");
                    MedicineCategory category = categoryRepository.findByNameIgnoreCase(catName).orElseGet(() -> {
                        MedicineCategory nc = new MedicineCategory();
                        nc.setName(catName);
                        return categoryRepository.save(nc);
                    });
                    MedicineForm f = new MedicineForm();
                    f.setName(medName);
                    f.setGenericName(get(row, col, "genericname", fmt));
                    f.setBrand(get(row, col, "brand", fmt));
                    f.setManufacturer(get(row, col, "manufacturer", fmt));
                    f.setCategoryId(category.getId());
                    f.setStrength(get(row, col, "strength", fmt));
                    f.setDosageForm(get(row, col, "dosageform", fmt));
                    f.setHsnCode(get(row, col, "hsn", fmt));
                    f.setTaxRate(dec(get(row, col, "taxrate", fmt), "Tax rate"));
                    f.setPurchasePrice(dec(get(row, col, "purchaseprice", fmt), "Purchase price"));
                    f.setSellingPrice(dec(get(row, col, "sellingprice", fmt), "Selling price"));
                    String reorder = get(row, col, "reorderlevel", fmt);
                    f.setReorderLevel(reorder.isEmpty() ? 10 : (int) Double.parseDouble(reorder));
                    f.setBarcode(get(row, col, "barcode", fmt));
                    String rx = get(row, col, "prescriptionrequired", fmt).toUpperCase();
                    f.setRequiresPrescription(rx.startsWith("Y") || rx.equals("TRUE"));
                    if (f.getTaxRate().compareTo(new BigDecimal("100")) > 0) throw new BusinessException("Tax rate cannot exceed 100");
                    medicineService.save(f);
                    result.incrementCreated();
                } catch (BusinessException | NumberFormatException ex) {
                    result.incrementSkipped();
                    result.getErrors().add("Row " + line + " (" + medName + "): " + ex.getMessage());
                }
            }
        } catch (IOException e) {
            throw new BusinessException("Could not read the Excel file");
        }
        auditService.log("MEDICINE_IMPORT", "Imported medicines from Excel: " + result.getCreated() + " created, " + result.getSkipped() + " skipped", null);
        return result;
    }

    private String get(Row row, Map<String, Integer> col, String key, DataFormatter fmt) {
        Integer idx = col.get(key);
        if (idx == null) return "";
        Cell c = row.getCell(idx);
        return c == null ? "" : fmt.formatCellValue(c).trim();
    }

    private BigDecimal dec(String s, String label) {
        if (s.isEmpty()) return BigDecimal.ZERO;
        try {
            return new BigDecimal(s.replace(",", ""));
        } catch (NumberFormatException e) {
            throw new BusinessException(label + " is not a valid number");
        }
    }

    private String nv(String s) { return s == null ? "" : s; }
}
