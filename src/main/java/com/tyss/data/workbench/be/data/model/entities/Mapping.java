package com.tyss.data.workbench.be.data.model.entities;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class Mapping {

    private String sourceColumnName;
    private String targetColumnName;
    private boolean primaryKey;

    public Mapping(String sourceColumn, String targetColumn) {
        this.sourceColumnName = sourceColumn;
        this.targetColumnName = targetColumn;
    }


}
