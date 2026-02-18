package com.tyss.data.workbench.be.acoe.entity;

import com.tyss.data.workbench.be.data.model.dto.FactDto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ColumnQualityRule {

    private String regexPattern;         // e.g., "^[A-Za-z0-9]+$"
    private Boolean allowNull;           // optional
    private Integer minLength;
    private Integer maxLength;
    private List<FactDto> expectedValues;  // ENUM-like list
    private Boolean aggregateCheck;        // if this column is used in aggregation

    private Double minValue;
    private Double maxValue;
}


