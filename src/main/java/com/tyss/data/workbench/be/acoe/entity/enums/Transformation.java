package com.tyss.data.workbench.be.acoe.entity.enums;

import java.util.Arrays;
import java.util.stream.Collectors;

public enum Transformation {

    NONE("NONE"),
    TRIM("TRIM"),
    UPPER("UPPER"),
    LOWER("LOWER");

    private final String value;

    Transformation(String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }

    public static Transformation fromValue(String value) {

        if (value == null || value.trim().isEmpty()) {
            return NONE; // Default if blank in mapping file
        }

        for (Transformation transformation : Transformation.values()) {
            if (transformation.value.equalsIgnoreCase(value.trim())) {
                return transformation;
            }
        }

        throw new IllegalArgumentException(
                "Invalid Transformation: " + value +
                        ". Allowed values: " +
                        Arrays.stream(Transformation.values())
                                .map(Transformation::getValue)
                                .collect(Collectors.joining(", "))
        );
    }
}
