package com.tyss.data.workbench.be.service.impl;

import com.tyss.data.workbench.be.data.model.dto.SummarySheetDto;
import com.tyss.data.workbench.be.data.model.entities.MetaDataComparisionResult;
import com.tyss.data.workbench.be.service.CellFormatingService;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.streaming.SXSSFSheet;
import org.apache.spark.sql.Dataset;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
@RequiredArgsConstructor
public class CellFormatingServiceImpl implements CellFormatingService {

    private CellStyle headerStyle;
    private CellStyle normalStyle;
    private CellStyle countStyle;
    private CellStyle mismatchStyle;

    @Override
    public void initializeCellStyles(Workbook workbook) {

        headerStyle = createHeaderCellStyle(workbook);
        normalStyle = createNormalCellStyle(workbook);
        countStyle = createCountCellStyle(workbook);
        mismatchStyle = createMismatchCellStyle(workbook);
    }

    @Override
    public void createSummarySheet(Sheet sheet, String sourceSchema, String targetSchema, String sourceTable, String targetTable, long sourceCount, long targetCount, boolean schemasMatch) {

        // Merge cells for Source System and Target System headers
        sheet.addMergedRegion(new CellRangeAddress(0, 0, 0, 1));
        sheet.addMergedRegion(new CellRangeAddress(0, 0, 2, 3));

        int i = 0;
        // Create the header row
        Row headerRow = sheet.createRow(i++);
        createCell(headerRow, 0, "Source System", headerStyle);
        createCell(headerRow, 2, "Target System", headerStyle);

        if (Objects.nonNull(sourceSchema) && Objects.nonNull(targetSchema)) {
            // Create the schema row
            Row schemaRow = sheet.createRow(i++);
            createCell(schemaRow, 0, "Schema", normalStyle);
            createCell(schemaRow, 1, sourceSchema, normalStyle);
            createCell(schemaRow, 2, "Schema", normalStyle);
            createCell(schemaRow, 3, targetSchema, normalStyle);
        }

        // Create the table name row
        Row tableRow = sheet.createRow(i++);
        createCell(tableRow, 0, "Table Name", normalStyle);
        createCell(tableRow, 1, sourceTable, normalStyle);
        createCell(tableRow, 2, "Table Name", normalStyle);
        createCell(tableRow, 3, targetTable, normalStyle);

        // Create the record count row
        Row countRow = sheet.createRow(i++);
        createCell(countRow, 0, "Record Count", normalStyle);
        createCell(countRow, 1, String.valueOf(sourceCount), countStyle);
        createCell(countRow, 2, "Record Count", normalStyle);
        createCell(countRow, 3, String.valueOf(targetCount), countStyle);

        // Create the duplicate records row
        Row duplicateRow = sheet.createRow(i++);
        createCell(duplicateRow, 0, "Duplicate Records", normalStyle);
        createCell(duplicateRow, 1, "No", normalStyle);
        createCell(duplicateRow, 2, "Duplicate Records", normalStyle);
        createCell(duplicateRow, 3, "No", normalStyle);

        // Create the schemas match row
        Row schemaMatchRow = sheet.createRow(i++);
        createCell(schemaMatchRow, 0, "Schemas Match", normalStyle);
        createCell(schemaMatchRow, 1, schemasMatch ? "Yes" : "No", normalStyle);
    }

    private void trackSheets(Sheet sheet) {
        if (sheet instanceof SXSSFSheet) {
            SXSSFSheet sxssfSheet = (SXSSFSheet) sheet;
            sxssfSheet.trackAllColumnsForAutoSizing();
        }
    }

