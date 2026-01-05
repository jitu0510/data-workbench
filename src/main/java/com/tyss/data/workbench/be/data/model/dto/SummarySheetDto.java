package com.tyss.data.workbench.be.data.model.dto;

import lombok.Builder;
import lombok.Data;
import org.apache.poi.ss.usermodel.Sheet;

@Data
@Builder
public class SummarySheetDto {

    Sheet sheet;
    String sourceSchema;
    String targetSchema;
    String sourceTable;
    String targetTable;
    Long sourceCount;
    Long targetCount;
    Boolean schemasMatch;
    Long machingInSource;
    Long machingInTarget;
    Long sourceDuplicateCount;
    Long targetDuplicateCount;
    Long mismatchedDataCount;
}
