package com.pharmastock.dto;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

public class ReportFilter {
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate from = LocalDate.now().minusDays(29);
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate to = LocalDate.now();
    private Long categoryId = 0L;
    private Long supplierId = 0L;
    private String q = "";
    private String period = "DAILY";
    private int days = 90;

    public LocalDate getFrom() { return from; }
    public void setFrom(LocalDate from) { if (from != null) this.from = from; }
    public LocalDate getTo() { return to; }
    public void setTo(LocalDate to) { if (to != null) this.to = to; }
    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId == null ? 0L : categoryId; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId == null ? 0L : supplierId; }
    public String getQ() { return q; }
    public void setQ(String q) { this.q = q == null ? "" : q.trim(); }
    public String getPeriod() { return period; }
    public void setPeriod(String period) { this.period = period == null ? "DAILY" : period; }
    public int getDays() { return days; }
    public void setDays(int days) { this.days = days <= 0 ? 90 : days; }
}
