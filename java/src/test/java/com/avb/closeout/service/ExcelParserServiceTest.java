package com.avb.closeout.service;

import com.avb.closeout.model.CloseoutRecord;
import com.avb.closeout.model.ImportResult;
import com.avb.closeout.model.RowError;
import com.avb.closeout.model.SheetResult;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ExcelParserServiceTest {

    private final ExcelParserService parser = new ExcelParserService();

    private static final String[] REQUIRED = {
            "SKU", "Brand", "Product Linq ID", "CLOSEOUT_ID",
            "CLOSEOUT_TYPE", "Active Inactive Status-Default"
    };


    @Test
    void parseLinqId_handlesPlainInteger() {
        assertEquals(1234, ExcelParserService.parseLinqId("1234"));
    }

    @Test
    void parseLinqId_stripsCommas() {
        assertEquals(1234567, ExcelParserService.parseLinqId("1,234,567"));
    }

    @Test
    void parseLinqId_stripsWhitespace() {
        assertEquals(42, ExcelParserService.parseLinqId("  42  "));
    }

    @Test
    void parseLinqId_handlesNumericStringWithDecimal() {
        assertEquals(1234, ExcelParserService.parseLinqId("1234.0"));
    }

    @Test
    void parseLinqId_returnsNullOnGarbage() {
        assertNull(ExcelParserService.parseLinqId("abc"));
        assertNull(ExcelParserService.parseLinqId(""));
        assertNull(ExcelParserService.parseLinqId(null));
    }

    @Test
    void parse_picksUpHeadersOnFirstRow() throws Exception {
        byte[] xlsx = buildWorkbook(wb -> {
            Sheet s = wb.createSheet("Items");
            writeRow(s, 0, REQUIRED);
            writeRow(s, 1, "SKU-001", "Acme", "1234", "CO-1", "ABC", "Active");
            writeRow(s, 2, "SKU-002", "Beta",  "5,678", "CO-2", "XYZ", "Inactive");
        });

        ImportResult result = parser.parse(new ByteArrayInputStream(xlsx));

        assertEquals(2, result.getRecords().size());
        assertEquals(1234,  result.getRecords().get(0).getLinqId());
        assertEquals(5678,  result.getRecords().get(1).getLinqId());
        assertEquals("Acme", result.getRecords().get(0).getAvbBrand());
        assertTrue(result.getAllRowErrors().isEmpty());
    }

    @Test
    void parse_locatesHeaderRowBelowTitleRows() throws Exception {
        byte[] xlsx = buildWorkbook(wb -> {
            Sheet s = wb.createSheet("Items");
            writeRow(s, 0, "Closeout Report Q1");     
            writeRow(s, 1, "Generated 2026-01-15");   
            writeRow(s, 3, REQUIRED);                 
            writeRow(s, 4, "SKU-1", "Acme", "99", "CO-X", "Y", "Active");
        });

        ImportResult result = parser.parse(new ByteArrayInputStream(xlsx));

        assertEquals(1, result.getRecords().size());
        assertEquals("SKU-1", result.getRecords().get(0).getAvbSku());
    }

    @Test
    void parse_toleratesReorderedColumnsAndExtras() throws Exception {
        byte[] xlsx = buildWorkbook(wb -> {
            Sheet s = wb.createSheet("Items");
            writeRow(s, 0,
                    "IgnoreMe",       
                    "Brand",
                    "SKU",
                    "CLOSEOUT_TYPE",
                    "AnotherJunk",
                    "Product Linq ID",
                    "Active Inactive Status-Default",
                    "CLOSEOUT_ID");
            writeRow(s, 1,
                    "x",
                    "Acme",
                    "SKU-1",
                    "Hard",
                    "y",
                    "777",
                    "Active",
                    "CO-1");
        });

        ImportResult result = parser.parse(new ByteArrayInputStream(xlsx));

        assertEquals(1, result.getRecords().size());
        CloseoutRecord r = result.getRecords().get(0);
        assertEquals("SKU-1",  r.getAvbSku());
        assertEquals("Acme",   r.getAvbBrand());
        assertEquals("Hard",   r.getCloseoutType());
        assertEquals("Active", r.getAvbStatus());
        assertEquals(777,      r.getLinqId());
    }

    @Test
    void parse_skipsSheetWithoutRequiredHeaders() throws Exception {
        byte[] xlsx = buildWorkbook(wb -> {
            Sheet good = wb.createSheet("Good");
            writeRow(good, 0, REQUIRED);
            writeRow(good, 1, "SKU-1", "Acme", "1", "CO", "Hard", "Active");

            Sheet bad = wb.createSheet("BadSheet");
            writeRow(bad, 0, "Totally", "Unrelated", "Data");
            writeRow(bad, 1, "1", "2", "3");
        });

        ImportResult result = parser.parse(new ByteArrayInputStream(xlsx));

        assertEquals(1, result.getRecords().size());
        assertEquals(1, result.getSkippedSheets().size());
        SheetResult skipped = result.getSkippedSheets().get(0);
        assertEquals("BadSheet", skipped.getSheetName());
        assertTrue(skipped.getSkipReason().toLowerCase().contains("headers"));
    }

    @Test
    void parse_reportsMissingDataWithRowAndColumn() throws Exception {
        byte[] xlsx = buildWorkbook(wb -> {
            Sheet s = wb.createSheet("Items");
            writeRow(s, 0, REQUIRED);
            writeRow(s, 1, "", "Acme", "1", "CO-1", "Hard", "Active");
        });

        ImportResult result = parser.parse(new ByteArrayInputStream(xlsx));

        assertEquals(0, result.getRecords().size());
        List<RowError> errors = result.getAllRowErrors();
        assertEquals(1, errors.size());
        RowError err = errors.get(0);
        assertEquals(2, err.getRowNumber());          
        assertEquals("SKU", err.getColumnName());
        assertEquals(RowError.Kind.MISSING_DATA, err.getKind());
    }

    @Test
    void parse_reportsBadFormatWithRowAndColumn() throws Exception {
        byte[] xlsx = buildWorkbook(wb -> {
            Sheet s = wb.createSheet("Items");
            writeRow(s, 0, REQUIRED);
            writeRow(s, 1, "SKU-1", "Acme", "NOT-A-NUMBER", "CO-1", "Hard", "Active");
        });

        ImportResult result = parser.parse(new ByteArrayInputStream(xlsx));

        assertEquals(0, result.getRecords().size());
        List<RowError> errors = result.getAllRowErrors();
        assertEquals(1, errors.size());
        assertEquals("Product Linq ID", errors.get(0).getColumnName());
        assertEquals(RowError.Kind.IMPROPER_FORMAT, errors.get(0).getKind());
    }

    @Test
    void parse_trimsAllTextValues() throws Exception {
        byte[] xlsx = buildWorkbook(wb -> {
            Sheet s = wb.createSheet("Items");
            writeRow(s, 0, REQUIRED);
            writeRow(s, 1, "  SKU-1 ", " Acme ", " 1 ", " CO-1 ", " Hard ", " Active ");
        });

        ImportResult result = parser.parse(new ByteArrayInputStream(xlsx));

        assertEquals(1, result.getRecords().size());
        CloseoutRecord r = result.getRecords().get(0);
        assertEquals("SKU-1",  r.getAvbSku());
        assertEquals("Acme",   r.getAvbBrand());
        assertEquals("CO-1",   r.getCloseoutId());
        assertEquals("Hard",   r.getCloseoutType());
        assertEquals("Active", r.getAvbStatus());
    }

    @Test
    void parse_resolvesMergedHeaderCells() throws Exception {
        
        byte[] xlsx = buildWorkbook(wb -> {
            Sheet s = wb.createSheet("Items");
            Row headerRow = s.createRow(0);
            headerRow.createCell(0).setCellValue("SKU");
            
            headerRow.createCell(2).setCellValue("Brand");
            headerRow.createCell(3).setCellValue("Product Linq ID");
            headerRow.createCell(4).setCellValue("CLOSEOUT_ID");
            headerRow.createCell(5).setCellValue("CLOSEOUT_TYPE");
            headerRow.createCell(6).setCellValue("Active Inactive Status-Default");
            s.addMergedRegion(new CellRangeAddress(0, 0, 0, 1));

            
            writeRow(s, 1, "SKU-1", "", "Acme", "42", "CO-1", "Hard", "Active");
        });

        ImportResult result = parser.parse(new ByteArrayInputStream(xlsx));

        assertEquals(1, result.getRecords().size());
        assertEquals("SKU-1", result.getRecords().get(0).getAvbSku());
    }

    @Test
    void parse_processesMultipleSheets() throws Exception {
        byte[] xlsx = buildWorkbook(wb -> {
            Sheet s1 = wb.createSheet("SheetA");
            writeRow(s1, 0, REQUIRED);
            writeRow(s1, 1, "SKU-A1", "Acme", "1", "CO", "Hard", "Active");
            writeRow(s1, 2, "SKU-A2", "Acme", "2", "CO", "Hard", "Active");

            Sheet s2 = wb.createSheet("SheetB");
            writeRow(s2, 0, REQUIRED);
            writeRow(s2, 1, "SKU-B1", "Beta", "3", "CO", "Soft", "Inactive");
        });

        ImportResult result = parser.parse(new ByteArrayInputStream(xlsx));
        assertEquals(3, result.getRecords().size());
        assertEquals(2, result.getProcessedSheets().size());
    }

    private interface WorkbookBuilder {
        void build(Workbook wb);
    }

    private static byte[] buildWorkbook(WorkbookBuilder b) throws Exception {
        try (XSSFWorkbook wb = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            b.build(wb);
            wb.write(out);
            return out.toByteArray();
        }
    }

    private static void writeRow(Sheet sheet, int rowIdx, String... values) {
        Row row = sheet.createRow(rowIdx);
        for (int i = 0; i < values.length; i++) {
            row.createCell(i).setCellValue(values[i]);
        }
    }
}
