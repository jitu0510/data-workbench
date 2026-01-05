package com.tyss.data.workbench.be.data.model.dto;

import lombok.Data;

@Data
public class FactDto {

    private String columnName;
    private String expectedColumnName;
    private String expectedDataType;
    private Integer expectedSize;
    private Object expectedFormat;
}
