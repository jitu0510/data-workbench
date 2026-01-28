package com.tyss.data.workbench.be.acoe.entity;


import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class ColumnMeta {
    public String tableName;
    public String columnName;
    public String dataType;
}

