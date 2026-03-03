package com.tyss.data.workbench.be.acoe;


import java.math.BigDecimal;

public class FieldRule {

    public final String sourceColumn;
    public final String targetColumn;
    public final boolean primaryKey;
    public final boolean compareFlag;

    public final String compareType;     // EXACT, IGNORE_CASE, NUMERIC_TOLERANCE
    public final BigDecimal tolerance;     // Used when compareMethod = NUMERIC_TOLERANCE
    public final String transformation;    // TRIM, UPPER, LOWER
    public final boolean nullEqualsBlank;

    public FieldRule(
            String sourceColumn,
            String targetColumn,
            boolean primaryKey,
            boolean compareFlag,
            String compareType,
            BigDecimal tolerance,
            String transformation,
            boolean nullEqualsBlank
    ) {
        this.sourceColumn = sourceColumn;
        this.targetColumn = targetColumn;
        this.primaryKey = primaryKey;
        this.compareFlag = compareFlag;
        this.compareType = compareType != null ? compareType : "EXACT";
        this.tolerance = tolerance;
        this.transformation = transformation;
        this.nullEqualsBlank = nullEqualsBlank;
    }
}
