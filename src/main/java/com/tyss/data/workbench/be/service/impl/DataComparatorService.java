package com.tyss.data.workbench.be.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tyss.data.workbench.be.dao.ResultDao;
import com.tyss.data.workbench.be.data.model.dto.ResultDto;
import com.tyss.data.workbench.be.data.model.dto.SummarySheetDto;
import com.tyss.data.workbench.be.data.model.entities.*;
import com.tyss.data.workbench.be.service.AmazonClientService;
import com.tyss.data.workbench.be.service.CellFormatingService;
import com.tyss.data.workbench.be.utils.Constants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.io.FileUtils;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.apache.spark.api.java.function.ForeachFunction;
import org.apache.spark.sql.*;
import org.apache.spark.sql.types.*;
import org.apache.spark.storage.StorageLevel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import scala.collection.JavaConverters;
import scala.collection.immutable.Seq;

import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import java.util.stream.Collectors;

import static org.apache.spark.sql.functions.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class DataComparatorService {

    private final SparkSession spark;
    private final CellFormatingService cellFormatingService;
    private final MetaDataRetrieverService schemaRetriever;
    private final AmazonClientService amazonClient;
    private final ResultDao resultDao;
    private final ObjectMapper objectMapper;

    private static final Logger LOGGER = LoggerFactory.getLogger(DataComparatorService.class);

    // ------------------------------------------------------------------------
    // Entry point methods (dataReconcile) - kept as in your original class.
    // ------------------------------------------------------------------------

    public Result dataReconcile(Map<String, Object> parameters, DataComparatorCheck dataComparatorChecks) {
        long startTime = System.currentTimeMillis();
        Result result = new Result();

        Dataset<Row> sourceData = null;
        Dataset<Row> targetData = null;
        Dataset<Row> sourceAligned = null;
        Dataset<Row> targetAligned = null;

        try {
            // Defensive fetch connections
            DataConnection sourceConnection = extractDataConnection(parameters, "sourceConnection");
            DataConnection targetConnection = extractDataConnection(parameters, "targetConnection");

            @SuppressWarnings("unchecked")
            List<String> compareType = (List<String>) parameters.getOrDefault("compareType", Collections.emptyList());

            // Accept queries from parameters or DataComparatorCheck
            String sourceQuery = sanitizeSql((String) parameters.getOrDefault("sourceQuery",
                    dataComparatorChecks == null ? null : dataComparatorChecks.getSourceQuery()));
            String targetQuery = sanitizeSql((String) parameters.getOrDefault("targetQuery",
                    dataComparatorChecks == null ? null : dataComparatorChecks.getTargetQuery()));

            parameters.put("sourceQuery", sourceQuery);
            parameters.put("targetQuery", targetQuery);

            log.info("Starting dataReconcile - queryMode={} sourceQueryPresent={} targetQueryPresent={}",
                    (sourceQuery != null && targetQuery != null),
                    (sourceQuery != null), (targetQuery != null));

            // Setup readers
            DataFrameReader sourceReader = initializeDataFrameReader(spark, sourceConnection);
            DataFrameReader targetReader = initializeDataFrameReader(spark, targetConnection);

            // set dbtable or query depending on mode
            configureDataFrameReaders(sourceReader, targetReader, parameters, dataComparatorChecks);

            // load dataframes once and persist
            sourceData = loadDataFrame(sourceReader).persist(StorageLevel.MEMORY_AND_DISK());
            targetData = loadDataFrame(targetReader).persist(StorageLevel.MEMORY_AND_DISK());

            // get mappings; if null -> auto generate based on dataframes
            List<Mapping> mappings = dataComparatorChecks == null ? null : dataComparatorChecks.getMappingList();

            List<Map<String, Object>> srcMeta;
            List<Map<String, Object>> tgtMeta;
            boolean isQueryRequest = false;

            if (mappings == null || mappings.isEmpty()) {
                mappings = generateMappingsFromSchemas(sourceData.schema(), targetData.schema());
                srcMeta = extractMetadataFromDataFrame(sourceData);
                tgtMeta = extractMetadataFromDataFrame(targetData);
                isQueryRequest = true;
            } else if (Objects.nonNull(mappings) && sourceQuery != null && targetQuery != null) {
                // queries present with mappings - extract metadata from loaded frames
                srcMeta = extractMetadataFromDataFrame(sourceData);
                tgtMeta = extractMetadataFromDataFrame(targetData);
            } else {
                // table mode: get metadata from retriever
                srcMeta = schemaRetriever.getTableMetadata("",(String) parameters.get("sourceTable"), sourceConnection);
                tgtMeta = schemaRetriever.getTableMetadata("",(String) parameters.get("targetTable"), targetConnection);
            }

            // Optional postgresql-only validation preserved
            if (Objects.nonNull(sourceConnection.getDriverClassName())
                    && Objects.nonNull(targetConnection.getDriverClassName())
                    && sourceConnection.getDriverClassName().equals(Constants.POSTGRESQL_DRIVER)
                    && targetConnection.getDriverClassName().equals(Constants.POSTGRESQL_DRIVER)) {
                validateSchemaMatching(srcMeta, tgtMeta, mappings, isQueryRequest);
            }

            // ---- PRIMARY KEYS (composite supported) ----
            List<String> sourcePrimaryKeys = getPrimaryKeyColumns(parameters, "sourcePrimaryKey");
            List<String> targetPrimaryKeys = getPrimaryKeyColumns(parameters, "targetPrimaryKey");

            if (sourcePrimaryKeys.isEmpty() || targetPrimaryKeys.isEmpty()) {
                throw new IllegalArgumentException("Both sourcePrimaryKey and targetPrimaryKey must be provided (can be comma-separated or list) in parameters");
            }

            if (sourcePrimaryKeys.size() != targetPrimaryKeys.size()) {
                throw new IllegalArgumentException("Number of sourcePrimaryKey columns must match targetPrimaryKey columns");
            }

            // Ensure mappings include primary key mappings — if not present, add them
            ensurePrimaryKeyMapping(
                    mappings,
                    sourcePrimaryKeys.stream().map(String::toLowerCase).collect(Collectors.toList()),
                    targetPrimaryKeys.stream().map(String::toLowerCase).collect(Collectors.toList())
            );

            // Make columns unique (duplicate column names from joins, etc.)
            sourceData = ensureUniqueColumnNames(sourceData, "src");
            targetData = ensureUniqueColumnNames(targetData, "tgt");

            // Align once for all comparisons
            // IMPORTANT: alignData should rename PK columns on both sides to the *same* logical names (usually target side)
            sourceAligned = alignData(sourceData, mappings, sourcePrimaryKeys, true)
                    .persist(StorageLevel.MEMORY_AND_DISK());
            targetAligned = alignData(targetData, mappings, targetPrimaryKeys, false)
                    .persist(StorageLevel.MEMORY_AND_DISK());

            // Prepare result holders
            Dataset<Row> missingInTarget = spark.emptyDataFrame();
            Dataset<Row> extraInTarget = spark.emptyDataFrame();
            Dataset<Row> mismatchedData = spark.emptyDataFrame();

            // Build key column arrays for select
            Column[] srcKeyCols = sourcePrimaryKeys.stream()
                    .map(name -> col(name))
                    .toArray(Column[]::new);

            Column[] tgtKeyCols = targetPrimaryKeys.stream()
                    .map(name -> col(name))
                    .toArray(Column[]::new);

            // Only in A not in B
            if (compareType.contains("Only in A not in B")) {
                Dataset<Row> srcKeys = sourceAligned.select(srcKeyCols);
                Dataset<Row> tgtKeys = targetAligned.select(tgtKeyCols);

                Dataset<Row> missingKeys = srcKeys.except(tgtKeys);

                if (!missingKeys.isEmpty()) {
                    Column joinCondition = buildJoinCondition(sourceAligned, missingKeys, sourcePrimaryKeys);
                    missingInTarget = sourceAligned.join(missingKeys, joinCondition, "inner");
                } else {
                    missingInTarget = spark.emptyDataFrame();
                }
            }

            // Only in B not in A
            if (compareType.contains("Only in B not in A")) {
                Dataset<Row> srcKeys = sourceAligned.select(srcKeyCols);
                Dataset<Row> tgtKeys = targetAligned.select(tgtKeyCols);

                Dataset<Row> extraKeys = tgtKeys.except(srcKeys);

                if (!extraKeys.isEmpty()) {
                    Column joinCondition = buildJoinCondition(targetAligned, extraKeys, targetPrimaryKeys);
                    extraInTarget = targetAligned.join(extraKeys, joinCondition, "inner");
                } else {
                    extraInTarget = spark.emptyDataFrame();
                }
            }

            // Difference (mismatched rows)
            if (compareType.contains("Difference")) {
                mismatchedData = findMismatchedData(
                        sourceAligned,
                        targetAligned,
                        sourcePrimaryKeys,
                        targetPrimaryKeys,
                        mappings
                );

                if (mismatchedData != null && !mismatchedData.isEmpty()
                        && extraInTarget != null && !extraInTarget.isEmpty()) {

                    scala.collection.immutable.Seq<String> scalaSeq =
                            scala.collection.JavaConverters
                                    .asScalaIteratorConverter(targetPrimaryKeys.iterator())
                                    .asScala()
                                    .toSeq();

                    mismatchedData = mismatchedData.join(extraInTarget, scalaSeq, "left_anti");
                }
            }


            // Build result DTO
            long sourceTotal = safeCount(sourceData);
            long targetTotal = safeCount(targetData);
            long sourceDistinct = safeCount(sourceData.select(srcKeyCols).distinct());
            long targetDistinct = safeCount(targetData.select(tgtKeyCols).distinct());
            long sourceDupCount = sourceTotal - sourceDistinct;
            long targetDupCount = targetTotal - targetDistinct;

            ResultDto resultDto = ResultDto.builder()
                    .sourceData(sourceData)
                    .extraInTarget(extraInTarget)
                    .mappings(mappings)
                    .sourceDataAligned(sourceAligned)
                    .mismatchedData(mismatchedData)
                    .targetData(targetData)
                    .parameters(parameters)
                    .missingInTarget(missingInTarget)
                    .sourceDuplicateCount(sourceDupCount)
                    .targetDuplicateCount(targetDupCount)
                    .build();

            long dataMismatchCount = safeCount(mismatchedData);
            long dataMissingInTargetCount = safeCount(missingInTarget);
            long dataExtraInTargetCount = safeCount(extraInTarget);

            Result resultReport = createAndUploadWorkbook(resultDto,
                    String.join(",", sourcePrimaryKeys)); // for logging / naming

            if (dataMismatchCount > 0 || dataMissingInTargetCount > 0 || dataExtraInTargetCount > 0) {
                resultReport.setStatus(Constants.FAILED);
            } else {
                resultReport.setStatus(Constants.PASSED);
            }

            resultReport.setExecutionDuration(System.currentTimeMillis() - startTime);
            return resultReport;

        } catch (Exception ex) {
            log.error("dataReconcile failed", ex);
            result.setStatus(Constants.ERROR);
            result.setExecutionDuration(System.currentTimeMillis() - startTime);
            return result;
        } finally {
            // clean up persisted datasets (defensive)
            try {
                if (sourceAligned != null) sourceAligned.unpersist();
            } catch (Exception ignored) {}
            try {
                if (targetAligned != null) targetAligned.unpersist();
            } catch (Exception ignored) {}
            try {
                if (sourceData != null) sourceData.unpersist();
            } catch (Exception ignored) {}
            try {
                if (targetData != null) targetData.unpersist();
            } catch (Exception ignored) {}
        }
    }

    /**
     * Supports:
     *  - String: "CUSTOMER_ID, ORDER_ID, PAYMENT_ID"
     *  - List<String>: ["CUSTOMER_ID", "ORDER_ID", "PAYMENT_ID"]
     */
    @SuppressWarnings("unchecked")
    private List<String> getPrimaryKeyColumns(Map<String, Object> parameters, String paramName) {
        Object value = parameters.get(paramName);

        if (value == null) {
            return Collections.emptyList();
        }

        if (value instanceof String) {
            String str = (String) value;
            if (str.trim().isEmpty()) {
                return Collections.emptyList();
            }
            return Arrays.stream(str.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .collect(Collectors.toList());
        }

        if (value instanceof List) {
            return ((List<?>) value).stream()
                    .map(obj -> obj == null ? null : obj.toString().trim())
                    .filter(s -> s != null && !s.isEmpty())
                    .collect(Collectors.toList());
        }

        throw new IllegalArgumentException("Unsupported type for " + paramName +
                ". Expected String (comma-separated) or List<String>, but got: " + value.getClass());
    }

    /**
     * Builds compound join condition for multiple key columns:
     *  left.pk1 = right.pk1 AND left.pk2 = right.pk2 AND ...
     */
    private Column buildJoinCondition(Dataset<Row> left, Dataset<Row> right, List<String> keyColumns) {
        Column condition = null;
        for (String key : keyColumns) {
            Column eq = left.col(key).equalTo(right.col(key));
            condition = (condition == null) ? eq : condition.and(eq);
        }
        return condition;
    }



    // ------------------------------------------------------------------------
    // UTILITIES & SUPPORTING METHODS
    // ------------------------------------------------------------------------

    private Dataset<Row> renameDuplicateColumns(Dataset<Row> df) {
        String[] cols = df.columns();
        Map<String, Integer> seen = new HashMap<>();

        for (int i = 0; i < cols.length; i++) {
            String col = cols[i].toLowerCase();
            int count = seen.getOrDefault(col, 0);

            if (count > 0) {
                String newName = col + "_" + count;
                df = df.withColumnRenamed(cols[i], newName);
                cols[i] = newName; // update local reference
            }

            seen.put(col, count + 1);
        }

        return df;
    }

    private String sanitizeSql(String sql) {
        if (sql == null) return null;
        return sql
                .replaceAll(";\\s*$", "")          // remove trailing ;
                .replaceAll("(?i)order\\s+by[\\s\\S]*$", "")  // remove ORDER BY
                .trim();
    }

    private long safeCount(Dataset<Row> ds) {
        try {
            return ds == null ? 0L : ds.count();
        } catch (Exception e) {
            LoggerFactory.getLogger(this.getClass()).warn("Count failed, returning 0", e);
            return 0L;
        }
    }

    public void dataReconcile(Map<String, Object> parameters, DataComparatorCheck dataComparatorChecks, Result result) {
        long startTime = System.currentTimeMillis();
        // Deserialize sourceConnection and targetConnection from parameters map
        DataConnection sourceConnection = extractDataConnection(parameters, "sourceConnection");
        DataConnection targetConnection = extractDataConnection(parameters, "targetConnection");
        List<String> compareType = (List<String>) parameters.get("compareType");

        Object sourceQuery = dataComparatorChecks.getSourceQuery();
        Object targetQuery = dataComparatorChecks.getTargetQuery();
        // Initialize Spark DataFrameReaders
        DataFrameReader sourceDataFrameReader = initializeDataFrameReader(spark, sourceConnection);
        DataFrameReader targetDataFrameReader = initializeDataFrameReader(spark, targetConnection);

        // Configure DataFrameReaders based on mappings or custom queries
        configureDataFrameReaders(sourceDataFrameReader, targetDataFrameReader, parameters, dataComparatorChecks);

        // Load data into DataFrames
        Dataset<Row> sourceData = loadDataFrame(sourceDataFrameReader).cache();
        Dataset<Row> targetData = loadDataFrame(targetDataFrameReader).cache();

        // Generate or retrieve mappings
        List<Mapping> mappings = dataComparatorChecks.getMappingList();
        List<Map<String, Object>> sourceTableMetaData = null;
        List<Map<String, Object>> targetTableMetaData = null;
        boolean isQueryRequest = false;

        if (Objects.isNull(mappings)) {
            mappings = generateMappingsFromSchemas(sourceData.schema(), targetData.schema());
            sourceTableMetaData = extractMetadataFromDataFrame(sourceData);
            targetTableMetaData = extractMetadataFromDataFrame(targetData);
            isQueryRequest = true;
        } else if (Objects.nonNull(mappings) && Objects.nonNull(sourceQuery) && Objects.nonNull(targetQuery)) {
            mappings = dataComparatorChecks.getMappingList();
            sourceTableMetaData = extractMetadataFromDataFrame(sourceData);
            targetTableMetaData = extractMetadataFromDataFrame(targetData);
        } else {
          //  sourceTableMetaData = schemaRetriever.getTableMetadata((String) parameters.get("sourceTable"), sourceConnection);
          //  targetTableMetaData = schemaRetriever.getTableMetadata((String) parameters.get("targetTable"), targetConnection);
        }
        if (sourceConnection.getDriverClassName().equals(Constants.POSTGRESQL_DRIVER) && targetConnection.getDriverClassName().equals(Constants.POSTGRESQL_DRIVER)) {
            validateSchemaMatching(sourceTableMetaData, targetTableMetaData, mappings, isQueryRequest);
        }


        String sourcePrimaryKey = (String) parameters.get("sourcePrimaryKey");
        String targetPrimaryKey = (String) parameters.get("targetPrimaryKey");

        List<String> sourceColumns = Arrays.asList(sourcePrimaryKey);
        List<String> targetColumns = Arrays.asList(targetPrimaryKey);

        Dataset<Row> sourceDataAligned = alignData(sourceData, mappings, sourceColumns, true);
        Dataset<Row> targetDataAligned = alignData(targetData, mappings, targetColumns, false);

        Dataset<Row> missingInTarget = spark.emptyDataFrame();
        Dataset<Row> extraInTarget = spark.emptyDataFrame();
        Dataset<Row> mismatchedData = spark.emptyDataFrame();
        if (compareType.contains("Only in A not in B")) {
            Dataset<Row> sourceDataAligned1 = alignData(sourceData, mappings, sourceColumns, true);
            Dataset<Row> targetDataAligned1 = alignData(targetData, mappings, targetColumns, false);
            Dataset<Row> source = sourceDataAligned1.select(col(sourcePrimaryKey));
            Dataset<Row> target = targetDataAligned1.select(col(targetPrimaryKey));

            String sourceAlias = "source_" + sourcePrimaryKey;
            Dataset<Row> sourceWithAlias = sourceDataAligned1
                    .withColumnRenamed(sourcePrimaryKey, sourceAlias);
            Dataset<Row> missingIds = findMissingRecords(sourceWithAlias.select(sourceAlias), target, parameters);

            missingInTarget = sourceDataAligned1.join(missingIds, sourceDataAligned1.col(sourcePrimaryKey).equalTo(missingIds.col(sourceAlias)), "inner");
            missingInTarget = missingInTarget.drop(missingIds.col(sourceAlias).toString());

        }
        if (compareType.contains("Only in B not in A")) {

            Dataset<Row> sourceDataAligned1 = alignData(sourceData, mappings, sourceColumns, true);
            Dataset<Row> targetDataAligned1 = alignData(targetData, mappings, targetColumns, false);

            Dataset<Row> source = sourceDataAligned1.select(col(sourcePrimaryKey));
            Dataset<Row> target = targetDataAligned1.select(col(targetPrimaryKey));
            String targetAlias = "target_" + targetPrimaryKey;
            Dataset<Row> targetWithAlias = targetDataAligned1
                    .withColumnRenamed(targetPrimaryKey, targetAlias);
            Dataset<Row> extraIds = findExtraRecords(source, targetWithAlias.select(targetAlias), parameters);

            extraInTarget = targetDataAligned1.join(extraIds, targetDataAligned1.col(targetPrimaryKey).equalTo(extraIds.col(targetAlias)), "inner");
            extraInTarget = extraInTarget.drop(extraIds.col(targetAlias).toString());

        }
//        if (compareType.contains("Difference")) {
//            mismatchedData = findMismatchedData(sourceDataAligned, targetDataAligned, parameters, mappings);//, joinColumnBasedOn);
//            Seq<String> scalaSeq = scala.collection.immutable.List.from(JavaConverters.asScalaIteratorConverter(targetColumns.iterator()).asScala());
//            if (mismatchedData != null)
//                mismatchedData = mismatchedData.join(extraInTarget, scalaSeq, "left_anti");
//        }

        ResultDto resultDto = ResultDto.builder()
                .sourceData(sourceData).extraInTarget(extraInTarget)
                .mappings(mappings).sourceDataAligned(sourceDataAligned)
                .mismatchedData(mismatchedData).targetData(targetData)
                .parameters(parameters).missingInTarget(missingInTarget)
                .sourceDuplicateCount(sourceData.count() - sourceData.select(sourcePrimaryKey).distinct().count())
                .targetDuplicateCount(targetData.count() - targetData.select(targetPrimaryKey).distinct().count())
                .build();

        Long dataMismatchCount = mismatchedData.count();
        Long dataMissingInTargetCount = missingInTarget.count();
        Long dataExtraInTargetCount = extraInTarget.count();

        Result result1 = createAndUploadWorkbook(resultDto, sourcePrimaryKey);
        result1.setTestCaseId(result.getTestCaseId());
        result1.setProjectName(result.getProjectName());
        result1.setTestCaseName(result.getTestCaseName());
        result1.setProjectId(result.getProjectId());
        result1.setCreateEntity(result.getCreatedByName(), result.getCreatedByEmail());
        result1.setModifiedEntity(result.getModifiedByName(), result.getModifiedByName());
        result1.setExecutionId(result.getExecutionId());
        if (dataMismatchCount > 0 || dataMissingInTargetCount > 0 || dataExtraInTargetCount > 0)
            result1.setStatus(Constants.FAILED);
        else
            result1.setStatus(Constants.FAILED);

        long endTime = System.currentTimeMillis();
        result1.setExecutionStatus("Completed");
        result1.setExecutionDuration(endTime - startTime);
        resultDao.saveResult(result1);
    }

    private Dataset<Row> autoPrefixDuplicates(Dataset<Row> df, String prefix) {
        String[] cols = df.columns();
        Map<String, Integer> count = new HashMap<>();

        for (int i = 0; i < cols.length; i++) {
            String lower = cols[i].toLowerCase();
            count.put(lower, count.getOrDefault(lower, 0) + 1);

            if (count.get(lower) > 1) {
                df = df.withColumnRenamed(cols[i], prefix + "_" + cols[i]);
            }
        }
        return df;
    }

    private DataConnection extractDataConnection(Map<String, Object> parameters, String connectionKey) {
        Map<String, Object> connectionMap = (Map<String, Object>) parameters.get(connectionKey);
        return objectMapper.convertValue(connectionMap, DataConnection.class);
    }

    private DataFrameReader initializeDataFrameReader(SparkSession sparkSession, DataConnection connection) {
        return sparkSession.read().format("jdbc")
                .option("url", connection.getUrl())
                .option("user", connection.getUsername())
                .option("password", connection.getPassword())
                .option("numPartitions", 20);
    }

    // Utility method to extract metadata from a DataFrame
    private List<Map<String, Object>> extractMetadataFromDataFrame(Dataset<Row> df) {
        List<Map<String, Object>> metadata = new ArrayList<>();
        for (StructField field : df.schema().fields()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("column_name", field.name());
            m.put("data_type", field.dataType().simpleString());
            metadata.add(m);
        }
        return metadata;
    }

    private void configureDataFrameReaders(
            DataFrameReader sourceReader,
            DataFrameReader targetReader,
            Map<String, Object> parameters,
            DataComparatorCheck dataComparatorChecks) {

        String sourceQuery = sanitizeSql((String) parameters.get("sourceQuery"));
        String targetQuery = sanitizeSql((String) parameters.get("targetQuery"));

        String sourceSchema = (String) parameters.get("sourceSchema");
        String sourceTable = (String) parameters.get("sourceTable");
        String targetSchema = (String) parameters.get("targetSchema");
        String targetTable = (String) parameters.get("targetTable");

        // Query mode (prefer queries when both present)
        if (sourceQuery != null && !sourceQuery.isBlank()
                && targetQuery != null && !targetQuery.isBlank()) {

            // For MySQL, Spark wraps query in a subquery; ensure no trailing semicolon and avoid ORDER BY if present
            sourceReader.option("query", sourceQuery);
            targetReader.option("query", targetQuery);
            return;
        }

        // Table mode
        if (sourceSchema != null && sourceTable != null &&
                targetSchema != null && targetTable != null) {
            sourceReader.option("dbtable", sourceSchema + "." + sourceTable);
            targetReader.option("dbtable", targetSchema + "." + targetTable);
            return;
        }

        throw new IllegalArgumentException("Either both queries or both table+schema must be provided.");
    }

    private Dataset<Row> loadDataFrame(DataFrameReader reader) {
        return reader.load();
    }

    private void validateSchemaMatching(List<Map<String, Object>> srcMeta, List<Map<String, Object>> tgtMeta,
                                        List<Mapping> mappings, boolean isQueryRequest) {

        List<MetaDataComparisionResult> results = compareSchemas(srcMeta, tgtMeta, mappings);
        boolean schemaMatch = results.stream().allMatch(r -> "Pass".equals(r.getResult()));
        if (!schemaMatch) {
            throw new IllegalArgumentException("Schemas Don't Match.");
        }
    }

    private List<Mapping> generateMappingsFromSchemas(StructType srcSchema, StructType tgtSchema) {
        List<Mapping> mappings = new ArrayList<>();
        for (StructField sf : srcSchema.fields()) {
            String name = sf.name();
            try {
                // If target has same field name, map 1:1
                StructField tf = tgtSchema.apply(name);
                if (tf != null) {
                    mappings.add(new Mapping(name, tf.name()));
                }
            } catch (Exception ignore) {
            }
        }
        return mappings;
    }

    private Map<String, Object> rowToMap(Row row) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (StructField field : row.schema().fields()) {
            out.put(field.name(), row.getAs(field.name()));
        }
        return out;
    }

    // ------------------------------------------------------------------------
    // ALIGNMENT: normalizing column names, applying mappings, casting, trimming
    // ------------------------------------------------------------------------

    private Dataset<Row> alignData(Dataset<Row> df, List<Mapping> mappings, List<String> primaryKeys, boolean isSource) {
        // Lowercase all columns
        df = df.toDF(Arrays.stream(df.columns()).map(String::toLowerCase).toArray(String[]::new));

        // Build set of mapped source names (lowercase)
        Set<String> mappedSourceNames = mappings.stream()
                .map(m -> m.getSourceColumnName().toLowerCase()).collect(Collectors.toSet());

        // Build set of mapped target names (lowercase) for target side
        Set<String> mappedTargetNames = mappings.stream()
                .map(m -> m.getTargetColumnName().toLowerCase()).collect(Collectors.toSet());

        // Build protected columns set: mapped source names (we always align columns to source names),
        // and primary keys (provided by user). Primary keys must NOT be prefixed so they can be used in orderBy/join.
        Set<String> protectedCols = new HashSet<>();
        protectedCols.addAll(mappedSourceNames);
        for (String pk : primaryKeys) protectedCols.add(pk.toLowerCase());

        // Prefix scheme: prefix only non-protected columns to avoid ambiguity after joins
        String prefix = isSource ? "src_" : "tgt_";

        for (String col : df.columns()) {
            boolean alreadyPrefixed =
                    col.startsWith("src_") || col.startsWith("tgt_");
            if (!protectedCols.contains(col) && !alreadyPrefixed) {
                // rename safe: if same name exists already, ensure unique naming by adding incremental suffix
                String newName = prefix + col;
                df = df.withColumnRenamed(col, newName);
            }
        }

        // After prefixing, attempt to rename mapped columns so every side uses source column names for mapped fields:
        // For source side, mapped source column names are already unprefixed; do nothing.
        // For target side, if a target source column exists (prefixed or not), rename it to the source column name.
        if (!isSource) {
            // collect current columns set
            Set<String> currentCols = Arrays.stream(df.columns()).map(String::toLowerCase).collect(Collectors.toSet());
            for (Mapping m : mappings) {
                String tgt = m.getTargetColumnName().toLowerCase();
                String src = m.getSourceColumnName().toLowerCase();

                // possible names in the DF: tgt, tgt prefixed (tgt_<tgt>), or src prefixed (tgt was coming with alias)
                String candidate1 = tgt;
                String candidate2 = "tgt_" + tgt;
                String candidate3 = "src_" + tgt; // if upstream query already had src_ patterns

                if (currentCols.contains(candidate1)) {
                    df = df.withColumnRenamed(candidate1, src);
                } else if (currentCols.contains(candidate2)) {
                    df = df.withColumnRenamed(candidate2, src);
                } else if (currentCols.contains(candidate3)) {
                    df = df.withColumnRenamed(candidate3, src);
                }
            }
        } else {
            // Source side: ensure mapped source columns are present as-is (lowercase)
            // Nothing to rename in typical cases
        }

        // Normalize again lowercasing after renames
        df = df.toDF(Arrays.stream(df.columns()).map(String::toLowerCase).toArray(String[]::new));

        // Cast columns to stable types (mapping uses existing DataType info - casting to canonical types)
        for (StructField field : df.schema().fields()) {
            String col = field.name();
            DataType dt = field.dataType();
            df = df.withColumn(col, df.col(col).cast(normalizeToStandardSparkType(dt)));
        }

        // Trim string columns
        for (String col : df.columns()) {
            df = df.withColumn(col,
                    when(col(col).cast("string").isNotNull(), trim(col(col)))
                            .otherwise(col(col)));
        }

        // Sort by PKs (lowercased pk names)
        if (primaryKeys != null && !primaryKeys.isEmpty()) {
            df = df.orderBy(primaryKeys.stream().map(pk -> col(pk.toLowerCase())).toArray(Column[]::new));
        }

        return df;
    }

    /**
     * Ensures PK mappings exist for ALL primary key columns.
     * If PK columns are not in mappings, they are auto-added as identity mapping.
     */
    private void ensurePrimaryKeyMapping(List<Mapping> mappings,
                                         List<String> sourcePrimaryKeys,
                                         List<String> targetPrimaryKeys) {

        if (sourcePrimaryKeys.size() != targetPrimaryKeys.size()) {
            throw new IllegalArgumentException("sourcePrimaryKeys and targetPrimaryKeys count mismatch");
        }

        for (int i = 0; i < sourcePrimaryKeys.size(); i++) {
            String srcPk = sourcePrimaryKeys.get(i);
            String tgtPk = targetPrimaryKeys.get(i);

            boolean exists = mappings.stream().anyMatch(m ->
                    m.getSourceColumnName().equalsIgnoreCase(srcPk) &&
                            m.getTargetColumnName().equalsIgnoreCase(tgtPk)
            );

            // If no mapping found → create a new one automatically
            if (!exists) {
                Mapping mapping = new Mapping();
                mapping.setSourceColumnName(srcPk);
                mapping.setTargetColumnName(tgtPk);
                mapping.setPrimaryKey(true);
                mappings.add(mapping);

                log.info("Auto-added PK column mapping: {} -> {}", srcPk, tgtPk);
            }
        }
    }


    private Dataset<Row> ensureUniqueColumnNames(Dataset<Row> df, String prefix) {
        String[] cols = df.columns();
        Map<String, Integer> seen = new HashMap<>();
        Dataset<Row> tmp = df;
        for (String c : cols) {
            String lower = c.toLowerCase();
            int cnt = seen.getOrDefault(lower, 0);
            if (cnt > 0) {
                String newName = lower + "_" + cnt;
                tmp = tmp.withColumnRenamed(c, newName);
                seen.put(lower, cnt + 1);
            } else {
                seen.put(lower, 1);
                // also normalize lowercase
                if (!c.equals(lower)) {
                    tmp = tmp.withColumnRenamed(c, lower);
                }
            }
        }
        return tmp;
    }

    private Dataset<Row> prefixColumns(Dataset<Row> df, String prefix) {
        String[] newCols = Arrays.stream(df.columns())
                .map(c -> prefix + c.toLowerCase())
                .toArray(String[]::new);

        return df.toDF(newCols);
    }

    private Dataset<Row> applyLowercaseAndEnsureUnique(Dataset<Row> df) {
        String[] cols = df.columns();
        Map<String, Integer> seen = new HashMap<>();
        List<String> newCols = new ArrayList<>();

        Dataset<Row> tmp = df;

        for (String col : cols) {
            String lower = col.toLowerCase();
            int count = seen.getOrDefault(lower, 0);

            String newName = (count == 0) ? lower : lower + "_" + count;

            if (!col.equals(newName)) {
                tmp = tmp.withColumnRenamed(col, newName);
            }

            seen.put(lower, count + 1);
            newCols.add(newName);
        }

        System.out.println("UNIQUE NORMALIZED COLUMNS => " + newCols);
        return tmp;
    }

    private String normalizeToStandardSparkType(DataType dt) {
        if (dt instanceof IntegerType) return "int";
        if (dt instanceof LongType) return "bigint";
        if (dt instanceof DoubleType) return "double";
        if (dt instanceof FloatType) return "float";
        if (dt instanceof DecimalType) return "decimal(38,10)";
        if (dt instanceof DateType) return "date";
        if (dt instanceof TimestampType) return "timestamp";

        return "string";  // fallback for CHAR/VARCHAR/NVARCHAR/etc.
    }

    // ------------------------------------------------------------------------
    // Small helpers to compute missing/extra/mismatch sets
    // ------------------------------------------------------------------------

    private Dataset<Row> findMissingRecords(Dataset<Row> sourceDataAligned, Dataset<Row> targetDataAligned, Map<String, Object> parameters) {
        List<String> compareTypes = (List<String>) parameters.get("compareType");
        if (compareTypes.contains("Only in A not in B")) {
            return sourceDataAligned.except(targetDataAligned);
        }
        return null;
    }

    private Dataset<Row> findExtraRecords(Dataset<Row> sourceDataAligned, Dataset<Row> targetDataAligned, Map<String, Object> parameters) {
        List<String> compareTypes = (List<String>) parameters.get("compareType");
        if (compareTypes.contains("Only in B not in A")) {
            return targetDataAligned.except(sourceDataAligned);
        }
        return null;
    }

    Dataset<Row> findMismatchedData(
            Dataset<Row> sourceAligned,
            Dataset<Row> targetAligned,
            List<String> sourcePrimaryKeys,
            List<String> targetPrimaryKeys,
            List<Mapping> mappings
    ) {
        if (sourcePrimaryKeys.size() != targetPrimaryKeys.size()) {
            throw new IllegalArgumentException("Source and target primary key column counts must match");
        }

        // Aliases 's' and 't' to clearly reference columns
        Dataset<Row> src = sourceAligned.as("s");
        Dataset<Row> tgt = targetAligned.as("t");

        // Build composite PK join condition: t.pk1 = s.pk1 AND t.pk2 = s.pk2 ...
        Column pkJoinCondition = null;
        for (int i = 0; i < sourcePrimaryKeys.size(); i++) {
            String srcPk = sourcePrimaryKeys.get(i);
            String tgtPk = targetPrimaryKeys.get(i);
            Column eq = col("t." + tgtPk).equalTo(col("s." + srcPk));
            pkJoinCondition = (pkJoinCondition == null) ? eq : pkJoinCondition.and(eq);
        }

        // Join only rows that exist on both sides (missing/extra handled elsewhere)
        Dataset<Row> joined = tgt.join(src, pkJoinCondition, "inner");

        // For each mapping, create mismatch flag column named <base>_mismatch
        // base name = target column lowercased (or source, just be consistent)
        Column anyMismatch = functions.lit(false);
        for (Mapping m : mappings) {
            String srcColName = m.getSourceColumnName().toLowerCase();
            String tgtColName = m.getTargetColumnName().toLowerCase();
            String baseName = tgtColName;  // or srcColName, but stick to one convention

            Column left  = col("s." + srcColName);
            Column right = col("t." + tgtColName);

            // true if values differ (null-safe)
            Column mismatch = left.eqNullSafe(right).equalTo(false);

            // add flag column to the joined DF
            joined = joined.withColumn(baseName + "_mismatch", mismatch);

            // accumulate into anyMismatch
            anyMismatch = anyMismatch.or(col(baseName + "_mismatch"));
        }

        // Keep only rows with at least one mismatch
        Dataset<Row> mismatches = joined.filter(anyMismatch);

        // Build final projection:
        // 1. Primary key columns (from target side)
        // 2. For each mapped column: src_<base>, tgt_<base>, <base>_mismatch
        List<Column> selectCols = new ArrayList<>();

        // 1. PK columns
        for (String tgtPk : targetPrimaryKeys) {
            selectCols.add(col("t." + tgtPk).as(tgtPk));
        }

        // 2. src/tgt/mismatch per mapped column
        for (Mapping m : mappings) {
            String srcColName = m.getSourceColumnName().toLowerCase();
            String tgtColName = m.getTargetColumnName().toLowerCase();
            String baseName = tgtColName; // same base used above

            selectCols.add(col("s." + srcColName).as("src_" + baseName));
            selectCols.add(col("t." + tgtColName).as("tgt_" + baseName));
            selectCols.add(col(baseName + "_mismatch"));
        }

        return mismatches.select(
                scala.collection.JavaConverters.asScalaIteratorConverter(selectCols.iterator())
                        .asScala()
                        .toSeq()
        );
    }


    // ------------------------------------------------------------------------
    // Schema comparison
    // ------------------------------------------------------------------------

    public List<MetaDataComparisionResult> compareSchemas(List<Map<String, Object>> sourceTableMetaData, List<Map<String, Object>> targetTableMetaData, List<Mapping> mappings) {
        List<MetaDataComparisionResult> comparisionResult = new ArrayList<>();

        // Convert target metadata into a map for quick lookup
        Map<String, Map<String, Object>> targetMetaDataMap = targetTableMetaData.stream()
                .collect(Collectors.toMap(
                        columnMetadata -> ((String) columnMetadata.get("column_name")).toLowerCase(),
                        columnMetadata -> columnMetadata
                ));

        // Convert mappings into a map for quick lookup
        Map<String, String> columnMapping = mappings.stream()
                .collect(Collectors.toMap(
                        mapping -> mapping.getSourceColumnName().toLowerCase(),
                        mapping -> mapping.getTargetColumnName().toLowerCase()
                ));

        // Compare metadata for only the columns specified in the mappings
        for (Map.Entry<String, String> entry : columnMapping.entrySet()) {
            String sourceColumnName = entry.getKey();
            String targetColumnName = entry.getValue();

            // Retrieve source and target metadata
            Map<String, Object> sourceColumnMetadata = sourceTableMetaData.stream()
                    .filter(metadata -> ((String) metadata.get("column_name")).equalsIgnoreCase(sourceColumnName))
                    .findFirst().orElse(null);

            Map<String, Object> targetColumnMetadata = targetMetaDataMap.get(targetColumnName);

            if (sourceColumnMetadata != null && targetColumnMetadata != null) {
                String sourceDataType = ((String) sourceColumnMetadata.get("data_type")).toLowerCase();
                int sourceColumnSize = sourceColumnMetadata.get("character_maximum_length") != null ?
                        (int) sourceColumnMetadata.get("character_maximum_length") :
                        (sourceColumnMetadata.get("numeric_precision") != null ? (int) sourceColumnMetadata.get("numeric_precision") : 0);

                String targetDataType = ((String) targetColumnMetadata.get("data_type")).toLowerCase();
                int targetColumnSize = targetColumnMetadata.get("character_maximum_length") != null ?
                        (int) targetColumnMetadata.get("character_maximum_length") :
                        (targetColumnMetadata.get("numeric_precision") != null ? (int) targetColumnMetadata.get("numeric_precision") : 0);

                String result = "Pass";
                if (!sourceDataType.equalsIgnoreCase(targetDataType) || sourceColumnSize != targetColumnSize) {
                    result = "Fail";
                }

                comparisionResult.add(new MetaDataComparisionResult(
                        sourceColumnName,
                        targetColumnName,
                        !sourceColumnName.equalsIgnoreCase(targetColumnName),
                        targetDataType,
                        sourceDataType,
                        !sourceDataType.equalsIgnoreCase(targetDataType),
                        targetColumnSize,
                        sourceColumnSize,
                        sourceColumnSize != targetColumnSize,
                        result
                ));
            } else {
                comparisionResult.add(new MetaDataComparisionResult(
                        sourceColumnName,
                        targetColumnName,
                        true,
                        "Column not found",
                        "Column not found",
                        true,
                        -1,
                        -1,
                        true,
                        "Fail"
                ));
            }
        }

        return comparisionResult;
    }

    // ------------------------------------------------------------------------
    // REPORT CREATION & UPLOAD (NEW – QuerySurge-like)
    // ------------------------------------------------------------------------

    private Result createAndUploadWorkbook(ResultDto resultDto, String primaryKey) {
        // Ensure output directory is configurable in real deployments
        final String outDir = "C:/Data_workbench_results/";
        try {
            Files.createDirectories(Paths.get(outDir));
        } catch (IOException e) {
            LOGGER.warn("Cannot create output directory {}, falling back to temp", outDir, e);
        }

        Dataset<Row> missingInTarget = Optional.ofNullable(resultDto.getMissingInTarget()).orElse(noRecords("No missing records found in target."));
        Dataset<Row> extraInTarget = Optional.ofNullable(resultDto.getExtraInTarget()).orElse(noRecords("No additional records found in target."));
        Dataset<Row> mismatchedData = Optional.ofNullable(resultDto.getMismatchedData()).orElse(noRecords("No mismatched records found."));
        Dataset<Row> sourceData = resultDto.getSourceData();
        Dataset<Row> targetData = resultDto.getTargetData();
        List<Mapping> mappings = resultDto.getMappings() == null ? Collections.emptyList() : resultDto.getMappings();
        Map<String, Object> parameters = Optional.ofNullable(resultDto.getParameters()).orElse(new HashMap<>());

        String uuid = UUID.randomUUID().toString();
        String baseName = "data_reconciliation_report_" + uuid;
        String xlsxPath = outDir + baseName + ".xlsx";
       // String csvMismatch = outDir + baseName + "_mismatches.csv";
      //  String csvColSummary = outDir + baseName + "_column_summary.csv";
       // String csvMissing = outDir + baseName + "_missing_in_target.csv";
       // String csvExtra = outDir + baseName + "_additional_in_target.csv";
        String zipPath = outDir + baseName + ".zip";

        long srcCount = safeCount(sourceData);
        long tgtCount = safeCount(targetData);
        long missingCount = safeCount(missingInTarget);
        long extraCount = safeCount(extraInTarget);
        long mismatchesCount = safeCount(mismatchedData);

        // Compute row hashes (only on mapped columns) for quicker comparisons if needed
        Dataset<Row> srcWithHash = withRowHash(sourceData, mappings);
        Dataset<Row> tgtWithHash = withRowHash(targetData, mappings);

        // Build Column Summary (small result)
        Dataset<Row> colSummaryDf = buildColumnSummary(sourceData, targetData, mappings, primaryKey);
        Workbook workbookMain = null;
        // Save workbook & CSVs
        try {
            // ===== 1) Create Excel workbook with SXSSFWorkbook =====
            try (Workbook workbook= new SXSSFWorkbook()) {
                cellFormatingService.initializeCellStyles(workbook);

                // Summary sheet
                Sheet summarySheet = workbook.createSheet("Summary");
                SummarySheetDto summarySheetDto = SummarySheetDto.builder()
                        .sheet(summarySheet)
                        .sourceSchema((String) parameters.get("sourceSchema"))
                        .targetSchema((String) parameters.get("targetSchema"))
                        .sourceTable((String) parameters.get("sourceTable"))
                        .targetTable((String) parameters.get("targetTable"))
                        .sourceCount(srcCount)
                        .targetCount(tgtCount)
                        .schemasMatch(true)
                        .machingInSource(srcCount - missingCount)
                        .machingInTarget(tgtCount - extraCount)
                        .sourceDuplicateCount(resultDto.getSourceDuplicateCount())
                        .targetDuplicateCount(resultDto.getTargetDuplicateCount())
                        .mismatchedDataCount(mismatchesCount)
                        .build();
                cellFormatingService.createSummarySheet(summarySheetDto);

                // Column Summary - convert to Dataset<Row> if needed and use cellFormatingService
                Sheet colSummarySheet = workbook.createSheet("Column Summary");
                cellFormatingService.createDataSheet(colSummarySheet, colSummaryDf);

                // Missing in Target
                Sheet missingSheet = workbook.createSheet("Missing in Target");
                cellFormatingService.createDataSheet(missingSheet, !missingInTarget.isEmpty() ? missingInTarget : noRecords("No missing records found in target."));

                // Additional in Target
                Sheet extraSheet = workbook.createSheet("Additional in Target");
                cellFormatingService.createDataSheet(extraSheet, !extraInTarget.isEmpty() ? extraInTarget : noRecords("No additional records found in target."));

                // Data Mismatch - include flags & source/target values side-by-side if mismatchedData contains
                // Data Mismatch - include flags & source/target values side-by-side if mismatchedData contains
                Sheet mismatchSheet = workbook.createSheet("Data Mismatch");
                if (!mismatchedData.isEmpty()) {
                    cellFormatingService.createDataMismatchSheet(
                            mismatchSheet,
                            mismatchedData,
                            resultDto.getSourceDataAligned(),
                            mismatchedData.columns().length,    // ✅ show all columns
                            primaryKey
                    );
                } else {
                    cellFormatingService.createDataMismatchSheet(
                            mismatchSheet,
                            noRecords("No mismatched records found."),
                            null,
                            0,                                  // ✅ 0 → let sheet method decide
                            primaryKey
                    );
                }


                // persist workbook to disk
                try (FileOutputStream out = new FileOutputStream(xlsxPath)) {
                    workbook.write(out);
                    workbookMain = workbook;
                }
            }

            // Optionally upload to S3 using amazonClient (uncomment if implemented)
            String s3Url = amazonClient.uploadWorkbookToS3(workbookMain);
            Result result = new Result();
            result.setResultFileName(s3Url);
            result.setExecutionDuration(0L);

            return result;

        } catch (Exception e) {
            LOGGER.error("Failed to create or upload report", e);
            throw new RuntimeException(e);
        }
    }

    // Create MD5 hash column based on mapped columns
    private Dataset<Row> withRowHash(Dataset<Row> df, List<Mapping> mappings) {
        if (mappings == null || mappings.isEmpty()) {
            // fallback: hash all columns
            Column[] allCols = Arrays.stream(df.columns()).map(functions::col).toArray(Column[]::new);
            return df.withColumn("row_hash", md5(concat_ws("|", allCols)));
        }

        List<String> cols = mappings.stream()
                .map(m -> m.getSourceColumnName().toLowerCase())
                .distinct()
                .sorted()
                .collect(Collectors.toList());

        // Only use columns that exist in df
        List<Column> colExprs = cols.stream()
                .filter(c -> Arrays.asList(df.columns()).contains(c))
                .map(functions::col)
                .collect(Collectors.toList());

        if (colExprs.isEmpty()) {
            Column[] allCols = Arrays.stream(df.columns()).map(functions::col).toArray(Column[]::new);
            return df.withColumn("row_hash", md5(concat_ws("|", allCols)));
        }

        return df.withColumn("row_hash", md5(concat_ws("|", colExprs.toArray(new Column[0]))));
    }

    // Build a small column-level summary DataFrame
    private Dataset<Row> buildColumnSummary(Dataset<Row> sourceData, Dataset<Row> targetData, List<Mapping> mappings, String primaryKey) {
        // For performance: join on primary key once then compute column statistics
        String pk = primaryKey == null ? null : primaryKey.toLowerCase();
        Dataset<Row> joined;
        if (pk != null && Arrays.asList(sourceData.columns()).contains(pk) && Arrays.asList(targetData.columns()).contains(pk)) {
            joined = sourceData.alias("s").join(targetData.alias("t"), col("s." + pk).equalTo(col("t." + pk)), "inner");
        } else {
            // fallback: cross-join is not acceptable. We'll compute per-mapping counts using inner logic on pkless frames - this is expensive
            joined = sourceData.alias("s").join(targetData.alias("t"), lit(true), "inner").limit(0);
        }

        List<Row> rows = new ArrayList<>();
        StructType schema = DataTypes.createStructType(new StructField[]{
                DataTypes.createStructField("column", DataTypes.StringType, false),
                DataTypes.createStructField("matches", DataTypes.LongType, false),
                DataTypes.createStructField("mismatches", DataTypes.LongType, false),
                DataTypes.createStructField("nulls_in_source", DataTypes.LongType, false),
                DataTypes.createStructField("nulls_in_target", DataTypes.LongType, false)
        });

        for (Mapping m : mappings) {
            String sCol = m.getSourceColumnName().toLowerCase();
            String tCol = m.getTargetColumnName().toLowerCase();

            long nullSrc = 0L;
            long nullTgt = 0L;
            long mismatches = 0L;
            long total = 0L;

            try {
                if (pk != null && Arrays.asList(joined.columns()).size() > 0) {
                    nullSrc = joined.filter(col("s." + sCol).isNull()).count();
                    nullTgt = joined.filter(col("t." + tCol).isNull()).count();
                    mismatches = joined.filter(not(col("s." + sCol).eqNullSafe(col("t." + tCol)))).count();
                    total = joined.count();
                } else {
                    // If join not possible (no common PK), compute using pairwise counts on each df (best-effort)
                    nullSrc = sourceData.filter(col(sCol).isNull()).count();
                    nullTgt = targetData.filter(col(tCol).isNull()).count();
                    // mismatches and matches cannot be accurately computed without join; set mismatches=0 and matches = min(cnts)
                    total = Math.min(sourceData.count(), targetData.count());
                    mismatches = 0L;
                }
            } catch (Exception ex) {
                LOGGER.warn("Failed computing column summary for {} / {}", sCol, tCol, ex);
            }

            long matches = Math.max(0L, total - mismatches);
            rows.add(RowFactory.create(sCol, matches, mismatches, nullSrc, nullTgt));
        }

        return spark.createDataFrame(rows, schema);
    }

    // Move Spark-produced CSV part file to a single csv path
    private void movePartCsv(String dirPath, String outFile) throws IOException {
        Path dir = Paths.get(dirPath);
        if (!Files.exists(dir)) {
            LOGGER.warn("CSV directory {} does not exist", dirPath);
            return;
        }
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, "part-*.csv")) {
            for (Path p : stream) {
                Files.move(p, Paths.get(outFile), StandardCopyOption.REPLACE_EXISTING);
                break;
            }
        }
        // remove the directory (cleanup)
        FileUtils.deleteDirectory(dir.toFile());
    }

    // Add a single file to ZipOutputStream
    private void addToZipFile(String filePath, ZipOutputStream zos) throws IOException {
        File file = new File(filePath);
        if (!file.exists()) {
            LOGGER.warn("File {} does not exist for zipping", filePath);
            return;
        }
        try (FileInputStream fis = new FileInputStream(file)) {
            ZipEntry zipEntry = new ZipEntry(file.getName());
            zos.putNextEntry(zipEntry);
            byte[] bytes = new byte[4096];
            int length;
            while ((length = fis.read(bytes)) >= 0) {
                zos.write(bytes, 0, length);
            }
            zos.closeEntry();
        }
    }

    // ------------------------------------------------------------------------
    // Remaining methods from original file (no changes)
    // ------------------------------------------------------------------------

    private Dataset<Row> noRecords(String message) {
        List<Row> messageData = new ArrayList<>();
        messageData.add(RowFactory.create(message));
        StructType schema = new StructType(new StructField[]{
                DataTypes.createStructField("message", DataTypes.StringType, false)
        });
        return spark.createDataFrame(messageData, schema);
    }

    private List<Map<String, Object>> extractRecords(Dataset<Row> data, int rows) {
        if (data != null) {
            return data.limit(rows).collectAsList().stream().map(this::rowToMap).collect(Collectors.toList());
        }
        return null;
    }

}
