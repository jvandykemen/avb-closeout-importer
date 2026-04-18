package com.avb.closeout.service;

import com.avb.closeout.model.CloseoutRecord;
import com.avb.closeout.model.ImportResult;
import com.avb.closeout.model.RowError;
import com.avb.closeout.model.SheetResult;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.util.*;

@Service
public class ExcelParserService {

    private static final Map<String, String> REQUIRED_HEADERS = new LinkedHashMap<>();
    static {
        REQUIRED_HEADERS.put("SKU",                            "avb_sku");
        REQUIRED_HEADERS.put("Brand",                          "avb_brand");
        REQUIRED_HEADERS.put("Product Linq ID",                "linq_id");
        REQUIRED_HEADERS.put("CLOSEOUT_ID",                    "closeout_id");
        REQUIRED_HEADERS.put("CLOSEOUT_TYPE",                  "closeout_type");
        REQUIRED_HEADERS.put("Active Inactive Status-Default", "avb_status");
    }

    private static final int HEADER_SCAN_DEPTH = 25;

    public ImportResult parse(InputStream in) throws IOException {
        List<CloseoutRecord> records = new ArrayList<>();
        List<SheetResult> sheetResults = new ArrayList<>();

        try (Workbook wb = new XSSFWorkbook(in)) {
            DataFormatter formatter = new DataFormatter();
            FormulaEvaluator evaluator =
                    wb.getCreationHelper().createFormulaEvaluator();

            for (int i = 0; i < wb.getNumberOfSheets(); i++) {
                Sheet sheet = wb.getSheetAt(i);
                sheetResults.add(parseSheet(sheet, formatter, evaluator, records));
            }
        }

        return new ImportResult(records, sheetResults);
    }

    private SheetResult parseSheet(Sheet sheet,
                                   DataFormatter formatter,
                                   FormulaEvaluator evaluator,
                                   List<CloseoutRecord> out) {
        String name = sheet.getSheetName();

        if (sheet.getLastRowNum() < 0) {
            return SheetResult.skippedEmpty(name);
        }

        EffectiveValues values = EffectiveValues.from(sheet, formatter, evaluator);

        HeaderMatch header = findHeaderRow(sheet, values);
        if (header == null) {
            return SheetResult.skippedMissingHeaders(name,
                    new ArrayList<>(REQUIRED_HEADERS.keySet()));
        }

        List<RowError> errors = new ArrayList<>();
        int validCount = 0;

        int firstDataRow = header.rowIndex + 1;
        int lastRow = sheet.getLastRowNum();

        for (int r = firstDataRow; r <= lastRow; r++) {
            Row row = sheet.getRow(r);
            if (row == null || isBlankRow(row, values, r, header)) continue;

            CloseoutRecord record = parseDataRow(name, r, row, values, header, errors);
            if (record != null) {
                out.add(record);
                validCount++;
            }
        }

        return SheetResult.processed(name, validCount, errors);
    }

    private static class HeaderMatch {
        final int rowIndex;
        final Map<String, Integer> columnIndex; // header name -> column
        HeaderMatch(int rowIndex, Map<String, Integer> columnIndex) {
            this.rowIndex = rowIndex;
            this.columnIndex = columnIndex;
        }
    }

    private HeaderMatch findHeaderRow(Sheet sheet, EffectiveValues values) {
        int scanEnd = Math.min(sheet.getLastRowNum(), HEADER_SCAN_DEPTH);

        Map<String, String> normalizedRequired = new HashMap<>();
        for (String h : REQUIRED_HEADERS.keySet()) {
            normalizedRequired.put(normalize(h), h);
        }

        for (int r = 0; r <= scanEnd; r++) {
            Row row = sheet.getRow(r);
            if (row == null) continue;

            Map<String, Integer> matches = new HashMap<>();
            int lastCol = row.getLastCellNum();
            for (int c = 0; c < lastCol; c++) {
                String val = values.get(r, c);
                if (val == null || val.isBlank()) continue;
                String canonical = normalizedRequired.get(normalize(val));
                if (canonical != null && !matches.containsKey(canonical)) {
                    matches.put(canonical, c);
                }
            }
            if (matches.size() == REQUIRED_HEADERS.size()) {
                return new HeaderMatch(r, matches);
            }
        }
        return null;
    }

