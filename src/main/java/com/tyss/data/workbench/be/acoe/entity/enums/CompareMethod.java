package com.tyss.data.workbench.be.acoe.entity.enums;

public enum CompareMethod {

    EXACT("EXACT"),
    IGNORE_CASE("IGNORE_CASE"),
    NUMERIC_TOLERANCE("NUMERIC_TOLERANCE");

    private final String value;

    CompareMethod(String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }

    public static CompareMethod fromValue(String value) {

        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("Compare_Method cannot be null or empty");
        }

        for (CompareMethod method : CompareMethod.values()) {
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


