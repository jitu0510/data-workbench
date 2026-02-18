package com.tyss.data.workbench.be.utils;


import com.tyss.data.workbench.be.acoe.entity.enums.CompareMethod;
import com.tyss.data.workbench.be.acoe.entity.enums.Transformation;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class MappingValidationUtil {

    public static void validateMapping(List<Map<String, String>> mappingData){
        validatePrimaryKey(mappingData);
        validateCompareMethod(mappingData);
        validateNumericTolerance(mappingData);
        validateTransformation(mappingData);
        validateNullEqualsBlank(mappingData);
    }
    public static void validatePrimaryKey(List<Map<String, String>> mappingData) {

        if (mappingData == null || mappingData.isEmpty()) {
            throw new IllegalArgumentException("Mapping file is empty.");
        }

        // Count rows where Is_Primary_Key = Y
        List<Map<String, String>> primaryKeys = mappingData.stream()
                .filter(row -> "Y".equalsIgnoreCase(row.get("Is_Primary_Key").trim()))
                .collect(Collectors.toList());

        int pkCount = primaryKeys.size();

        if (pkCount == 0) {
            throw new IllegalArgumentException(
                    "Validation Failed: No Primary Key defined in mapping file."
            );
        }

        if (pkCount > 1) {
            String pkColumns = primaryKeys.stream()
                    .map(row -> row.get("Source_Column"))
                    .collect(Collectors.joining(", "));

            throw new IllegalArgumentException(
                    "Validation Failed: Multiple Primary Keys found: " + pkColumns
            );
        }
    }

    public static void validateCompareMethod(List<Map<String, String>> mappingData) {

        for (Map<String, String> row : mappingData) {

            String compareFlag = row.get("Compare_Flag");
            String compareMethodValue = row.get("Compare_Method");
            String sourceColumn = row.get("Source_Column");

            // Validate only when Compare_Flag = Y
            if ("Y".equalsIgnoreCase(compareFlag)) {

                try {
                    // This will validate and convert
                    CompareMethod method =
                            CompareMethod.fromValue(compareMethodValue);

                    // Optional: replace string with normalized enum value
                    row.put("Compare_Method", method.getValue());

                } catch (IllegalArgumentException ex) {

                    throw new IllegalArgumentException(
                            "Invalid Compare_Method '" + compareMethodValue +
                                    "' for column: " + sourceColumn +
                                    ". Allowed values: EXACT, IGNORE_CASE, NUMERIC_TOLERANCE"
                    );
                }
            }
        }
    }



    public static void validateNumericTolerance(List<Map<String, String>> mappingData) {

        for (Map<String, String> row : mappingData) {

            String compareFlag = row.get("Compare_Flag");
            String compareMethodValue = row.get("Compare_Method");
            String toleranceValue = row.get("Tolerance");
            String sourceColumn = row.get("Source_Column");

            // Only validate when Compare_Flag = Y
            if ("Y".equalsIgnoreCase(compareFlag)) {

                CompareMethod method = CompareMethod.fromValue(compareMethodValue);

                if (CompareMethod.NUMERIC_TOLERANCE.equals(method)) {

                    // 1️⃣ Check if tolerance exists
                    if (toleranceValue == null || toleranceValue.trim().isEmpty()) {
                        throw new IllegalArgumentException(
                                "Tolerance value is required when Compare_Method is NUMERIC_TOLERANCE " +
                                        "(Column: " + sourceColumn + ")"
                        );
                    }

                    // 2️⃣ Validate numeric value
                    try {
                        BigDecimal tolerance = new BigDecimal(toleranceValue.trim());

                        // Optional: enforce non-negative rule
                        if (tolerance.compareTo(BigDecimal.ZERO) < 0) {
                            throw new IllegalArgumentException(
                                    "Tolerance must be >= 0 for column: " + sourceColumn
                            );
                        }

                    } catch (NumberFormatException e) {
                        throw new IllegalArgumentException(
                                "Invalid numeric Tolerance value '" + toleranceValue +
                                        "' for column: " + sourceColumn
                        );
                    }
                }
            }
        }
    }

    public static void validateTransformation(List<Map<String, String>> mappingData) {

        for (Map<String, String> row : mappingData) {

            String transformationValue = row.get("Transformation");
            String sourceColumn = row.get("Source_Column");

            try {
                // Convert & validate using enum
                Transformation transformation =
                        Transformation.fromValue(transformationValue);

                // Optional: normalize back to standard enum value
                row.put("Transformation", transformation.getValue());

            } catch (IllegalArgumentException ex) {

                throw new IllegalArgumentException(
                        "Invalid Transformation '" + transformationValue +
                                "' for column: " + sourceColumn +
                                ". Allowed values: NONE, TRIM, UPPER, LOWER"
                );
            }
        }
    }

    public static void validateNullEqualsBlank(List<Map<String, String>> mappingData) {

        for (Map<String, String> row : mappingData) {

            String nullEqualsBlank = row.get("Null_Equals_Blank");
            String sourceColumn = row.get("Source_Column");

            if (nullEqualsBlank == null || nullEqualsBlank.trim().isEmpty()) {
                throw new IllegalArgumentException(
                        "Null_Equals_Blank cannot be empty (Column: "
                                + sourceColumn + ")"
                );
            }

            String normalizedValue = nullEqualsBlank.trim().toUpperCase();

            if (!normalizedValue.equals("Y") && !normalizedValue.equals("N")) {
                throw new IllegalArgumentException(
                        "Invalid Null_Equals_Blank value '" + nullEqualsBlank +
                                "' for column: " + sourceColumn +
                                ". Allowed values: Y or N"
                );
            }

            // Optional: normalize back to uppercase
            row.put("Null_Equals_Blank", normalizedValue);
        }
    }





}