    private static String normalize(String s) {
        if (s == null) return "";
        return s.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    private CloseoutRecord parseDataRow(String sheetName, int rowIndex, Row row,
                                        EffectiveValues values, HeaderMatch header,
                                        List<RowError> errors) {
        int displayRow = rowIndex + 1; 

        String sku          = get(values, rowIndex, header, "SKU");
        String brand        = get(values, rowIndex, header, "Brand");
        String linqIdRaw    = get(values, rowIndex, header, "Product Linq ID");
        String closeoutId   = get(values, rowIndex, header, "CLOSEOUT_ID");
        String closeoutType = get(values, rowIndex, header, "CLOSEOUT_TYPE");
        String status       = get(values, rowIndex, header, "Active Inactive Status-Default");

        boolean rowHasAnyError = false;

        if (isEmpty(sku)) {
            errors.add(new RowError(sheetName, displayRow, "SKU",
                    RowError.Kind.MISSING_DATA, "value is empty"));
            rowHasAnyError = true;
        }
        if (isEmpty(brand)) {
            errors.add(new RowError(sheetName, displayRow, "Brand",
                    RowError.Kind.MISSING_DATA, "value is empty"));
            rowHasAnyError = true;
        }
        if (isEmpty(linqIdRaw)) {
            errors.add(new RowError(sheetName, displayRow, "Product Linq ID",
                    RowError.Kind.MISSING_DATA, "value is empty"));
            rowHasAnyError = true;
        }
        if (isEmpty(closeoutId)) {
            errors.add(new RowError(sheetName, displayRow, "CLOSEOUT_ID",
                    RowError.Kind.MISSING_DATA, "value is empty"));
            rowHasAnyError = true;
        }
        if (isEmpty(closeoutType)) {
            errors.add(new RowError(sheetName, displayRow, "CLOSEOUT_TYPE",
                    RowError.Kind.MISSING_DATA, "value is empty"));
            rowHasAnyError = true;
        }
        if (isEmpty(status)) {
            errors.add(new RowError(sheetName, displayRow,
                    "Active Inactive Status-Default",
                    RowError.Kind.MISSING_DATA, "value is empty"));
            rowHasAnyError = true;
        }

        Integer linqId = null;
        if (!isEmpty(linqIdRaw)) {
            linqId = parseLinqId(linqIdRaw);
            if (linqId == null) {
                errors.add(new RowError(sheetName, displayRow, "Product Linq ID",
                        RowError.Kind.IMPROPER_FORMAT,
                        "expected integer but got \"" + linqIdRaw.trim() + "\""));
                rowHasAnyError = true;
            }
        }

        if (rowHasAnyError) return null;

        return new CloseoutRecord(
                sku.trim(),
                closeoutId.trim(),
                linqId,
                status.trim(),
                closeoutType.trim(),
                brand.trim()
        );
    }

    static Integer parseLinqId(String raw) {
        if (raw == null) return null;
        String cleaned = raw.trim().replace(",", "");
        if (cleaned.isEmpty()) return null;
        if (cleaned.endsWith(".0")) {
            cleaned = cleaned.substring(0, cleaned.length() - 2);
        }
        try {
            long v = Long.parseLong(cleaned);
            if (v > Integer.MAX_VALUE || v < Integer.MIN_VALUE) return null;
            return (int) v;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String get(EffectiveValues values, int row, HeaderMatch header,
                       String canonical) {
        Integer col = header.columnIndex.get(canonical);
        if (col == null) return null;
        return values.get(row, col);
    }

    private static boolean isEmpty(String s) {
        return s == null || s.trim().isEmpty();
    }

    private boolean isBlankRow(Row row, EffectiveValues values, int rowIndex,
                               HeaderMatch header) {
        
        for (int col : header.columnIndex.values()) {
            if (!isEmpty(values.get(rowIndex, col))) return false;
        }
        return true;
    }

    private static class EffectiveValues {
        private final Sheet sheet;
        private final DataFormatter formatter;
        private final FormulaEvaluator evaluator;
        private final List<CellRangeAddress> mergedRegions;

        private EffectiveValues(Sheet sheet, DataFormatter formatter,
                                FormulaEvaluator evaluator) {
            this.sheet = sheet;
            this.formatter = formatter;
            this.evaluator = evaluator;
            this.mergedRegions = sheet.getMergedRegions();
        }

        static EffectiveValues from(Sheet sheet, DataFormatter formatter,
                                    FormulaEvaluator evaluator) {
            return new EffectiveValues(sheet, formatter, evaluator);
        }

        String get(int rowIdx, int colIdx) {
            Row row = sheet.getRow(rowIdx);
            Cell cell = (row == null) ? null : row.getCell(colIdx);

            String direct = readCell(cell);
            if (direct != null && !direct.isBlank()) return direct;

            for (CellRangeAddress region : mergedRegions) {
                if (region.isInRange(rowIdx, colIdx)) {
                    Row anchorRow = sheet.getRow(region.getFirstRow());
                    if (anchorRow == null) return null;
                    Cell anchor = anchorRow.getCell(region.getFirstColumn());
                    return readCell(anchor);
                }
            }
            return direct;
        }

        private String readCell(Cell cell) {
            if (cell == null) return null;
            if (cell.getCellType() == CellType.FORMULA) {
                return formatter.formatCellValue(cell, evaluator);
            }
            return formatter.formatCellValue(cell);
        }
    }
}
