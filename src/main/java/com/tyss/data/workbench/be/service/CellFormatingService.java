package com.tyss.data.workbench.be.service;

import com.tyss.data.workbench.be.data.model.dto.SummarySheetDto;
import com.tyss.data.workbench.be.data.model.entities.MetaDataComparisionResult;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.spark.sql.Dataset;
import org.apache.spark.sql.Row;

import java.util.List;
import java.util.Map;

public interface CellFormatingService {
    void initializeCellStyles(Workbook workbook);

    void createSummarySheet(Sheet sheet, String sourceSchema, String targetSchema, String sourceTable, String targetTable, long sourceCount, long targetCount, boolean schemasMatch);
    void createSummarySheet(SummarySheetDto summarySheetDto);

    void createDataSheet(Sheet sheet, Dataset<Row> data);

    void createDataMismatchSheet(Sheet sheet, Dataset<Row> data, Dataset<Row> sourceData, int columnCount, String targetPrimaryKey);

    void createSummarySheet(Sheet summarySheet, String sourceSchema, String targetSchema, String tableSchema, String tableName, boolean b);

    void createMetaDataSheet(Sheet sheet, List<MetaDataComparisionResult> results);

    void createAggregateResultsSheet(Sheet sheet, Map<String, Object> aggregateResults, Map<String, Boolean> checks);
}
