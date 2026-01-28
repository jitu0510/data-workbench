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
public class DqCsvReportRow {
    private Object primaryKey;      // <-- instead of row index
    private String columnName;
    private Object value;
    private boolean valid;
    private List<String> errors;
}

