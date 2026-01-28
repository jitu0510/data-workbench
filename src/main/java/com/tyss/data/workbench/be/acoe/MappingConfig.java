package com.tyss.data.workbench.be.acoe;


import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.File;
import java.io.FileInputStream;
import java.math.BigDecimal;
import java.util.*;

public class MappingConfig {

    private final Map<String, FieldRule> ruleMap = new LinkedHashMap<>();
    private final List<String> primaryKeys = new ArrayList<>();

    public MappingConfig(File excelFile) throws Exception {
        load(excelFile);
    }

    public List<FieldRule> getPrimaryKeyRules() {
        return ruleMap.values()
                .stream()
                .filter(r -> r.primaryKey)
                .toList();
    }


    // ---------------------------------------------------------
    // LOAD MAPPING XLSX
    // ---------------------------------------------------------
    private void load(File file) throws Exception {

        try (FileInputStream fis = new FileInputStream(file);
             Workbook wb = new XSSFWorkbook(fis)) {

            Sheet sheet = wb.getSheet("Field_Mapping");
            if (sheet == null) {
                throw new IllegalStateException("Missing sheet: Field_Mapping");
            }

            // Header indexes
            Map<String, Integer> colIndex = readHeaderIndexes(sheet.getRow(0));

            // Read rows
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {

                Row row = sheet.getRow(i);
                if (row == null) continue;

                String srcCol = getString(row, colIndex.get("Source_Column"));
                String tgtCol = getString(row, colIndex.get("Target_Column"));
                boolean isPk = "Y".equalsIgnoreCase(getString(row, colIndex.get("Is_Primary_Key")));
                boolean compare = "Y".equalsIgnoreCase(getString(row, colIndex.get("Compare_Flag")));
                String compareMethod = getString(row, colIndex.get("Compare_Method"));
                String transform = getString(row, colIndex.get("Transformation"));
                boolean nullBlank = "Y".equalsIgnoreCase(getString(row, colIndex.get("Null_Equals_Blank")));

                BigDecimal tolerance = null;
                String tolStr = getString(row, colIndex.get("Tolerance"));
                if (tolStr != null && !tolStr.isEmpty()) {
                    try {
                        tolerance = new BigDecimal(tolStr);
                    } catch (Exception ignored) {
                    }
                }

                FieldRule rule = new FieldRule(
                        srcCol,
                        tgtCol,
                        isPk,
                        compare,
                        compareMethod,
                        tolerance,
                        transform,
                        nullBlank
                );

                ruleMap.put(srcCol, rule);

                if (isPk) {
                    System.out.println("Adding Src PK: "+srcCol);
                    System.out.println("Adding Tgt PK: "+tgtCol);
                    primaryKeys.add(srcCol);
                    primaryKeys.add(tgtCol);
                }
            }
        }
    }

    // ---------------------------------------------------------
    // UTILITIES
    // ---------------------------------------------------------
    private Map<String, Integer> readHeaderIndexes(Row header) {
        Map<String, Integer> map = new HashMap<>();
        for (Cell cell : header) {
            map.put(cell.getStringCellValue().trim(), cell.getColumnIndex());
        }
        return map;
    }

    private String getString(Row row, Integer colIndex) {
        if (colIndex == null) return null;
        Cell cell = row.getCell(colIndex);
        if (cell == null) return null;

        if (cell.getCellType() == CellType.STRING) {
            return cell.getStringCellValue().trim();
        }
        if (cell.getCellType() == CellType.NUMERIC) {
            return BigDecimal.valueOf(cell.getNumericCellValue()).stripTrailingZeros().toPlainString();
        }
        return null;
    }

    // ---------------------------------------------------------
    // PUBLIC API
    // ---------------------------------------------------------
    public boolean hasRule(String sourceColumn) {
        return ruleMap.containsKey(sourceColumn);
    }

    public FieldRule getRule(String sourceColumn) {
        return ruleMap.get(sourceColumn);
    }

    public List<String> getPrimaryKeys() {
        return primaryKeys;
    }

    public Set<String> getAllSourceColumns() {
        return ruleMap.keySet();
    }
}