    @Override
    public void createSummarySheet(SummarySheetDto summarySheetDto) {
        Sheet sheet = summarySheetDto.getSheet();

        trackSheets(sheet);

        String sourceSchema = summarySheetDto.getSourceSchema();
        String targetSchema = summarySheetDto.getTargetSchema();

        // Merge cells for Source System and Target System headers
        sheet.addMergedRegion(new CellRangeAddress(0, 0, 0, 1));
        sheet.addMergedRegion(new CellRangeAddress(0, 0, 2, 3));

        int i = 0;
        // Create the header row
        Row headerRow = sheet.createRow(i++);
        createCell(headerRow, 0, "Source Table", headerStyle);
        createCell(headerRow, 2, "Target Table", headerStyle);

        if (Objects.nonNull(sourceSchema) && Objects.nonNull(targetSchema)) {
            // Create the schema row
            Row schemaRow = sheet.createRow(i++);
            createCell(schemaRow, 0, "Schema", normalStyle);
            createCell(schemaRow, 1, sourceSchema, normalStyle);
            createCell(schemaRow, 2, "Schema", normalStyle);
            createCell(schemaRow, 3, targetSchema, normalStyle);
        }

        // Create the table name row
        Row tableRow = sheet.createRow(i++);
        createCell(tableRow, 0, "Table Name", normalStyle);
        createCell(tableRow, 1, summarySheetDto.getSourceTable(), normalStyle);
        createCell(tableRow, 2, "Table Name", normalStyle);
        createCell(tableRow, 3, summarySheetDto.getTargetTable(), normalStyle);

        // Create the record count row
        Row countRow = sheet.createRow(i++);
        createCell(countRow, 0, "Record Count", normalStyle);
        createCell(countRow, 1, String.valueOf(summarySheetDto.getSourceCount()), normalStyle);
        createCell(countRow, 2, "Record Count", normalStyle);
        if (Objects.equals(summarySheetDto.getSourceCount(), summarySheetDto.getTargetCount())) {
            createCell(countRow, 3, String.valueOf(summarySheetDto.getTargetCount()), normalStyle);
        } else {
            createCell(countRow, 3, String.valueOf(summarySheetDto.getTargetCount()), countStyle);
        }

        // Create the matching count row
        Row matchingRow = sheet.createRow(i++);
        createCell(matchingRow, 0, "Matching Count", normalStyle);
        createCell(matchingRow, 1, String.valueOf(summarySheetDto.getMachingInSource()), normalStyle);
        createCell(matchingRow, 2, "Matching Count", normalStyle);
        if (Objects.equals(summarySheetDto.getMachingInSource(), summarySheetDto.getMachingInTarget())) {
            createCell(matchingRow, 3, String.valueOf(summarySheetDto.getMachingInTarget()), normalStyle);
        } else {
            createCell(matchingRow, 3, String.valueOf(summarySheetDto.getMachingInTarget()), countStyle);
        }

        //Create the duplicate records row
        Row duplicateRow = sheet.createRow(i++);
        createCell(duplicateRow, 0, "Mismatched Records", normalStyle);
        createCell(duplicateRow, 1, summarySheetDto.getMismatchedDataCount().toString(), normalStyle);
//        // Create the schemas match row
//        Row schemaMatchRow = sheet.createRow(i++);
//        createCell(schemaMatchRow, 0, "Schemas Match", normalStyle);
//        createCell(schemaMatchRow, 1, summarySheetDto.getSchemasMatch() ? "Yes" : "No", normalStyle);

        // Auto-size columns
        for (int col = 0; col <= 3; col++) {
            sheet.autoSizeColumn(col);
        }
    }

    @Override
    public void createDataSheet(Sheet sheet, Dataset<org.apache.spark.sql.Row> data) {

        trackSheets(sheet);

        // Create header row
        Row headerRow = sheet.createRow(0);
        for (int i = 0; i < data.columns().length; i++) {
            createCell(headerRow, i, data.columns()[i], headerStyle);
        }

        // Collect data into a list
        List<org.apache.spark.sql.Row> rows = data.collectAsList();
        for (int i = 0; i < rows.size(); i++) {
            Row dataRow = sheet.createRow(i + 1);
            for (int j = 0; j < data.columns().length; j++) {
                Object value = rows.get(i).get(j);
                Cell cell = dataRow.createCell(j);
                // Check if the value is numeric and round if needed
                if (value instanceof Number) {
                    double number = ((Number) value).doubleValue();
                    if (value.toString().contains(".")) {
                        cell.setCellValue(Math.round(number * 100.0) / 100.0); // Round to 2 decimal places
                    } else {
                        cell.setCellValue(number); // No rounding needed
                    }
                } else {
                    String cellValue = (value != null) ? value.toString() : ""; // Handle null values
                    cell.setCellValue(cellValue);
                }

                cell.setCellStyle(normalStyle); // Apply the normal style
            }
        }

        // Auto-size columns
        for (int i = 0; i < data.columns().length; i++) {
            sheet.autoSizeColumn(i);
        }
    }

