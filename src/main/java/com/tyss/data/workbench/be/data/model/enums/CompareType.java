package com.tyss.data.workbench.be.data.model.enums;

import java.util.Arrays;

public enum CompareType {
    ONLY_IN_A_NOT_IN_B("Only in A not in B"),
    ONLY_IN_B_NOT_IN_A("Only in B not in A"),
    DIFFERENCE("Difference");

    private final String label;
    CompareType(String label) { this.label = label; }
    public String getLabel() { return label; }

    public static CompareType fromLabel(String label) {
        return Arrays.stream(values())
                .filter(c -> c.label.equalsIgnoreCase(label.trim()))
                .findFirst().orElse(DIFFERENCE);
    }
}
