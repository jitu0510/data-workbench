package com.tyss.data.workbench.be.acoe.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ForeignKeyMetadata {

    private String constraintName;          // CONSTRAINT_NAME
    private String tableName;               // TABLE_NAME (child table)
    private String columnName;              // COLUMN_NAME (child column)
    private String referencedTableName;     // REFERENCED_TABLE_NAME (parent table)
    private String referencedColumnName;    // REFERENCED_COLUMN_NAME (parent column)
}
