package com.avb.closeout.model;

import java.util.ArrayList;
import java.util.List;

public class ImportResult {
    private final List<CloseoutRecord> records;
    private final List<SheetResult> sheetResults;
    private int importedCount;
    private String databaseError;

    public ImportResult(List<CloseoutRecord> records,
                        List<SheetResult> sheetResults) {
        this.records = records;
        this.sheetResults = sheetResults;
    }

    public List<CloseoutRecord> getRecords() { return records; }
    public List<SheetResult> getSheetResults() { return sheetResults; }

    public int getImportedCount() { return importedCount; }
    public void setImportedCount(int importedCount) {
        this.importedCount = importedCount;
    }

    public String getDatabaseError() { return databaseError; }
    public void setDatabaseError(String databaseError) {
        this.databaseError = databaseError;
    }

    public boolean isSuccess() {
        return databaseError == null;
    }

    public List<RowError> getAllRowErrors() {
        List<RowError> all = new ArrayList<>();
        for (SheetResult sr : sheetResults) {
            all.addAll(sr.getErrors());
        }
        return all;
    }

    public List<SheetResult> getSkippedSheets() {
        return sheetResults.stream().filter(SheetResult::isSkipped).toList();
    }

    public List<SheetResult> getProcessedSheets() {
        return sheetResults.stream().filter(SheetResult::isProcessed).toList();
    }
}
