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
import com.pharmastock.entity.PharmacyProfile;
import com.pharmastock.entity.Sale;
import com.pharmastock.entity.SaleItem;
import com.pharmastock.entity.SaleStatus;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;

/** Printable PDF invoice (OpenPDF). The standard PDF font has no rupee sign, so amounts use "Rs.". */
@Service
public class InvoicePdfService {
    private static final Color GREEN = new Color(27, 94, 63);

    private static String rs(BigDecimal v) {
        return "Rs. " + v.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
    }

    public byte[] invoice(Sale sale, PharmacyProfile p) {
        Document doc = new Document(PageSize.A4, 36, 36, 36, 36);
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PdfWriter.getInstance(doc, out);
            doc.open();
            Font h1 = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18, Font.BOLD, GREEN);
            Font bold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Font.BOLD, Color.BLACK);
            Font norm = FontFactory.getFont(FontFactory.HELVETICA, 9, Font.NORMAL, Color.BLACK);
            Font small = FontFactory.getFont(FontFactory.HELVETICA, 8, Font.NORMAL, Color.DARK_GRAY);
            Font head = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, Font.BOLD, Color.WHITE);

            doc.add(new Paragraph(p.getName(), h1));
            if (p.getAddress() != null) doc.add(new Paragraph(p.getAddress(), small));
            StringBuilder contact = new StringBuilder();
            if (p.getPhone() != null) contact.append("Phone: ").append(p.getPhone()).append("   ");
            if (p.getEmail() != null) contact.append("Email: ").append(p.getEmail());
            if (contact.length() > 0) doc.add(new Paragraph(contact.toString(), small));
            StringBuilder reg = new StringBuilder();
            if (p.getGstin() != null) reg.append("GSTIN: ").append(p.getGstin()).append("   ");
            if (p.getDrugLicense() != null) reg.append("Drug Licence: ").append(p.getDrugLicense());
            if (reg.length() > 0) doc.add(new Paragraph(reg.toString(), small));
            doc.add(new Paragraph(" "));

            PdfPTable meta = new PdfPTable(2);
            meta.setWidthPercentage(100);
            meta.addCell(plain("TAX INVOICE" + (sale.getStatus() == SaleStatus.CANCELLED ? "  (CANCELLED)" : ""), bold));
            meta.addCell(plainRight("Invoice No: " + sale.getInvoiceNumber(), bold));
            meta.addCell(plain("Customer: " + sale.getCustomerName()
                    + (sale.getCustomer() != null && sale.getCustomer().getPhone() != null ? "  (" + sale.getCustomer().getPhone() + ")" : ""), norm));
            meta.addCell(plainRight("Date: " + sale.getSaleDate().format(DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm")), norm));
            meta.addCell(plain("Payment: " + sale.getPaymentMethod().getLabel(), norm));
            meta.addCell(plainRight("Billed by: " + (sale.getCreatedBy() == null ? "-" : sale.getCreatedBy().getFullName()), norm));
            doc.add(meta);
            doc.add(new Paragraph(" "));

            PdfPTable t = new PdfPTable(new float[]{4, 26, 12, 10, 7, 12, 11, 9, 13});
            t.setWidthPercentage(100);
            for (String h : new String[]{"#", "Medicine", "Batch", "Expiry", "Qty", "Unit price", "Discount", "Tax", "Total"}) {
                PdfPCell c = new PdfPCell(new Phrase(h, head));
                c.setBackgroundColor(GREEN);
                c.setPadding(4);
                t.addCell(c);
            }
            int n = 1;
            for (SaleItem i : sale.getItems()) {
                t.addCell(cell(String.valueOf(n++), norm, Element.ALIGN_LEFT));
                t.addCell(cell(i.getMedicine().getName() + (i.getMedicine().getStrength() == null ? "" : " " + i.getMedicine().getStrength()), norm, Element.ALIGN_LEFT));
                t.addCell(cell(i.getBatch().getBatchNumber(), norm, Element.ALIGN_LEFT));
                t.addCell(cell(i.getBatch().getExpiryDate().toString(), norm, Element.ALIGN_LEFT));
                t.addCell(cell(String.valueOf(i.getQuantity()), norm, Element.ALIGN_RIGHT));
                t.addCell(cell(i.getUnitPrice().setScale(2).toPlainString(), norm, Element.ALIGN_RIGHT));
                t.addCell(cell(i.getDiscountAmount().toPlainString(), norm, Element.ALIGN_RIGHT));
                t.addCell(cell(i.getTaxAmount().toPlainString(), norm, Element.ALIGN_RIGHT));
                t.addCell(cell(i.getLineTotal().toPlainString(), norm, Element.ALIGN_RIGHT));
            }
            doc.add(t);
            doc.add(new Paragraph(" "));

            PdfPTable totals = new PdfPTable(new float[]{70, 30});
            totals.setWidthPercentage(100);
            totalsRow(totals, "Subtotal", rs(sale.getSubtotal()), norm);
            totalsRow(totals, "Discount (" + sale.getDiscountPercent().stripTrailingZeros().toPlainString() + "%)", "- " + rs(sale.getDiscountAmount()), norm);
            totalsRow(totals, "Tax", rs(sale.getTaxAmount()), norm);
            totalsRow(totals, "TOTAL PAYABLE", rs(sale.getGrandTotal()), bold);
            doc.add(totals);

            doc.add(new Paragraph(" "));
            if (p.getInvoiceFooter() != null) doc.add(new Paragraph(p.getInvoiceFooter(), small));
            doc.add(new Paragraph("Medicines once sold are returnable only as per pharmacy policy and applicable law. Keep this invoice for returns.", small));
            doc.close();
            return out.toByteArray();
        } catch (DocumentException | IOException e) {
            throw new IllegalStateException("Could not create invoice PDF", e);
        }
    }

    private PdfPCell plain(String text, Font f) {
        PdfPCell c = new PdfPCell(new Phrase(text, f));
        c.setBorder(com.lowagie.text.Rectangle.NO_BORDER);
        return c;
    }

    private PdfPCell plainRight(String text, Font f) {
        PdfPCell c = plain(text, f);
        c.setHorizontalAlignment(Element.ALIGN_RIGHT);
        return c;
    }

    private PdfPCell cell(String text, Font f, int align) {
        PdfPCell c = new PdfPCell(new Phrase(text, f));
        c.setPadding(3);
        c.setHorizontalAlignment(align);
        return c;
    }

    private void totalsRow(PdfPTable t, String label, String value, Font f) {
        PdfPCell l = plainRight(label, f);
        PdfPCell v = plainRight(value, f);
        t.addCell(l);
        t.addCell(v);
    }
}
