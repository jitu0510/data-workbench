package com.tyss.data.workbench.be.acoe;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.tyss.data.workbench.be.acoe.entity.enums.CompareMethod;
import com.tyss.data.workbench.be.acoe.entity.enums.Transformation;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class ColumnMapping {

    private String sourceColumnName;
    private String targetColumnName;
    private boolean primaryKey;

    private CompareMethod compareMethod;   // EXACT, IGNORE_CASE, NUMERIC_TOLERANCE
    private Double tolerance;              // null for non-numeric comparisons
    private Transformation transformation; // TRIM, UPPER, LOWER, etc.
    private Boolean nullEqualsBlank;       // Y/N as boolean
    private String sourceDateFormat;
    private String targetDateFormat;

    private String sourceTimestampFormat;
    private String targetTimestampFormat;


    private Boolean compareFlag;  //comparison required or not

}
