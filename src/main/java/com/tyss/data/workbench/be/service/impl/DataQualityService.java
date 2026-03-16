package com.tyss.data.workbench.be.service.impl;


import com.fasterxml.jackson.databind.ObjectMapper;
import com.tyss.data.workbench.be.acoe.*;
import com.tyss.data.workbench.be.acoe.entity.*;
import com.tyss.data.workbench.be.dao.ResultDao;
import com.tyss.data.workbench.be.data.model.dto.FactDto;
import com.tyss.data.workbench.be.data.model.entities.*;
import com.tyss.data.workbench.be.service.AmazonClientService;
import com.tyss.data.workbench.be.service.CellFormatingService;
import com.tyss.data.workbench.be.service.DynamicDataSourceService;
import com.tyss.data.workbench.be.service.JDBCService;
import com.tyss.data.workbench.be.utils.CommonUtils;
import com.tyss.data.workbench.be.utils.Constants;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.apache.spark.sql.*;
import org.apache.spark.sql.types.StructField;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Service
@RequiredArgsConstructor
public class DataQualityService {

    private final ObjectMapper objectMapper;
    private final MetaDataRetrieverService dataRetrieverService;
    private final SparkSession sparkSession;
    private final CellFormatingService cellFormatingService;
    private final AmazonClientService amazonClient;
    private final ResultDao resultDao;

    @Autowired
    private DataProfilingEngine dataProfilingEngine;

    @Autowired
    private JDBCService jdbcService;

    @Autowired
    private DynamicDataSourceService dynamicDataSourceService;

    @Autowired
    private FullMetaDataRetrieverService fullMetaDataRetrieverService;

    @Autowired
    private UnifiedStatisticalProfilerService unifiedStatisticalProfilerService;

    @Autowired
    private RelationshipFinder relationshipFinder;

    @Autowired
    private CsvReportWriter csvReportWriter;

