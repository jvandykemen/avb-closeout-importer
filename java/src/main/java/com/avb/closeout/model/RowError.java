package com.avb.closeout.model;


public class RowError {
    public enum Kind { MISSING_DATA, IMPROPER_FORMAT }

    private final String sheetName;
    private final int rowNumber;     
    private final String columnName;  
    private final Kind kind;
    private final String message;

    public RowError(String sheetName, int rowNumber, String columnName,
                    Kind kind, String message) {
        this.sheetName = sheetName;
        this.rowNumber = rowNumber;
        this.columnName = columnName;
        this.kind = kind;
        this.message = message;
    }

    public String getSheetName() { return sheetName; }
    public int getRowNumber() { return rowNumber; }
    public String getColumnName() { return columnName; }
    public Kind getKind() { return kind; }
    public String getMessage() { return message; }

    public String getFormatted() {
        return String.format("[%s] row %d, column \"%s\": %s",
                sheetName, rowNumber, columnName, message);
    }
}
