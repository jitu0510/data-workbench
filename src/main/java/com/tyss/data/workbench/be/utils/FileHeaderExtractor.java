package com.tyss.data.workbench.be.utils;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.util.*;

public class FileHeaderExtractor {

    public static List<String> extractHeaders(MultipartFile file) throws Exception {

        String fileName = file.getOriginalFilename();
        if (fileName == null) {
            throw new RuntimeException("Invalid file name");
        }

        String lowerFileName = fileName.toLowerCase();

        if (lowerFileName.endsWith(".csv")) {
            return extractCsvHeaders(file);
        }
        else if (lowerFileName.endsWith(".xlsx") || lowerFileName.endsWith(".xls")) {
            return extractExcelHeaders(file, lowerFileName);
        }
        else if (lowerFileName.endsWith(".json")) {
            return extractJsonHeaders(file);
        }
        else {
            throw new RuntimeException("Unsupported file type");
        }
    }

    // ---------------- CSV ----------------
    private static List<String> extractCsvHeaders(MultipartFile file) throws Exception {
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(file.getInputStream()))) {

            String firstLine = reader.readLine();
            if (firstLine == null) {
                throw new RuntimeException("CSV file is empty");
            }

            String[] headers = Arrays.stream(firstLine.split(","))
                    .map(h -> h.trim().replaceAll("^\"|\"$", ""))  // remove leading/trailing quotes
                    .toArray(String[]::new);

            return Arrays.asList(headers);
        }
    }

    // ---------------- EXCEL ----------------
    private static List<String> extractExcelHeaders(MultipartFile file, String fileName) throws Exception {

        Workbook workbook;

        if (fileName.endsWith(".xlsx")) {
            workbook = new XSSFWorkbook(file.getInputStream());
        } else {
            workbook = new HSSFWorkbook(file.getInputStream());
        }

        Sheet sheet = workbook.getSheetAt(0);
        Row headerRow = sheet.getRow(0);

        if (headerRow == null) {
            throw new RuntimeException("Excel file has no header row");
        }

        List<String> headers = new ArrayList<>();

        for (Cell cell : headerRow) {
            headers.add(cell.getStringCellValue());
        }

        workbook.close();
        return headers;
    }

    // ---------------- JSON ----------------
    private static List<String> extractJsonHeaders(MultipartFile file) throws Exception {

        ObjectMapper mapper = new ObjectMapper();
        JsonNode rootNode = mapper.readTree(file.getInputStream());

        JsonNode objectNode = extractFirstObjectFromJson(rootNode);

        if (objectNode == null || !objectNode.isObject()) {
            throw new RuntimeException("Could not find a valid JSON object to extract headers.");
        }

        List<String> headers = new ArrayList<>();
        objectNode.fieldNames().forEachRemaining(headers::add);

        return headers;
    }


    private static JsonNode extractFirstObjectFromJson(JsonNode rootNode) {

        if (rootNode == null) {
            return null;
        }

        // Case 1: Root is Array
        if (rootNode.isArray() && rootNode.size() > 0) {
            JsonNode firstElement = rootNode.get(0);
            if (firstElement.isObject()) {
                return firstElement;
            }
        }

        // Case 2: Root is Object
        if (rootNode.isObject()) {

            // If object directly contains fields (simple JSON)
            if (rootNode.fieldNames().hasNext()) {

                // Check if any field contains an array
                Iterator<Map.Entry<String, JsonNode>> fields = rootNode.fields();

                while (fields.hasNext()) {
                    Map.Entry<String, JsonNode> entry = fields.next();
                    JsonNode value = entry.getValue();

                    if (value.isArray() && value.size() > 0 && value.get(0).isObject()) {
                        return value.get(0); // 🔥 This handles your case
                    }
                }

                // If no array found → return root itself
                return rootNode;
            }
        }

        return null;
    }



}
