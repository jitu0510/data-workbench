package com.tyss.data.workbench.be.acoe.entity.enums;

public enum CompareType {

    EXACT("EXACT"),
    IGNORE_CASE("IGNORE_CASE"),
    NUMERIC_TOLERANCE("NUMERIC_TOLERANCE");

    private final String value;

    CompareType(String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }

    public static CompareType fromValue(String value) {

        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("Compare_Method cannot be null or empty");
        }

        for (CompareType method : CompareType.values()) {
            if (method.value.equalsIgnoreCase(value.trim())) {
                return method;
            }
        }

        throw new IllegalArgumentException(
                "Invalid Compare_Method: " + value +
                        ". Allowed values: EXACT, IGNORE_CASE, NUMERIC_TOLERANCE"
        );
    }
}


