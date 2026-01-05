package com.tyss.data.workbench.be.service.impl;


import com.fasterxml.jackson.databind.ObjectMapper;
import com.tyss.data.workbench.be.dao.ResultDao;
import com.tyss.data.workbench.be.data.model.dto.FactDto;
import com.tyss.data.workbench.be.data.model.entities.DataConnection;
import com.tyss.data.workbench.be.data.model.entities.DataQuality;
import com.tyss.data.workbench.be.data.model.entities.MetaDataComparisionResult;
import com.tyss.data.workbench.be.data.model.entities.Result;
import com.tyss.data.workbench.be.service.AmazonClientService;
import com.tyss.data.workbench.be.service.CellFormatingService;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.apache.spark.sql.Dataset;
import org.apache.spark.sql.Row;
import org.apache.spark.sql.SparkSession;
import org.springframework.stereotype.Service;

import java.io.FileOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DataQualityService {

    private final ObjectMapper objectMapper;
    private final MetaDataRetrieverService dataRetrieverService;
    private final SparkSession sparkSession;
    private final CellFormatingService cellFormatingService;
    private final AmazonClientService amazonClient;
    private final ResultDao resultDao;

    public Result checkQualityOfData(Map<String, Object> parameters, DataQuality dataQuality) {

        long startTime = System.currentTimeMillis();
        Map<String, Object> sourceConnectionMap = (Map<String, Object>) parameters.get("sourceConnection");
        DataConnection sourceConnection = objectMapper.convertValue(sourceConnectionMap, DataConnection.class);

        String tableSchema = (String) parameters.get("sourceSchema");
        String tableName = (String) parameters.get("sourceTable");
        Map<String,Boolean> aggregate=dataQuality.getAggregate();
        List<MetaDataComparisionResult> metaDataComparisionResults = null;
        Map<String, Object> dataQualityAggregateResult=null;

        List<Map<String, Object>> sourceTableMetaData = dataRetrieverService.getTableMetadata(tableName, sourceConnection);
        List<FactDto> expectedValue = dataQuality.getExpectedValue();

        if (Objects.nonNull(expectedValue) && !expectedValue.isEmpty()) {
            metaDataComparisionResults = compareSourceWithExpectedFacts(sourceTableMetaData, expectedValue);
        }

        dataQualityAggregateResult = this.getDataQualityAggregate(tableSchema+"."+tableName, sourceConnection, aggregate, dataQuality.getColumnNames());

//        Object primaryResult=checkPrimaryKeyConstraints(tableName,sourceConnection,dataQuality.getColumnNames());
        long endTime = System.currentTimeMillis();

        Result result = new Result();
        Map<String, Object> resultMap = new LinkedHashMap<>();
        resultMap.put("Meta Data Comparision Result", metaDataComparisionResults);
        resultMap.put("Aggregate Result", dataQualityAggregateResult);
//        resultMap.put("Primary Key Result",primaryResult);
        result.setResults(resultMap);
        result.setExecutionDuration(endTime-startTime);

        if (Objects.nonNull(metaDataComparisionResults)) {
            for (MetaDataComparisionResult metaDataComparisionResult : metaDataComparisionResults) {
                if (metaDataComparisionResult.getResult().equalsIgnoreCase("Fail")) {
                    result.setStatus("Fail");
                    break;
                } else {
                    result.setStatus("Pass");
                }
            }
        } else {
            result.setStatus("Pass");
        }


        try (Workbook workbook = new SXSSFWorkbook()) {
            cellFormatingService.initializeCellStyles(workbook);

//            // Create Summary Sheet
//            Sheet summarySheet = workbook.createSheet("Summary");
//            cellFormatingService.createSummarySheet(summarySheet, tableSchema, tableName, true);

            // Create Meta Data Comparison Sheet
            Sheet metaDataSheet = workbook.createSheet("Meta Data Comparison");
            cellFormatingService.createMetaDataSheet(metaDataSheet, metaDataComparisionResults);

            // Create Aggregate Results Sheet
//            if (dataQualityAggregateResult != null) {
//                Sheet aggregateSheet = workbook.createSheet("Aggregate Results");
//                cellFormatingService.createAggregateResultsSheet(aggregateSheet, dataQualityAggregateResult, aggregate);
//            }

            Sheet aggregateSheet = workbook.createSheet("Data Profiling");
            cellFormatingService.createAggregateResultsSheet(aggregateSheet, dataQualityAggregateResult, aggregate);

//            String fileName = amazonClient.uploadWorkbookToS3(workbook);
//            result.setResultFileName(fileName);

            String fileName = "data_reconciliation_report_" + UUID.randomUUID() + ".xlsx";

            try (FileOutputStream fileOut = new FileOutputStream("C:/Data_workbench_results/" + fileName)) {
                workbook.write(fileOut);
                result.setResultFileName("C:/Data_workbench_results/" + fileName);
            } catch (IOException e) {
                System.out.println(e.getMessage());
                // Handle exceptions if necessary
            } finally {
                try {
                    workbook.close(); // Ensure the workbook is closed to prevent resource leaks
                } catch (IOException e) {
                    System.out.println(e.getMessage());
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
            throw new IllegalArgumentException("Something went wrong while saving file in S3 or creating workbook");
        }

        return result;
    }

    public List<MetaDataComparisionResult>  compareSourceWithExpectedFacts(List<Map<String, Object>> sourceTableMetaData, List<FactDto> expectedFacts) {
        List<MetaDataComparisionResult> comparisonResults = new ArrayList<>();
        // Convert source metadata into a map for quick lookup
        Map<String, Map<String, Object>> sourceMetaDataMap = sourceTableMetaData.stream()
                .collect(Collectors.toMap(
                        columnMetadata -> ((String) columnMetadata.get("column_name")).toLowerCase(),
                        columnMetadata -> columnMetadata
                ));

        for (FactDto expectedFact : expectedFacts) {
            String actualColumnName = expectedFact.getColumnName().toLowerCase();
            String expectedDataType = expectedFact.getExpectedDataType().toLowerCase();
            Number expectedSize = expectedFact.getExpectedSize() != null ? expectedFact.getExpectedSize() : 0;


            Map<String, Object> sourceColumnMetadata = sourceMetaDataMap.get(actualColumnName);
            String actualDataType = ((String) sourceColumnMetadata.get("data_type")).toLowerCase();
//                int actualColumnSize = sourceColumnMetadata.get("character_maximum_length") != null ?
//                        (int) sourceColumnMetadata.get("character_maximum_length") :
//                        (sourceColumnMetadata.get("numeric_precision") != null ? (int) sourceColumnMetadata.get("numeric_precision") : 0);

            Number actualColumnSize = sourceColumnMetadata.get("character_maximum_length") != null ?
                    (Number) sourceColumnMetadata.get("character_maximum_length") :
                    (sourceColumnMetadata.get("numeric_precision") != null ? (Number) sourceColumnMetadata.get("numeric_precision") : 0);

            String result = "Pass";
            boolean isColumnMismatched = !actualColumnName.equalsIgnoreCase(expectedFact.getExpectedColumnName());
            boolean isDataTypeMismatched = !expectedDataType.equalsIgnoreCase(actualDataType);
            int val = new BigDecimal(expectedSize.toString()).compareTo(new BigDecimal(actualColumnSize.toString()));
            boolean isColumnSizeMismatched =val!=0;  //expectedSize.longValue()!=actualColumnSize.longValue();

            if (isColumnMismatched || isDataTypeMismatched || isColumnSizeMismatched) {
                result = "Fail";
            }

            comparisonResults.add(new MetaDataComparisionResult(
                    expectedFact.getExpectedColumnName() != null ? expectedFact.getExpectedColumnName() : actualColumnName,
                    actualColumnName,
                    isColumnMismatched,
                    expectedDataType,
                    actualDataType,
                    isDataTypeMismatched,
                    expectedSize,
                    actualColumnSize,
                    isColumnSizeMismatched,
                    result
            ));
        }

        return comparisonResults;
    }

    public Map<String, Object> getDataQualityAggregate(String tableName, DataConnection connection, Map<String, Boolean> checks, List<String> columnNames){

        if(checks == null || checks.isEmpty()){
            Map<String, Object> aggregatedResults = new LinkedHashMap<>();
            aggregatedResults.put("Message", "No data profiling test results found");
            return aggregatedResults;
        }
        Dataset<Row> dataFrameReader = sparkSession.read()
                .format("jdbc")
                .option("url", connection.getUrl())
                .option("dbtable", tableName)
                .option("user", connection.getUsername())
                .option("password", connection.getPassword())
                .load()
                .cache();

        Map<String, Object> aggregatedResults = new LinkedHashMap<>();

        for (String columnName : columnNames) {
            Map<String, Object> columnAggregates = new LinkedHashMap<>();

            if (Boolean.TRUE.equals(checks.getOrDefault("Not Null", false))) {
                long notNullCount = dataFrameReader.filter(dataFrameReader.col(columnName).isNotNull()).count();
                columnAggregates.put("Not Null Count", notNullCount);
            }
            if (Boolean.TRUE.equals(checks.getOrDefault("Row Count", false))) {
                long rowCount = dataFrameReader.count();
                columnAggregates.put("Row Count", rowCount);
            }
            if (Boolean.TRUE.equals(checks.getOrDefault("Null Count", false))) {
                long nullCount = dataFrameReader.filter(dataFrameReader.col(columnName).isNull()).count();
                columnAggregates.put("Null Count", nullCount);
            }
            if (Boolean.TRUE.equals(checks.getOrDefault("Distinct Count", false))) {
                long distinctCount = dataFrameReader.select(columnName).distinct().count();
                columnAggregates.put("Distinct Count", distinctCount);
            }
            if (Boolean.TRUE.equals(checks.getOrDefault("Min Value", false))) {
                Row minValue = dataFrameReader.agg(org.apache.spark.sql.functions.min(dataFrameReader.col(columnName))).first();
                columnAggregates.put("Min Value", minValue.get(0));
            }
            if (Boolean.TRUE.equals(checks.getOrDefault("Max Value", false))) {
                Row maxValue = dataFrameReader.agg(org.apache.spark.sql.functions.max(dataFrameReader.col(columnName))).first();
                columnAggregates.put("Max Value", maxValue.get(0));
            }

            aggregatedResults.put(columnName, columnAggregates);
        }
        dataFrameReader.unpersist();
        return aggregatedResults;
    }

    public void checkQualityOfData(Map<String, Object> parameters, DataQuality dataQuality, Result result) {
        long startTime = System.currentTimeMillis();
        Map<String, Object> sourceConnectionMap = (Map<String, Object>) parameters.get("sourceConnection");
        DataConnection sourceConnection = objectMapper.convertValue(sourceConnectionMap, DataConnection.class);

        String tableSchema = (String) parameters.get("sourceSchema");
        String tableName = (String) parameters.get("sourceTable");
        Map<String,Boolean> aggregate = dataQuality.getAggregate();
        List<MetaDataComparisionResult> metaDataComparisionResults = null;
        Map<String, Object> dataQualityAggregateResult = null;

        List<Map<String, Object>> sourceTableMetaData = dataRetrieverService.getTableMetadata(tableName, sourceConnection);
        List<FactDto> expectedValue = dataQuality.getExpectedValue();

        if (Objects.nonNull(expectedValue) && !expectedValue.isEmpty()) {
            metaDataComparisionResults = compareSourceWithExpectedFacts(sourceTableMetaData, expectedValue);
        }

        dataQualityAggregateResult = this.getDataQualityAggregate(tableSchema+"."+tableName, sourceConnection, aggregate, dataQuality.getColumnNames());

//        Object primaryResult=checkPrimaryKeyConstraints(tableName,sourceConnection,dataQuality.getColumnNames());
        long endTime = System.currentTimeMillis();

//        Result result = new Result();
        Map<String, Object> resultMap = new LinkedHashMap<>();
        resultMap.put("Meta Data Comparision Result", metaDataComparisionResults);
        resultMap.put("Aggregate Result", dataQualityAggregateResult);
        result.setExecutionStatus("Completed");
//        resultMap.put("Primary Key Result",primaryResult);
        result.setResults(resultMap);
        result.setExecutionDuration(endTime-startTime);
        try (Workbook workbook = new SXSSFWorkbook()) {
            cellFormatingService.initializeCellStyles(workbook);

//            // Create Summary Sheet
//            Sheet summarySheet = workbook.createSheet("Summary");
//            cellFormatingService.createSummarySheet(summarySheet, tableSchema, tableName, true);

            // Create Meta Data Comparison Sheet
            Sheet metaDataSheet = workbook.createSheet("Meta Data Comparison");
            cellFormatingService.createMetaDataSheet(metaDataSheet, metaDataComparisionResults);

            // Create Aggregate Results Sheet
//            if (dataQualityAggregateResult != null) {
//                Sheet aggregateSheet = workbook.createSheet("Aggregate Results");
//                cellFormatingService.createAggregateResultsSheet(aggregateSheet, dataQualityAggregateResult, aggregate);
//            }

            Sheet aggregateSheet = workbook.createSheet("Data Profiling");
            cellFormatingService.createAggregateResultsSheet(aggregateSheet, dataQualityAggregateResult, aggregate);

//            String fileName = amazonClient.uploadWorkbookToS3(workbook);
//            result.setResultFileName(fileName);

            String fileName = "data_reconciliation_report_" + UUID.randomUUID() + ".xlsx";

            try (FileOutputStream fileOut = new FileOutputStream("C:/Data_workbench_results/" + fileName)) {
                workbook.write(fileOut);
                result.setResultFileName("C:/Data_workbench_results/" + fileName);
            } catch (IOException e) {
                System.out.println(e.getMessage());
                // Handle exceptions if necessary
            } finally {
                try {
                    workbook.close(); // Ensure the workbook is closed to prevent resource leaks
                } catch (IOException e) {
                    System.out.println(e.getMessage());
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
            throw new IllegalArgumentException("Something went wrong while saving file in S3 or creating workbook");
        }
        resultDao.saveResult(result);
    }
}
