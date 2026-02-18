package com.tyss.data.workbench.be.utils;


import com.amazonaws.services.s3.model.S3Object;
import com.tyss.data.workbench.be.acoe.entity.enums.CompareMethod;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.FileInputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.*;

public class MappingFileUtil {

    public static List<Map<String, String>> readExcel(S3Object s3Object) throws Exception {

        List<Map<String, String>> mappingDataList = new ArrayList<>();

        try (InputStream is = s3Object.getObjectContent();
             Workbook workbook = new XSSFWorkbook(is)) {

            Sheet sheet = workbook.getSheetAt(0);
            Iterator<Row> rows = sheet.iterator();

            if (!rows.hasNext()) {
                return mappingDataList;
            }

            // Read Header Row
            Row headerRow = rows.next();
            List<String> headers = new ArrayList<>();

            for (Cell cell : headerRow) {
                headers.add(getCellValue(cell));
            }

            // Read Data Rows
            while (rows.hasNext()) {
                Row row = rows.next();
                Map<String, String> rowData = new HashMap<>();

                for (int i = 0; i < headers.size(); i++) {
                    Cell cell = row.getCell(i, Row.MissingCellPolicy.CREATE_NULL_AS_BLANK);
                    rowData.put(headers.get(i), getCellValue(cell));
                }

                mappingDataList.add(rowData);
            }
        }

        return mappingDataList;
    }


    private static String getCellValue(Cell cell) {

        return switch (cell.getCellType()) {
            case STRING -> cell.getStringCellValue().trim();

            case NUMERIC -> {
                if (DateUtil.isCellDateFormatted(cell)) {
                    yield cell.getDateCellValue().toString();
                } else {
                    yield String.valueOf(
                            BigDecimal.valueOf(cell.getNumericCellValue())
                                    .stripTrailingZeros()
                                    .toPlainString()
                    );
                }
            }

            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());

            case FORMULA -> cell.getCellFormula();

            default -> "";
        };
    }

}
