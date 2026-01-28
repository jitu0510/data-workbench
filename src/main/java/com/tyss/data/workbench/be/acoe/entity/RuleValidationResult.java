package com.tyss.data.workbench.be.acoe.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class RuleValidationResult {
    private String columnName;
    private boolean valid;
    private List<String> errors;
    private Object value;
}

