package com.pharmastock.dto;

import java.util.ArrayList;
import java.util.List;

public class ImportResult {
    private int created;
    private int skipped;
    private final List<String> errors = new ArrayList<>();

    public int getCreated() { return created; }
    public int getSkipped() { return skipped; }
    public List<String> getErrors() { return errors; }
    public void incrementCreated() { created++; }
    public void incrementSkipped() { skipped++; }
}
