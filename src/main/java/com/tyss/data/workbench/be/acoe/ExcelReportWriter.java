package com.tyss.data.workbench.be.acoe;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.File;
import java.io.FileOutputStream;
import java.util.*;

public class ExcelReportWriter {

    private static final String BASE_DIR = "C:\\ETL-Reports";

    private static final int COL_ROW_KEY = 0;
    private static final int COL_SIDE = 1;
    private static final int COL_STATUS = 2;
    private static final int DATA_START_COL = 3;

    // ======================================================
    // PUBLIC ENTRY POINT
    // ======================================================
    public static String writeJoinKeyDiffReport(
            List<RowComparisonResult> results
    ) throws Exception {

        File dir = new File(BASE_DIR);
        if (!dir.exists()) dir.mkdirs();

        Workbook wb = new XSSFWorkbook();
        Map<String, CellStyle> styles = createStyles(wb);

        // -------------------------
        // Summary counts
        // -------------------------
        int totalSource = 0;
        int totalTarget = 0;
        int matched = 0;
        int mismatched = 0;
        int onlySource = 0;
        int onlyTarget = 0;

        for (RowComparisonResult r : results) {
            switch (r.type) {
                case ONLY_IN_SOURCE -> {
                    onlySource++;
                    totalSource++;
                }
                case ONLY_IN_TARGET -> {
                    onlyTarget++;
                    totalTarget++;
                }
                case MATCHED -> {
                    totalSource++;
                    totalTarget++;
                    boolean hasMismatch =
                            r.cellDiff != null &&
                                    r.cellDiff.values().stream().anyMatch(Boolean.TRUE::equals);
                    if (hasMismatch) mismatched++;
                    else matched++;
                }
            }
        }

        // -------------------------
        // Determine columns
        // -------------------------
        Set<String> columnSet = new LinkedHashSet<>();
        for (RowComparisonResult r : results) {
            if (r.sourceRow != null) {
                columnSet.addAll(r.sourceRow.keySet());
                break;
            }
            if (r.targetRow != null) {
                columnSet.addAll(r.targetRow.keySet());
                break;
            }
        }
        List<String> columns = new ArrayList<>(columnSet);

        // -------------------------
        // Create sheets
        // -------------------------
        Sheet summarySheet = wb.createSheet("Summary");
        Sheet compareSheet = wb.createSheet("Row & Cell Comparison");
        Sheet onlySourceSheet = wb.createSheet("Only In Source");
        Sheet onlyTargetSheet = wb.createSheet("Only In Target");

        writeSummarySheet(
                summarySheet,
                totalSource,
                totalTarget,
                matched,
                mismatched,
                onlySource,
                onlyTarget,
                wb
        );

        int compareRowNum = writeHeader(compareSheet, columns);
        int srcRowNum = writeHeader(onlySourceSheet, columns);
        int tgtRowNum = writeHeader(onlyTargetSheet, columns);

        // Freeze key columns
        compareSheet.createFreezePane(DATA_START_COL, 1);

        // -------------------------
        // Write data
        // -------------------------
        for (RowComparisonResult r : results) {

            // ONLY IN SOURCE
            if (r.type == RowComparisonResult.Type.ONLY_IN_SOURCE) {
                Row row = onlySourceSheet.createRow(srcRowNum++);
                writeBaseCells(row, r.rowKey, "SOURCE", "ONLY_IN_SOURCE");
                writeRowValues(row, columns, r.sourceRow, DATA_START_COL);
                applyRowStyle(row, styles.get("ONLY_SRC"), columns.size() + DATA_START_COL);
                continue;
            }

            // ONLY IN TARGET
            if (r.type == RowComparisonResult.Type.ONLY_IN_TARGET) {
                Row row = onlyTargetSheet.createRow(tgtRowNum++);
                writeBaseCells(row, r.rowKey, "TARGET", "ONLY_IN_TARGET");
                writeRowValues(row, columns, r.targetRow, DATA_START_COL);
                applyRowStyle(row, styles.get("ONLY_TGT"), columns.size() + DATA_START_COL);
                continue;
            }

            // MATCHED / MISMATCHED
            boolean hasMismatch =
                    r.cellDiff != null &&
                            r.cellDiff.values().stream().anyMatch(Boolean.TRUE::equals);

            String status = hasMismatch ? "MISMATCHED" : "MATCHED";

            Row srcRow = compareSheet.createRow(compareRowNum++);
            writeBaseCells(srcRow, r.rowKey, "SOURCE", status);
            applyRowStyle(srcRow, styles.get("SRC_ROW"), columns.size() + DATA_START_COL);
            writeComparedRow(srcRow, columns, r.sourceRow, r.cellDiff, styles);

            Row tgtRow = compareSheet.createRow(compareRowNum++);
            writeBaseCells(tgtRow, r.rowKey, "TARGET", status);
            applyRowStyle(tgtRow, styles.get("TGT_ROW"), columns.size() + DATA_START_COL);
            writeComparedRow(tgtRow, columns, r.targetRow, r.cellDiff, styles);

            compareRowNum++; // spacer
        }

        // Auto-filter for fast searching
        compareSheet.setAutoFilter(
                new CellRangeAddress(
                        0,
                        compareRowNum,
                        0,
                        columns.size() + DATA_START_COL - 1
                )
        );

        // Auto-size
        autoSize(summarySheet, 2);
        autoSize(compareSheet, columns.size() + DATA_START_COL);
        autoSize(onlySourceSheet, columns.size() + DATA_START_COL);
        autoSize(onlyTargetSheet, columns.size() + DATA_START_COL);

        String path =
                BASE_DIR + "\\join_key_cell_diff_" + System.currentTimeMillis() + ".xlsx";

        try (FileOutputStream fos = new FileOutputStream(path)) {
            wb.write(fos);
        }
        wb.close();

        return path;
    }

