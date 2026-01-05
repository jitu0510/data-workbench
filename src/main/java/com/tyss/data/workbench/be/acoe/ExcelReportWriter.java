package com.tyss.data.workbench.be.acoe;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.File;
import java.io.FileOutputStream;
import java.util.List;
import java.util.Map;

public class ExcelReportWriter {

    private static final String BASE_DIR = "C:\\ETL-Reports";

    public static String write(ComparisonOutput output) throws Exception {

        File dir = new File(BASE_DIR);
        if (!dir.exists()) {
            dir.mkdirs();
        }

        Workbook wb = new XSSFWorkbook();

        // ===============================
        // 1️⃣ DIFFERENCES SHEET
        // ===============================
        Sheet diffSheet = wb.createSheet("Comparison Report");
        int rowNum = 0;

        Row header = diffSheet.createRow(rowNum++);
        header.createCell(0).setCellValue("Primary Key");
        header.createCell(1).setCellValue("Status");
        header.createCell(2).setCellValue("Column");
        header.createCell(3).setCellValue("Source Value");
        header.createCell(4).setCellValue("Target Value");

        for (Map.Entry<String, List<Difference>> e : output.getDifferences().entrySet()) {
            String pk = e.getKey();
            for (Difference d : e.getValue()) {
                Row r = diffSheet.createRow(rowNum++);
                r.createCell(0).setCellValue(pk);
                r.createCell(1).setCellValue("DIFFERENT");
                r.createCell(2).setCellValue(d.getColumnName());
                r.createCell(3).setCellValue(String.valueOf(d.getSourceValue()));
                r.createCell(4).setCellValue(String.valueOf(d.getTargetValue()));
            }
        }

        for (int i = 0; i < 5; i++) {
            diffSheet.autoSizeColumn(i);
        }

        // ===============================
        // 2️⃣ ONLY IN SOURCE SHEET
        // ===============================
        Sheet srcSheet = wb.createSheet("Only In Source");
        rowNum = 0;

        Row srcHeader = srcSheet.createRow(rowNum++);
        srcHeader.createCell(0).setCellValue("Primary Key");
        srcHeader.createCell(1).setCellValue("Record");

        for (Map.Entry<String, FlatRecord> e : output.getOnlyInSource().entrySet()) {
            Row r = srcSheet.createRow(rowNum++);
            r.createCell(0).setCellValue(e.getKey());
            r.createCell(1).setCellValue(e.getValue().getRows().toString());
        }

        srcSheet.autoSizeColumn(0);
        srcSheet.autoSizeColumn(1);

        // ===============================
        // 3️⃣ ONLY IN TARGET SHEET
        // ===============================
        Sheet tgtSheet = wb.createSheet("Only In Target");
        rowNum = 0;

        Row tgtHeader = tgtSheet.createRow(rowNum++);
        tgtHeader.createCell(0).setCellValue("Primary Key");
        tgtHeader.createCell(1).setCellValue("Record");

        for (Map.Entry<String, FlatRecord> e : output.getOnlyInTarget().entrySet()) {
            Row r = tgtSheet.createRow(rowNum++);
            r.createCell(0).setCellValue(e.getKey());
            r.createCell(1).setCellValue(e.getValue().getRows().toString());
        }

        tgtSheet.autoSizeColumn(0);
        tgtSheet.autoSizeColumn(1);

        // ===============================
        // SAVE FILE
        // ===============================
        String filePath =
                BASE_DIR + "\\comparison_" + System.currentTimeMillis() + ".xlsx";

        try (FileOutputStream fos = new FileOutputStream(filePath)) {
            wb.write(fos);
        }
        wb.close();

        return filePath;
    }
}
