package com.avb.closeout.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class SheetResult {
    public enum Status { PROCESSED, SKIPPED }

    private final String sheetName;
    private final Status status;
    private final String skipReason;
    private final List<String> missingHeaders;
    private final int validRowCount;
    private final List<RowError> errors;

    private SheetResult(String sheetName, Status status, String skipReason,
                        List<String> missingHeaders, int validRowCount,
                        List<RowError> errors) {
        this.sheetName = sheetName;
        this.status = status;
        this.skipReason = skipReason;
        this.missingHeaders = missingHeaders == null
                ? Collections.emptyList() : missingHeaders;
        this.validRowCount = validRowCount;
        this.errors = errors == null ? new ArrayList<>() : errors;
    }

    public static SheetResult processed(String name, int validRowCount,
                                        List<RowError> errors) {
        return new SheetResult(name, Status.PROCESSED, null, null,
                validRowCount, errors);
    }

    public static SheetResult skippedMissingHeaders(String name,
                                                    List<String> missing) {
        return new SheetResult(name, Status.SKIPPED,
                "Required headers not found", missing, 0, null);
    }

    public static SheetResult skippedEmpty(String name) {
        return new SheetResult(name, Status.SKIPPED,
                "Sheet is empty", null, 0, null);
    }

    public String getSheetName() { return sheetName; }
    public Status getStatus() { return status; }
    public String getSkipReason() { return skipReason; }
    public List<String> getMissingHeaders() { return missingHeaders; }
    public int getValidRowCount() { return validRowCount; }
    public List<RowError> getErrors() { return errors; }

    public boolean isProcessed() { return status == Status.PROCESSED; }
    public boolean isSkipped()   { return status == Status.SKIPPED; }
}
