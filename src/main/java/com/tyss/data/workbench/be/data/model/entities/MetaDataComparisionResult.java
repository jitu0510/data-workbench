package com.tyss.data.workbench.be.data.model.entities;


import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class MetaDataComparisionResult {

    private String expectedColumnName;
    private String actualColumnName;
    private boolean isColumnMismatched;
    private String expectedDataType;
    private String actualDataType;
    private boolean isDataTypeMismatched;
//    private int expectedColumnSize;
//    private int actualColumnSize;
    private Number expectedColumnSize;
    private Number actualColumnSize;
    private boolean isColumnSizeMismatched;
    private String result;
}
