package com.tyss.data.workbench.be.acoe.entity;


import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TableRelationship {

    // The table that contains the foreign key
    private String childTable;

    // The table being referenced
    private String parentTable;

    // All columns in child → parent mapping (supports composite FK)
    private List<ColumnMapping> columnMappings;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ColumnMapping {
        private String childColumn;
        private String parentColumn;
        private String constraintName;
    }
}
