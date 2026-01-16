package com.tyss.data.workbench.be.data.model.entities;

import lombok.Data;

@Data
public class ComparisonRuleDto {

    private RuleType type;
    private Object value;

    public enum RuleType {
        EXACT,
        IGNORE_CASE,
        NUMERIC_TOLERANCE,
        DATE_FORMAT,
        TRIM_IGNORE_EMPTY
    }
}

