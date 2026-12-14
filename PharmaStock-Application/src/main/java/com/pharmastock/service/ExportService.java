package com.pharmastock.service;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.pharmastock.dto.ReportData;
import com.pharmastock.entity.PharmacyProfile;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** PDF and Excel exports of generic report data. */
@Service
public class ExportService {
    private static final Color GREEN = new Color(27, 94, 63);
    private static final Color LIGHT = new Color(238, 245, 240);

    public byte[] toExcel(ReportData report) {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet(safeSheetName(report.getTitle()));
            CellStyle head = wb.createCellStyle();
            org.apache.poi.ss.usermodel.Font f = wb.createFont();
            f.setBold(true);
            f.setColor(IndexedColors.WHITE.getIndex());
            head.setFont(f);
            head.setFillForegroundColor(IndexedColors.DARK_GREEN.getIndex());
            head.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            CellStyle bold = wb.createCellStyle();
            org.apache.poi.ss.usermodel.Font bf = wb.createFont();
            bf.setBold(true);
            bold.setFont(bf);

            int r = 0;
            Row titleRow = sheet.createRow(r++);
            titleRow.createCell(0).setCellValue(report.getTitle());
            titleRow.getCell(0).setCellStyle(bold);
            if (report.getSubtitle() != null) sheet.createRow(r++).createCell(0).setCellValue(report.getSubtitle());
            r++;
            Row hr = sheet.createRow(r++);
            for (int i = 0; i < report.getHeaders().size(); i++) {
                Cell c = hr.createCell(i);
                c.setCellValue(report.getHeaders().get(i));
                c.setCellStyle(head);
            }
            for (List<String> row : report.getRows()) {
                Row xr = sheet.createRow(r++);
                for (int i = 0; i < row.size(); i++) setCell(xr.createCell(i), row.get(i), null);
            }
            if (report.getFooter() != null) {
                Row xr = sheet.createRow(r);
                for (int i = 0; i < report.getFooter().size(); i++) setCell(xr.createCell(i), report.getFooter().get(i), bold);
            }
            for (int i = 0; i < report.getHeaders().size(); i++) sheet.autoSizeColumn(i);
            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Could not create Excel file", e);
        }
    }

    private void setCell(Cell cell, String value, CellStyle style) {
        if (value != null && value.matches("^-?(0|[1-9]\\d{0,13})(\\.\\d+)?$")) {
            cell.setCellValue(Double.parseDouble(value));
        } else {
            cell.setCellValue(value == null ? "" : value);
        }
        if (style != null) cell.setCellStyle(style);
    }

    private String safeSheetName(String name) {
        String s = name.replaceAll("[\\\\/?*\\[\\]:]", " ");
        return s.length() > 30 ? s.substring(0, 30) : s;
    }

    public byte[] toPdf(ReportData report, PharmacyProfile profile) {
        int cols = report.getHeaders().size();
        Document doc = new Document(cols > 6 ? PageSize.A4.rotate() : PageSize.A4, 30, 30, 30, 30);
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PdfWriter.getInstance(doc, out);
            doc.open();
            Font title = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, Font.BOLD, GREEN);
            Font sub = FontFactory.getFont(FontFactory.HELVETICA, 9, Font.NORMAL, Color.DARK_GRAY);
            Font headFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, Font.BOLD, Color.WHITE);
            Font cellFont = FontFactory.getFont(FontFactory.HELVETICA, 8, Font.NORMAL, Color.BLACK);
            Font boldFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, Font.BOLD, Color.BLACK);

            doc.add(new Paragraph(profile.getName(), title));
            doc.add(new Paragraph(report.getTitle(), FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12, Font.BOLD, Color.BLACK)));
            if (report.getSubtitle() != null) doc.add(new Paragraph(report.getSubtitle(), sub));
            doc.add(new Paragraph("Generated " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm")), sub));
            doc.add(new Paragraph(" "));

            PdfPTable table = new PdfPTable(cols);
            table.setWidthPercentage(100);
            table.setHeaderRows(1);
            for (String h : report.getHeaders()) {
                PdfPCell c = new PdfPCell(new Phrase(h, headFont));
                c.setBackgroundColor(GREEN);
                c.setPadding(4);
                table.addCell(c);
            }
            boolean alt = false;
            for (List<String> row : report.getRows()) {
                for (int i = 0; i < cols; i++) {
                    PdfPCell c = new PdfPCell(new Phrase(i < row.size() ? row.get(i) : "", cellFont));
                    c.setPadding(3);
                    if (alt) c.setBackgroundColor(LIGHT);
                    table.addCell(c);
                }
                alt = !alt;
            }
            if (report.getFooter() != null) {
                for (int i = 0; i < cols; i++) {
                    PdfPCell c = new PdfPCell(new Phrase(i < report.getFooter().size() ? report.getFooter().get(i) : "", boldFont));
                    c.setPadding(4);
                    c.setBackgroundColor(new Color(220, 235, 225));
                    table.addCell(c);
                }
            }
            doc.add(table);
            if (report.getRows().isEmpty()) doc.add(new Paragraph("No records found for the selected filters.", sub));
            doc.close();
            return out.toByteArray();
        } catch (DocumentException | IOException e) {
            throw new IllegalStateException("Could not create PDF", e);
        }
    }
}
