package com.tyss.data.workbench.be.data.model.entities;

import com.amazonaws.services.quicksight.model.ColumnRole;
import lombok.Data;

@Data
public class ColumnMappingDto {

    private String sourceColumnName;
    private String targetColumnName;

    private ColumnRole role;     // JOIN_KEY, DATA
    private boolean compare;     // include/exclude

    private ComparisonRuleDto comparisonRule;
}

