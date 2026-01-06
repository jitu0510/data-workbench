package com.tyss.data.workbench.be.acoe;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.File;
import java.io.FileOutputStream;
import java.util.*;

public class ExcelReportWriter {

    private static final String BASE_DIR = "C:\\ETL-Reports";

    // =========================
    // PUBLIC ENTRY POINT
    // =========================
    public static String writeJoinKeyDiffReport(
            List<RowComparisonResult> results
    ) throws Exception {

        File dir = new File(BASE_DIR);
        if (!dir.exists()) dir.mkdirs();

        Workbook wb = new XSSFWorkbook();
        Map<String, CellStyle> styles = createStyles(wb);

        Sheet sheet = wb.createSheet("Row & Cell Comparison");
        int rowNum = 0;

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
        // Header
        // -------------------------
        Row header = sheet.createRow(rowNum++);
        int c = 0;
        header.createCell(c++).setCellValue("ROW_KEY");
        header.createCell(c++).setCellValue("SIDE");

        for (String col : columns) {
            header.createCell(c++).setCellValue(col);
        }

        // -------------------------
        // Data rows
        // -------------------------
        for (RowComparisonResult r : results) {

            // ---------- ONLY IN SOURCE ----------
            if (r.type == RowComparisonResult.Type.ONLY_IN_SOURCE) {

                Row row = sheet.createRow(rowNum++);
                writeBaseCells(row, r.rowKey, "SOURCE");

                writeRowValues(row, columns, r.sourceRow, 2);

                applyRowStyle(row, styles.get("ONLY_SRC"), columns.size() + 1);
                continue;
            }

            // ---------- ONLY IN TARGET ----------
            if (r.type == RowComparisonResult.Type.ONLY_IN_TARGET) {

                Row row = sheet.createRow(rowNum++);
                writeBaseCells(row, r.rowKey, "TARGET");

                writeRowValues(row, columns, r.targetRow, 2);

                applyRowStyle(row, styles.get("ONLY_TGT"), columns.size() + 1);
                continue;
            }

            // ---------- MATCHED (SOURCE ROW) ----------
            Row srcRow = sheet.createRow(rowNum++);
            writeBaseCells(srcRow, r.rowKey, "SOURCE");
            applyRowStyle(srcRow, styles.get("SRC_ROW"), columns.size() + 1);

            writeComparedRow(
                    srcRow,
                    columns,
                    r.sourceRow,
                    r.cellDiff,
                    styles,
                    true
            );

            // ---------- MATCHED (TARGET ROW) ----------
            Row tgtRow = sheet.createRow(rowNum++);
            writeBaseCells(tgtRow, r.rowKey, "TARGET");
            applyRowStyle(tgtRow, styles.get("TGT_ROW"), columns.size() + 1);

            writeComparedRow(
                    tgtRow,
                    columns,
                    r.targetRow,
                    r.cellDiff,
                    styles,
                    false
            );

            rowNum++; // spacer
        }

        for (int i = 0; i < columns.size() + 2; i++) {
            sheet.autoSizeColumn(i);
        }

        String path =
                BASE_DIR + "\\join_key_cell_diff_" + System.currentTimeMillis() + ".xlsx";

        try (FileOutputStream fos = new FileOutputStream(path)) {
            wb.write(fos);
        }
        wb.close();

        return path;
    }

    // =========================
    // CELL WRITERS
    // =========================

    private static void writeBaseCells(Row row, String rowKey, String side) {
        row.createCell(0).setCellValue(rowKey);
        row.createCell(1).setCellValue(side);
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
            row.createCell(c++).setCellValue(String.valueOf(v));
        }
    }

    private static void writeComparedRow(
            Row row,
            List<String> columns,
            Map<String, Object> data,
            Map<String, Boolean> cellDiff,
            Map<String, CellStyle> styles,
            boolean isSource
    ) {
        int c = 2;
        for (String col : columns) {

            Cell cell = row.createCell(c++);
            Object v = data != null ? data.get(col) : null;
            cell.setCellValue(String.valueOf(v));

            if (cellDiff != null && Boolean.TRUE.equals(cellDiff.get(col))) {
                cell.setCellStyle(styles.get("CELL_MISMATCH"));
            }
        }
    }

    // =========================
    // STYLES
    // =========================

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
}
