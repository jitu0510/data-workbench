package com.tyss.data.workbench.be.acoe;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tyss.data.workbench.be.service.AmazonClientService;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.apache.poi.ss.usermodel.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import com.fasterxml.jackson.core.type.TypeReference;


import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.ZoneOffset;
import java.util.*;

@Component
public class FileDataReader {

    @Autowired
    private AmazonClientService amazonClientService;

    public List<Map<String, Object>> readCsv(String s3Path) throws Exception {

        byte[] csvBytes = amazonClientService.downloadWorkbookAsBytesFromS3(s3Path);

        try (InputStream csvStream = new ByteArrayInputStream(csvBytes)) {
            return readCsv(csvStream);
        }
    }


    public List<Map<String, Object>> readCsv(InputStream inputStream) throws Exception {

        List<Map<String, Object>> rows = new ArrayList<>();

        try (
                Reader reader = new InputStreamReader(inputStream, StandardCharsets.UTF_8);
                CSVParser csvParser = new CSVParser(
                        reader,
                        CSVFormat.DEFAULT
                                .withFirstRecordAsHeader()
                                .withIgnoreSurroundingSpaces()
                                .withTrim()
                )
        ) {
            for (CSVRecord record : csvParser) {
                Map<String, Object> row = new LinkedHashMap<>();

                for (String header : csvParser.getHeaderMap().keySet()) {
                    String column = header.toLowerCase();
                    String value = record.get(header);
                    row.put(column, normalizeFileValue(value));
                }
                rows.add(row);
            }
        }

        return rows;
    }




    public List<Map<String, Object>> readExcel(String path) throws Exception {

        List<Map<String, Object>> rows = new ArrayList<>();

        try (Workbook wb = WorkbookFactory.create(new File(path))) {

            Sheet sheet = wb.getSheetAt(0);
            Row headerRow = sheet.getRow(0);

            for (int r = 1; r <= sheet.getLastRowNum(); r++) {
                Row dataRow = sheet.getRow(r);
                Map<String, Object> row = new LinkedHashMap<>();

                for (int c = 0; c < headerRow.getLastCellNum(); c++) {
                    String col = headerRow.getCell(c)
                            .getStringCellValue()
                            .toLowerCase();

                    Cell cell = dataRow.getCell(c);
                    row.put(col, normalizeExcelValue(cell));
                }
                rows.add(row);
            }
        }
        return rows;
    }


    public List<Map<String, Object>> readJson(String path) throws Exception {

        ObjectMapper mapper = new ObjectMapper();
        JsonNode root = mapper.readTree(new File(path));

        List<Map<String, Object>> rows = new ArrayList<>();

        extractRows(root, rows, mapper);

        if (rows.isEmpty()) {
            throw new IllegalArgumentException("No usable records found in JSON file");
        }

        return rows;
    }

    private void extractRows(
            JsonNode node,
            List<Map<String, Object>> rows,
            ObjectMapper mapper
    ) {

        if (node == null || node.isNull()) {
            return;
        }

        // ✅ Case 1: Array → recurse into elements
        if (node.isArray()) {
            for (JsonNode element : node) {
                extractRows(element, rows, mapper);
            }
            return;
        }

        // ✅ Case 2: Object
        if (node.isObject()) {

            // If object itself looks like a row → collect it
            if (isRowObject(node)) {
                Map<String, Object> row =
                        mapper.convertValue(node, new TypeReference<>() {});
                rows.add(row);
            }

            // Recurse into fields to find nested arrays / objects
            Iterator<JsonNode> fields = node.elements();
            while (fields.hasNext()) {
                extractRows(fields.next(), rows, mapper);
            }
        }
    }

    private boolean isRowObject(JsonNode node) {

        // Must be an object
        if (!node.isObject()) return false;

        // Ignore objects with only metadata
        if (node.size() == 0) return false;

        // Must have at least one primitive field
        for (Iterator<JsonNode> it = node.elements(); it.hasNext(); ) {
            JsonNode child = it.next();
            if (child.isValueNode()) {
                return true;
            }
        }
        return false;
    }




    private Object normalizeFileValue(Object value) {

        if (value == null) return null;

        // Trim strings
        if (value instanceof String) {
            return ((String) value).trim();
        }

        // Date string → yyyy-MM-dd
        if (value instanceof Date) {
            return ((Date) value)
                    .toInstant()
                    .atZone(ZoneOffset.UTC)
                    .toLocalDate()
                    .toString();
        }

        return value;
    }

    private Object normalizeExcelValue(Cell cell) {

        if (cell == null) return null;

        switch (cell.getCellType()) {

            case STRING:
                return cell.getStringCellValue().trim();

            case NUMERIC:
                if (DateUtil.isCellDateFormatted(cell)) {
                    return cell.getDateCellValue()
                            .toInstant()
                            .atZone(ZoneOffset.UTC)
                            .toLocalDate()
                            .toString(); // yyyy-MM-dd
                }
                return cell.getNumericCellValue();

            case BOOLEAN:
                return cell.getBooleanCellValue();

            case FORMULA:
                return cell.getCellFormula(); // OR evaluate if needed

            case BLANK:
                return null;

            default:
                return cell.toString();
        }
    }


}