    @Override
    public void createDataMismatchSheet(
            Sheet sheet,
            Dataset<org.apache.spark.sql.Row> data,
            Dataset<org.apache.spark.sql.Row> sourceData,
            int columnSize,
            String primaryKey) {

        trackSheets(sheet);
        Workbook workbook = sheet.getWorkbook(); // kept in case you need it

        // All columns from the mismatchedData DF
        final List<String> allColumns = Arrays.asList(data.columns());

        // 1) Split into visible vs mismatch-flag columns
        List<String> visibleColumns = new ArrayList<>();
        List<String> mismatchFlagColumns = new ArrayList<>();

        for (String col : allColumns) {
            if (col.endsWith("_mismatch")) {
                mismatchFlagColumns.add(col);
            } else {
                visibleColumns.add(col);
            }
        }

        // 2) Decide which visible columns we actually show
        // If columnSize <= 0 or larger than visibleColumns.size(), show all
        final List<String> finalVisibleColumns =
                (columnSize > 0 && columnSize < visibleColumns.size())
                        ? visibleColumns.subList(0, columnSize)
                        : visibleColumns;

        // 3) Map visible column -> mismatch flag column
        //    pattern: base = columnName without "_mismatch"
        //    src_<base>, tgt_<base>, base_mismatch
        final Map<String, String> mismatchByVisibleColumn = new HashMap<>();

        for (String flagCol : mismatchFlagColumns) {
            if (!flagCol.endsWith("_mismatch")) {
                continue;
            }
            String base = flagCol.substring(0, flagCol.length() - "_mismatch".length());

            String srcCol = "src_" + base;
            String tgtCol = "tgt_" + base;

            // Always highlight target; optionally also source
            if (finalVisibleColumns.contains(tgtCol)) {
                mismatchByVisibleColumn.put(tgtCol, flagCol);
            }
            if (finalVisibleColumns.contains(srcCol)) {
                mismatchByVisibleColumn.put(srcCol, flagCol);
            }
        }

        // 4) Header row
        Row header = sheet.createRow(0);
        for (int i = 0; i < finalVisibleColumns.size(); i++) {
            String colName = finalVisibleColumns.get(i);
            createCell(header, i, colName, headerStyle);
        }

        // 5) Data rows
        data.toLocalIterator().forEachRemaining(row -> {
            int rowNum = sheet.getLastRowNum() + 1;
            org.apache.poi.ss.usermodel.Row excelRow = sheet.createRow(rowNum);

            for (int visIndex = 0; visIndex < finalVisibleColumns.size(); visIndex++) {
                String colName = finalVisibleColumns.get(visIndex);

                // Index of this column in Spark row
                int dfIndex = allColumns.indexOf(colName);
                if (dfIndex < 0) {
                    continue; // safety
                }

                Cell cell = excelRow.createCell(visIndex);
                Object value = row.get(dfIndex);

                // Write value
                if (value instanceof Number) {
                    double number = ((Number) value).doubleValue();
                    if (value.toString().contains(".")) {
                        cell.setCellValue(Math.round(number * 100.0) / 100.0); // 2 decimals
                    } else {
                        cell.setCellValue(number);
                    }
                } else {
                    cell.setCellValue(value != null ? value.toString() : "");
                }

                // Apply mismatch style if this column has an associated flag
                String flagCol = mismatchByVisibleColumn.get(colName);
                if (flagCol != null) {
                    int flagIndex = allColumns.indexOf(flagCol);
                    boolean isMismatch = false;

                    if (flagIndex >= 0) {
                        Object flagVal = row.get(flagIndex);
                        if (flagVal instanceof Boolean) {
                            isMismatch = (Boolean) flagVal;
                        }
                    }

                    cell.setCellStyle(isMismatch ? mismatchStyle : normalStyle);
                } else {
                    cell.setCellStyle(normalStyle);
                }
            }
        });

        // 6) Auto-size columns
        for (int i = 0; i < finalVisibleColumns.size(); i++) {
            sheet.autoSizeColumn(i);
        }
    }





    private String createRowKey(org.apache.spark.sql.Row row, String primaryKey) {
        Object value = row.getAs(primaryKey);
        return value != null ? value.toString() : "";
    }

    @Override
    public void createSummarySheet(Sheet summarySheet, String sourceSchema, String targetSchema, String tableSchema, String tableName, boolean b) {

    }

    @Override
    public void createMetaDataSheet(Sheet sheet, List<MetaDataComparisionResult> results) {

        trackSheets(sheet);
        int rowIndex = 0;

        if (Objects.isNull(results)) {
            createCell(sheet.createRow(rowIndex), 0, "Message", headerStyle);
            createCell(sheet.createRow(++rowIndex), 0, "No metadata test results found", normalStyle);
            for (int col = 0; col < 1; col++) {
                sheet.autoSizeColumn(col);
            }
            return;
        }

        Row headerRow = sheet.createRow(rowIndex++);
        createCell(headerRow, 0, "Expected Column Name", headerStyle);
        createCell(headerRow, 1, "Actual Column Name", headerStyle);
        createCell(headerRow, 2, "Expected Data Type", headerStyle);
        createCell(headerRow, 3, "Actual Data Type", headerStyle);
        createCell(headerRow, 4, "Expected Column Size", headerStyle);
        createCell(headerRow, 5, "Actual Column Size", headerStyle);
        createCell(headerRow, 6, "Result", headerStyle);

        for (MetaDataComparisionResult result : results) {
            Row row = sheet.createRow(rowIndex++);
            createCell(row, 0, result.getExpectedColumnName(), normalStyle);
            createCell(row, 2, result.getExpectedDataType(), normalStyle);
            createCell(row, 4, String.valueOf(result.getExpectedColumnSize()), normalStyle);
            createCell(row, 1, result.getActualColumnName(), result.isColumnMismatched() ? mismatchStyle: normalStyle);
            createCell(row, 3, result.getActualDataType(), result.isDataTypeMismatched() ? mismatchStyle: normalStyle);
            createCell(row, 5, String.valueOf(result.getActualColumnSize()), result.isColumnSizeMismatched() ? mismatchStyle: normalStyle);
            createCell(row, 6, result.getResult(),result.getResult().equalsIgnoreCase("Fail")? mismatchStyle: normalStyle);
        }

        for (int col = 0; col <= 6; col++) {
            sheet.autoSizeColumn(col);
        }
    }