    public Result checkQualityOfData(Map<String, Object> parameters,
                                     DataQuality dataQuality,
                                     String executionId,
                                     Project project,
                                     User user) throws Exception {

        long st = System.currentTimeMillis();
        long startTime = System.currentTimeMillis();

        // -------------------- INPUT PROCESSING --------------------
        Map<String, Object> sourceConnectionMap = (Map<String, Object>) parameters.get("sourceConnection");
        System.out.println("SourceConnectionMap: "+sourceConnectionMap);
        DataConnection sourceConnection = objectMapper.convertValue(sourceConnectionMap, DataConnection.class);

        System.out.println(parameters);
        String tableSchema = (String) parameters.get("sourceSchema");
        String tableName = (String) parameters.get("sourceTable");
        Map<String, Boolean> checks = new HashMap<>();
        checks = new HashMap<>();
        checks.put("Null Count", true);
        checks.put("Distinct Count", true);
        checks.put("Min Value", true);
        checks.put("Max Value", true);
        checks.put("Min String Length", true);
        checks.put("Max String Length", true);
        dataQuality.setAggregate(checks);

        Map<String, Boolean> aggregate = dataQuality.getAggregate();
        List<MetaDataComparisionResult> metaDataComparisionResults = null;

        List<Map<String, Object>> sourceTableMetaData =
                fullMetaDataRetrieverService.getFullTableMetadata(tableSchema, tableName, sourceConnection);
        System.out.println("Columns: "+sourceTableMetaData);
        List<String> columns = new ArrayList<>();
        Map<String, String> colTypeMap = new HashMap<>();

        for(Map<String, Object> metaData: sourceTableMetaData){
            columns.add((String) metaData.get("column_name"));
            colTypeMap.put(
                    metaData.get("column_name").toString().toLowerCase(),
                    metaData.get("data_type").toString().toLowerCase()
            );
        }
        System.out.println(columns);

        List<FactDto> expectedValue = dataQuality.getExpectedValue();

        if (Objects.nonNull(expectedValue) && !expectedValue.isEmpty()) {
            metaDataComparisionResults = compareSourceWithExpectedFacts(sourceTableMetaData, expectedValue);
        }

        // Statistics
        Map<String, Map<String, Object>> staticsData =
                unifiedStatisticalProfilerService.computeStatistics(tableName, sourceTableMetaData, sourceConnection);

        // Relationship
        RelationshipNode relationship =
                relationshipFinder.getHierarchy(tableName, tableSchema, sourceConnection);

        // -------------------- RULE VALIDATION --------------------
        dynamicDataSourceService.createDataSource(sourceConnection);
        DataSource ds = jdbcService.createDataSource(sourceConnection);

        String primaryKeyColumn = jdbcService.getPrimaryKeys(ds, (String) sourceConnectionMap.get("databaseName"), tableName).get(0);
        List<Map<String, Object>> rows = jdbcService.fetchRows(ds, tableName, primaryKeyColumn);

        Map<String, ColumnQualityRule> rules = dataQuality.getRules();
        DataQualityRuleValidator validator = new DataQualityRuleValidator();

        List<DqCsvReportRow> csvRows = new ArrayList<>();

        if (rules != null && !rules.isEmpty()) {
            for (Map<String, Object> row : rows) {

                Object pkValue = row.get(primaryKeyColumn);

                for (String col : rules.keySet()) {
                    ColumnQualityRule rule = rules.get(col);
                    if (rule != null) {
                        Object value = row.get(col);
                        RuleValidationResult r = validator.validate(col, value, rule);

                        csvRows.add(
                                DqCsvReportRow.builder()
                                        .primaryKey(pkValue)
                                        .columnName(col)
                                        .value(value)
                                        .valid(r.isValid())
                                        .errors(r.getErrors())
                                        .build()
                        );
                    }
                }
            }
        }

        // -------------------- TEMP DIRECTORY CREATION --------------------
       // Path tempDir = Files.createTempDirectory("temp_quality_report_"+UUID.randomUUID().toString());
        Path tempDir = CommonUtils.createTempDir("temp_quality_report_"+UUID.randomUUID().toString());

        Path reportFolder = tempDir.resolve("reports");
        Files.createDirectories(reportFolder);

        // -------------------- GENERATE CSV REPORTS --------------------
        csvReportWriter.generateDqReport(csvRows, reportFolder);

        // -------------------- AGGREGATE RESULT --------------------
        Map<String, Map<String, Object>> dataQualityAggregateResult =
                dataProfilingEngine.getDataQualityAggregate(tableName, sourceConnection, aggregate, columns, colTypeMap);

        long endTime = System.currentTimeMillis();

        Result result = new Result();
        Map<String, Object> resultMap = new LinkedHashMap<>();
        resultMap.put("Meta Data Comparison Result", metaDataComparisionResults);
        resultMap.put("Aggregate Result", dataQualityAggregateResult);
        result.setResults(resultMap);
        result.setExecutionDuration(endTime - startTime);
        // Status Decision
        result.setStatus(Constants.PASSED);
        if (metaDataComparisionResults != null) {
            for (MetaDataComparisionResult r : metaDataComparisionResults) {
                if (Constants.FAILED.equalsIgnoreCase(r.getResult())) {
                    result.setStatus(Constants.FAILED);
                    break;
                }
            }
        }

        // -------------------- GENERATE EXCEL INSIDE TEMP FOLDER --------------------
        String excelName = "data_quality_report_" + UUID.randomUUID() + ".xlsx";
        Path excelPath = reportFolder.resolve(excelName);

        try (Workbook workbook = new SXSSFWorkbook();
             FileOutputStream fileOut = new FileOutputStream(excelPath.toFile())) {

            cellFormatingService.initializeCellStyles(workbook);

            if(Objects.nonNull(dataQuality.getMetaData())) {
                Sheet metaDataSheet = workbook.createSheet("Meta Data");
                cellFormatingService.createMetaDataSheet(metaDataSheet, sourceTableMetaData,dataQuality.getMetaData().getColumnNames());
            }

            if(Objects.nonNull(dataQuality.getStatics())) {
                Sheet staticsDataSheet = workbook.createSheet("Statics");
                cellFormatingService.createStatisticsSheet(staticsDataSheet, staticsData, dataQuality.getStatics().getColumnNames());
            }

            if(Objects.nonNull(dataQuality.getRelationship()) && dataQuality.getRelationship() ) {
                Sheet relationshipDataSheet = workbook.createSheet("Relationship");
                cellFormatingService.createRelationshipSheet(relationshipDataSheet, relationship);
            }
            //Thread.sleep(60000);

            if(Objects.nonNull(dataQuality.getDataProfile())) {
                Sheet aggregateSheet = workbook.createSheet("Data Profiling");
                cellFormatingService.createAggregateResultsSheet(aggregateSheet, dataQualityAggregateResult, aggregate, dataQuality.getDataProfile().getColumnNames());
            }

            workbook.write(fileOut);
        }

        // -------------------- ZIP THE REPORT FOLDER --------------------
        Path zipPath = Files.createTempFile("dq_report_zip_", ".zip");

        try (ZipOutputStream zs = new ZipOutputStream(Files.newOutputStream(zipPath))) {
            Files.walk(reportFolder)
                    .filter(path -> !Files.isDirectory(path))
                    .forEach(path -> {
                        ZipEntry entry = new ZipEntry(reportFolder.relativize(path).toString());
                        try {
                            zs.putNextEntry(entry);
                            Files.copy(path, zs);
                            zs.closeEntry();
                        } catch (IOException ex) {
                            throw new RuntimeException(ex);
                        }
                    });
        }

        // -------------------- UPLOAD ZIP TO S3 --------------------
        String reportName = "dq_report_" + System.currentTimeMillis();
        String s3Key = amazonClient.uploadZipToS3(
                zipPath,
                project.getProjectId(),
                executionId,
                reportName
        );


        result.setResultFileName(s3Key);


        // -------------------- CLEANUP TEMP FOLDER + ZIP --------------------
        try {
            Files.walk(tempDir).sorted(Comparator.reverseOrder())
                    .map(Path::toFile).forEach(File::delete);

            Files.deleteIfExists(zipPath);
        } catch (Exception ignore) {}

        // -------------------- SAVE DB RESULT --------------------
        if (Objects.nonNull(executionId)) {
            Result dbResult = resultDao.findExecutionResultById(executionId);

            dbResult.setProjectName(project.getProjectName());
            dbResult.setResultFileName(s3Key);
            dbResult.setReportPath(s3Key);
            dbResult.setExecutionStatus("Completed");
            dbResult.setStatus(result.getStatus());
            dbResult.setLastUpdatedOn(CommonUtils.getCurrentTime());
            dbResult.setExecutionDuration(System.currentTimeMillis() - st);

            resultDao.saveResult(dbResult);
            return dbResult;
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

            String result = Constants.PASSED;
            boolean isColumnMismatched = !actualColumnName.equalsIgnoreCase(expectedFact.getExpectedColumnName());
            boolean isDataTypeMismatched = !expectedDataType.equalsIgnoreCase(actualDataType);
            int val = new BigDecimal(expectedSize.toString()).compareTo(new BigDecimal(actualColumnSize.toString()));
            boolean isColumnSizeMismatched =val!=0;  //expectedSize.longValue()!=actualColumnSize.longValue();

            if (isColumnMismatched || isDataTypeMismatched || isColumnSizeMismatched) {
                result = Constants.FAILED;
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

    public Map<String, Object> getDataQualityAggregate(
            String tableName,
            DataConnection connection,
            Map<String, Boolean> checks,
            List<String> columnNames) {

        if (checks == null || checks.isEmpty()) {
            Map<String, Object> res = new LinkedHashMap<>();
            res.put("Message", "No data profiling test results found");
            return res;
        }

        Dataset<Row> df = sparkSession.read()
                .format("jdbc")
                .option("url", connection.getUrl())
                .option("dbtable", tableName)
                .option("user", connection.getUsername())
                .option("password", connection.getPassword())
                .load()
                .cache();

        Map<String, Object> result = new LinkedHashMap<>();

        // ---------------------------------------
        // Row Count (only once)
        // ---------------------------------------
        Long rowCount = null;
        if (checks.getOrDefault("Row Count", false)) {
            rowCount = df.count();
        }

        // ---------------------------------------
        // NULL / NOT NULL counts (single job)
        // ---------------------------------------
        Dataset<Row> nullStats = null;
        if (checks.getOrDefault("Null Count", false)
                || checks.getOrDefault("Not Null", false)) {

            List<String> expressions = new ArrayList<>();

            for (String c : columnNames) {
                if (checks.getOrDefault("Null Count", false)) {
                    expressions.add(
                            "sum(case when " + c + " is null then 1 else 0 end) as " + c + "_null"
                    );
                }
                if (checks.getOrDefault("Not Null", false)) {
                    expressions.add(
                            "sum(case when " + c + " is not null then 1 else 0 end) as " + c + "_notnull"
                    );
                }
            }

            nullStats = df.selectExpr(expressions.toArray(new String[0]));
        }

        // ---------------------------------------
        // Distinct count (single job)
        // ---------------------------------------
        Dataset<Row> distinctStats = null;
        if (checks.getOrDefault("Distinct Count", false)) {

            List<Column> aggCols = new ArrayList<>();
            for (String c : columnNames) {
                aggCols.add(functions.countDistinct(df.col(c)).alias(c + "_distinct"));
            }

            distinctStats = df.agg(
                    aggCols.get(0),
                    aggCols.subList(1, aggCols.size()).toArray(new Column[0])
            );
        }

        // ---------------------------------------
        // Min / Max values (single job)
        // ---------------------------------------
        Dataset<Row> minMaxStats = null;
        if (checks.getOrDefault("Min Value", false)
                || checks.getOrDefault("Max Value", false)) {

            List<Column> aggCols = new ArrayList<>();

            for (String c : columnNames) {
                if (checks.getOrDefault("Min Value", false)) {
                    aggCols.add(functions.min(c).alias(c + "_min"));
                }
                if (checks.getOrDefault("Max Value", false)) {
                    aggCols.add(functions.max(c).alias(c + "_max"));
                }
            }

            minMaxStats = df.agg(
                    aggCols.get(0),
                    aggCols.subList(1, aggCols.size()).toArray(new Column[0])
            );
        }

        // ---------------------------------------
        // MIN / MAX STRING LENGTH (single job)
        // ---------------------------------------
        Dataset<Row> lengthStats = null;
        if (checks.getOrDefault("Min String Length", false)
                || checks.getOrDefault("Max String Length", false)) {

            List<Column> lenCols = new ArrayList<>();

            for (String c : columnNames) {
                if (checks.getOrDefault("Min String Length", false)) {
                    lenCols.add(functions.min(functions.length(df.col(c))).alias(c + "_minlen"));
                }
                if (checks.getOrDefault("Max String Length", false)) {
                    lenCols.add(functions.max(functions.length(df.col(c))).alias(c + "_maxlen"));
                }
            }

            lengthStats = df.agg(
                    lenCols.get(0),
                    lenCols.subList(1, lenCols.size()).toArray(new Column[0])
            );
        }

        // ---------------------------------------
        // Extract Spark rows once
        // ---------------------------------------
        Row nullRow = nullStats != null ? nullStats.first() : null;
        Row distRow = distinctStats != null ? distinctStats.first() : null;
        Row mmRow   = minMaxStats != null ? minMaxStats.first() : null;
        Row lenRow  = lengthStats != null ? lengthStats.first() : null;

        // ---------------------------------------
        // Build final result column-by-column
        // ---------------------------------------
        for (String c : columnNames) {

            Map<String, Object> stats = new LinkedHashMap<>();

            // DATA TYPE
            StructField field = df.schema().apply(c);
            stats.put("Data Type", field.dataType().typeName());

            // ROW COUNT
            if (rowCount != null)
                stats.put("Row Count", rowCount);

            // NULL / NOT NULL
            if (nullRow != null) {
                if (checks.getOrDefault("Null Count", false))
                    stats.put("Null Count", nullRow.getAs(c + "_null"));
                if (checks.getOrDefault("Not Null", false))
                    stats.put("Not Null Count", nullRow.getAs(c + "_notnull"));
            }

            // DISTINCT
            if (distRow != null)
                stats.put("Distinct Count", distRow.getAs(c + "_distinct"));

            // MIN / MAX values
            if (mmRow != null) {
                if (checks.getOrDefault("Min Value", false))
                    stats.put("Min Value", mmRow.getAs(c + "_min"));
                if (checks.getOrDefault("Max Value", false))
                    stats.put("Max Value", mmRow.getAs(c + "_max"));
            }

            // MIN / MAX STRING LENGTH
            if (lenRow != null) {
                if (checks.getOrDefault("Min String Length", false))
                    stats.put("Min String Length", lenRow.getAs(c + "_minlen"));

                if (checks.getOrDefault("Max String Length", false))
                    stats.put("Max String Length", lenRow.getAs(c + "_maxlen"));
            }

            result.put(c, stats);
        }

        df.unpersist();
        return result;
    }



    public void checkQualityOfData(Map<String, Object> parameters, DataQuality dataQuality, Result result) {
        long startTime = System.currentTimeMillis();
        Map<String, Object> sourceConnectionMap = (Map<String, Object>) parameters.get("sourceConnection");
        DataConnection sourceConnection = objectMapper.convertValue(sourceConnectionMap, DataConnection.class);

        String tableSchema = (String) parameters.get("sourceSchema");
        String tableName = (String) parameters.get("sourceTable");
        Map<String,Boolean> checks = dataQuality.getAggregate();
        checks = new HashMap<>();
        checks.put("Null Count", true);
        checks.put("Distinct Count", true);
        checks.put("Min Value", true);
        checks.put("Max Value", true);
        checks.put("Min String Length", true);
        checks.put("Max String Length", true);
        List<MetaDataComparisionResult> metaDataComparisionResults = null;
        Map<String, Object> dataQualityAggregateResult = null;

        List<Map<String, Object>> sourceTableMetaData = dataRetrieverService.getTableMetadata(tableSchema,tableName, sourceConnection);
        System.out.println("SourceTableMetaData: "+sourceTableMetaData);
        List<FactDto> expectedValue = dataQuality.getExpectedValue();

        if (Objects.nonNull(expectedValue) && !expectedValue.isEmpty()) {
            metaDataComparisionResults = compareSourceWithExpectedFacts(sourceTableMetaData, expectedValue);
        }

        dataQualityAggregateResult = this.getDataQualityAggregate(tableSchema+"."+tableName, sourceConnection, checks, dataQuality.getColumnNames());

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
            cellFormatingService.createMetaDataSheet(metaDataSheet, sourceTableMetaData, dataQuality.getMetaData().getColumnNames());

            // Create Aggregate Results Sheet
//            if (dataQualityAggregateResult != null) {
//                Sheet aggregateSheet = workbook.createSheet("Aggregate Results");
//                cellFormatingService.createAggregateResultsSheet(aggregateSheet, dataQualityAggregateResult, aggregate);
//            }

            Sheet aggregateSheet = workbook.createSheet("Data Profiling");
          //  cellFormatingService.createAggregateResultsSheet(aggregateSheet, dataQualityAggregateResult, aggregate);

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
