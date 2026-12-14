package com.pharmastock.dto;

import java.util.ArrayList;
import java.util.List;

/** Generic tabular report used by the HTML view, PDF export and Excel export. */
public class ReportData {
    private String title;
    private String subtitle;
    private List<String> headers = new ArrayList<>();
    private List<List<String>> rows = new ArrayList<>();
    private List<String> footer;

    public ReportData(String title, String subtitle, List<String> headers) {
        this.title = title;
        this.subtitle = subtitle;
        this.headers = headers;
    }

    public void addRow(Object... cells) {
        List<String> row = new ArrayList<>();
        for (Object c : cells) row.add(c == null ? "" : String.valueOf(c));
        rows.add(row);
    }

    public String getTitle() { return title; }
    public String getSubtitle() { return subtitle; }
    public List<String> getHeaders() { return headers; }
    public List<List<String>> getRows() { return rows; }
    public List<String> getFooter() { return footer; }
    public void setFooter(List<String> footer) { this.footer = footer; }
}
