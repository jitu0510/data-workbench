package com.tyss.data.workbench.be.service;

import com.tyss.data.workbench.be.acoe.entity.RelationshipNode;
import com.tyss.data.workbench.be.data.model.dto.SummarySheetDto;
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

    void createRelationshipSheet(Sheet sheet, RelationshipNode root);

    void createStatisticsSheet(
            Sheet sheet,
            Map<String, Map<String, Object>> statisticsResults,
            List<String> requiredColumns
    );

    void createDataMismatchSheet(Sheet sheet, Dataset<Row> data, Dataset<Row> sourceData, int columnCount, String targetPrimaryKey);

    void createSummarySheet(Sheet summarySheet, String sourceSchema, String targetSchema, String tableSchema, String tableName, boolean b);

    void createMetaDataSheet(Sheet sheet, List<Map<String, Object>> results,List<String> requiredColumns);

    void createAggregateResultsSheet(Sheet sheet, Map<String, Map<String, Object>> aggregateResults, Map<String, Boolean> checks,List<String> requiredColumns );
}