    @Override
    public void createAggregateResultsSheet(Sheet sheet, Map<String, Object> aggregateResults, Map<String, Boolean> checks) {
        trackSheets(sheet);
        int rowIndex = 0;
        if (aggregateResults.containsValue("No data profiling test results found")) {
            createCell(sheet.createRow(rowIndex), 0, "Message", headerStyle);
            createCell(sheet.createRow(++rowIndex), 0, (String) aggregateResults.getOrDefault("Message", null), normalStyle);
            for (int col = 0; col < 1; col++) {
                sheet.autoSizeColumn(col);
            }
            return;
        }

        Row headerRow = sheet.createRow(rowIndex++);

        // Dynamically create header cells based on checks
        createCell(headerRow, 0, "Column Name", headerStyle);
        int colIndex = 1;
        for (String check : checks.keySet()) {
            if (checks.get(check)) {
                createCell(headerRow, colIndex++, check, headerStyle);
            }
        }

        // Fill data
        for (Map.Entry<String, Object> entry : aggregateResults.entrySet()) {
            String columnName = entry.getKey();
            Map<String, Object> columnAggregates = (Map<String, Object>) entry.getValue();

            System.out.println(columnAggregates);

            Row row = sheet.createRow(rowIndex++);
            row.createCell(0).setCellValue(columnName);
            colIndex = 1;
            for (String check : checks.keySet()) {
                if (checks.get(check)) {
                    Object value = null;
                    if (check.contains("Count") || check.equals("Min Value") || check.equals("Max Value")) {
                        value = columnAggregates.get(check);
                    } else {
                        value = columnAggregates.get(check + " Count");
                    }
                    if (value instanceof Number){
                        double number = ((Number) value).doubleValue();
                        if (value.toString().contains(".")) {
                            row.createCell(colIndex++).setCellValue(String.valueOf(Math.round(number * 100.0) / 100.0));
                        } else {
                            row.createCell(colIndex++).setCellValue(String.valueOf(value)); // No rounding needed
                        }
                    }else {
                        row.createCell(colIndex++).setCellValue(String.valueOf(value));
                    }
                }
            }
        }
        for (int col = 0; col <= 6; col++) {
            sheet.autoSizeColumn(col);
        }
    }

    private CellStyle createHeaderCellStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
        Font font = workbook.createFont();
        font.setBold(true);
        style.setFont(font);
//        style.setAlignment(HorizontalAlignment.LEFT);
        style.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        setThinBorderStyle(style);
        return style;
    }

    private CellStyle createNormalCellStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
//        style.setAlignment(HorizontalAlignment.LEFT);
        style.setFillForegroundColor(IndexedColors.WHITE.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        setThinBorderStyle(style);
        return style;
    }

    private CellStyle createMismatchCellStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
        Font font = workbook.createFont();
        font.setColor(IndexedColors.RED.getIndex());
        style.setFont(font);
//        style.setAlignment(HorizontalAlignment.LEFT);
        style.setFillForegroundColor(IndexedColors.WHITE.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        setThinBorderStyle(style);
        return style;
    }

    private void createCell(Row row, int column, String value, CellStyle style) {
        Cell cell = row.createCell(column);
        cell.setCellValue(value);
        cell.setCellStyle(style);
    }

    private CellStyle createCountCellStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
        Font font = workbook.createFont();
        font.setColor(IndexedColors.RED.getIndex());
        style.setFont(font);
//        style.setAlignment(HorizontalAlignment.LEFT);
        style.setFillForegroundColor(IndexedColors.WHITE.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        setThinBorderStyle(style);
        return style;
    }

    private void setThinBorderStyle(CellStyle style) {
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
    }

}