    // ======================================================
    // SUMMARY SHEET
    // ======================================================
    private static void writeSummarySheet(
            Sheet sheet,
            int totalSource,
            int totalTarget,
            int matched,
            int mismatched,
            int onlySource,
            int onlyTarget,
            Workbook wb
    ) {
        CellStyle header = wb.createCellStyle();
        Font f = wb.createFont();
        f.setBold(true);
        header.setFont(f);

        Row h = sheet.createRow(0);
        h.createCell(0).setCellValue("Metric");
        h.createCell(1).setCellValue("Count");
        h.getCell(0).setCellStyle(header);
        h.getCell(1).setCellStyle(header);

        int r = 1;
        r = writeSummaryRow(sheet, r, "Total Source Rows", totalSource);
        r = writeSummaryRow(sheet, r, "Total Target Rows", totalTarget);
        r = writeSummaryRow(sheet, r, "Matched Rows", matched);
        r = writeSummaryRow(sheet, r, "Mismatched Rows", mismatched);
        r = writeSummaryRow(sheet, r, "Only In Source Rows", onlySource);
        r = writeSummaryRow(sheet, r, "Only In Target Rows", onlyTarget);
    }

    private static int writeSummaryRow(Sheet sheet, int rowNum, String label, int value) {
        Row r = sheet.createRow(rowNum);
        r.createCell(0).setCellValue(label);
        r.createCell(1).setCellValue(value);
        return rowNum + 1;
    }

    // ======================================================
    // HEADER
    // ======================================================
    private static int writeHeader(Sheet sheet, List<String> columns) {
        Row header = sheet.createRow(0);
        int c = 0;

        header.createCell(c++).setCellValue("ROW_KEY");
        header.createCell(c++).setCellValue("SIDE");
        header.createCell(c++).setCellValue("STATUS");

        for (String col : columns) {
            header.createCell(c++).setCellValue(col);
        }
        return 1;
    }

    // ======================================================
    // CELL WRITERS
    // ======================================================
    private static void writeBaseCells(
            Row row,
            String rowKey,
            String side,
            String status
    ) {
        row.createCell(COL_ROW_KEY).setCellValue(rowKey);
        row.createCell(COL_SIDE).setCellValue(side);
        row.createCell(COL_STATUS).setCellValue(status);
    }

    private static void writeRowValues(
            Row row,
            List<String> columns,
            Map<String, Object> data,
            int startCol
    ) {
        int c = startCol;
        for (String col : columns) {
            Object v = data != null ? data.get(col) : null;
            row.createCell(c++).setCellValue(v == null ? "" : v.toString());
        }
    }

    private static void writeComparedRow(
            Row row,
            List<String> columns,
            Map<String, Object> data,
            Map<String, Boolean> cellDiff,
            Map<String, CellStyle> styles
    ) {
        int c = DATA_START_COL;
        for (String col : columns) {
            Cell cell = row.createCell(c++);
            Object v = data != null ? data.get(col) : null;
            cell.setCellValue(v == null ? "" : v.toString());

            if (cellDiff != null && Boolean.TRUE.equals(cellDiff.get(col))) {
                cell.setCellStyle(styles.get("CELL_MISMATCH"));
            }
        }
    }

    // ======================================================
    // STYLES
    // ======================================================
    private static Map<String, CellStyle> createStyles(Workbook wb) {
        Map<String, CellStyle> s = new HashMap<>();
        s.put("ONLY_SRC", style(wb, IndexedColors.LIGHT_YELLOW));
        s.put("ONLY_TGT", style(wb, IndexedColors.LIGHT_ORANGE));
        s.put("SRC_ROW", style(wb, IndexedColors.PALE_BLUE));
        s.put("TGT_ROW", style(wb, IndexedColors.LAVENDER));
        s.put("CELL_MISMATCH", style(wb, IndexedColors.ROSE));
        return s;
    }

    private static CellStyle style(Workbook wb, IndexedColors color) {
        CellStyle s = wb.createCellStyle();
        s.setFillForegroundColor(color.getIndex());
        s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        return s;
    }

    private static void applyRowStyle(Row row, CellStyle style, int maxCol) {
        for (int i = 0; i <= maxCol; i++) {
            Cell c = row.getCell(i);
            if (c != null) c.setCellStyle(style);
        }
    }

    private static void autoSize(Sheet sheet, int totalCols) {
        for (int i = 0; i < totalCols; i++) {
            sheet.autoSizeColumn(i);
        }
    }
}
