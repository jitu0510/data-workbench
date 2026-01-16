package com.tyss.data.workbench.be.acoe;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;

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

        // 🔥 STREAMING WORKBOOK (BIGGEST WIN)
        SXSSFWorkbook wb = new SXSSFWorkbook(200);
        wb.setCompressTempFiles(true);

        Map<String, CellStyle> styles = createStyles(wb);

        // -------------------------
        // Summary counts
        // -------------------------
        int totalSource = 0, totalTarget = 0;
        int matched = 0, mismatched = 0;
        int onlySource = 0, onlyTarget = 0;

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

        // Column index cache
        Map<String, Integer> columnIndex = new HashMap<>();
        for (int i = 0; i < columns.size(); i++) {
            columnIndex.put(columns.get(i), DATA_START_COL + i);
        }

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

        compareSheet.createFreezePane(DATA_START_COL, 1);

        // -------------------------
        // Write data
        // -------------------------
        for (RowComparisonResult r : results) {

            if (r.type == RowComparisonResult.Type.ONLY_IN_SOURCE) {
                Row row = onlySourceSheet.createRow(srcRowNum++);
                writeBaseCells(row, r.rowKey, "SOURCE", "ONLY_IN_SOURCE");
                writeRowValues(row, columns, r.sourceRow, columnIndex);
                applyFullRowStyle(row, styles.get("ONLY_SRC"),
                        DATA_START_COL + columns.size() - 1);
                continue;
            }

            if (r.type == RowComparisonResult.Type.ONLY_IN_TARGET) {
                Row row = onlyTargetSheet.createRow(tgtRowNum++);
                writeBaseCells(row, r.rowKey, "TARGET", "ONLY_IN_TARGET");
                writeRowValues(row, columns, r.targetRow, columnIndex);
                applyFullRowStyle(row, styles.get("ONLY_TGT"),
                        DATA_START_COL + columns.size() - 1);
                continue;
            }

            boolean hasMismatch =
                    r.cellDiff != null &&
                            r.cellDiff.values().stream().anyMatch(Boolean.TRUE::equals);

            String status = hasMismatch ? "MISMATCHED" : "MATCHED";

            Row srcRow = compareSheet.createRow(compareRowNum++);
            writeBaseCells(srcRow, r.rowKey, "SOURCE", status);
            applyBaseStyle(srcRow, styles.get("SRC_ROW"));
            writeComparedRow(srcRow, r.sourceRow, r.cellDiff, columnIndex, styles);

            Row tgtRow = compareSheet.createRow(compareRowNum++);
            writeBaseCells(tgtRow, r.rowKey, "TARGET", status);
            applyBaseStyle(tgtRow, styles.get("TGT_ROW"));
            writeComparedRow(tgtRow, r.targetRow, r.cellDiff, columnIndex, styles);
            compareRowNum++; // EMPTY ROW AFTER EACH PAIR
        }

        compareSheet.setAutoFilter(
                new CellRangeAddress(
                        0,
                        compareRowNum,
                        0,
                        columns.size() + DATA_START_COL - 1
                )
        );

        // Fixed column widths (FAST)
        setColumnWidths(summarySheet, 2);
        setColumnWidths(compareSheet, columns.size() + DATA_START_COL);
        setColumnWidths(onlySourceSheet, columns.size() + DATA_START_COL);
        setColumnWidths(onlyTargetSheet, columns.size() + DATA_START_COL);

        String path =
                BASE_DIR + "\\join_key_cell_diff_" + System.currentTimeMillis() + ".xlsx";

        try (FileOutputStream fos = new FileOutputStream(path)) {
            wb.write(fos);
        }
        wb.dispose(); // IMPORTANT
        wb.close();

        return path;
    }

    // ======================================================
    // SUMMARY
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
    private static void writeBaseCells(Row row, String rowKey, String side, String status) {
        row.createCell(COL_ROW_KEY).setCellValue(rowKey);
        row.createCell(COL_SIDE).setCellValue(side);
        row.createCell(COL_STATUS).setCellValue(status);
    }

    private static void writeRowValues(
            Row row,
            List<String> columns,
            Map<String, Object> data,
            Map<String, Integer> columnIndex
    ) {
        if (data == null) return;
        for (String col : columns) {
            Integer idx = columnIndex.get(col);
            if (idx != null) {
                Object v = data.get(col);
                row.createCell(idx).setCellValue(v == null ? "" : v.toString());
            }
        }
    }

    private static void writeComparedRow(
            Row row,
            Map<String, Object> data,
            Map<String, Boolean> cellDiff,
            Map<String, Integer> columnIndex,
            Map<String, CellStyle> styles
    ) {
        if (data == null) return;

        for (Map.Entry<String, Object> e : data.entrySet()) {
            Integer idx = columnIndex.get(e.getKey());
            if (idx == null) continue;

            Cell cell = row.createCell(idx);
            cell.setCellValue(e.getValue() == null ? "" : e.getValue().toString());

            if (cellDiff != null && Boolean.TRUE.equals(cellDiff.get(e.getKey()))) {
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

    private static void applyBaseStyle(Row row, CellStyle style) {
        for (int i = 0; i <= COL_STATUS; i++) {
            Cell c = row.getCell(i);
            if (c != null) c.setCellStyle(style);
        }
    }

    private static void setColumnWidths(Sheet sheet, int totalCols) {
        for (int i = 0; i < totalCols; i++) {
            sheet.setColumnWidth(i, 5000);
        }
    }

    private static void applyFullRowStyle(Row row, CellStyle style, int maxCol) {
        for (int i = 0; i <= maxCol; i++) {
            Cell c = row.getCell(i);
            if (c == null) {
                c = row.createCell(i);
            }
            c.setCellStyle(style);
        }
    }

}
