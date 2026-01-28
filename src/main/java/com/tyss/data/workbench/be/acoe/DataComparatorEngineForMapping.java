package com.tyss.data.workbench.be.acoe;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.tyss.data.workbench.be.data.model.entities.Mapping;
import lombok.extern.slf4j.Slf4j;
import org.bson.BsonDocument;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.bson.types.ObjectId;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.File;
import java.sql.*;
import java.time.ZoneOffset;
import java.util.*;
import java.util.Date;

@Service
@Slf4j
public class DataComparatorEngineForMapping {

    @Autowired
    private FileDataReader fileDataReader;

    private static final Set<String> SYSTEM_COLUMNS = Set.of(
            "_id",
            "__v"
    );

    /**
     * Main entry used by ComparatorExecutionService
     */
    public List<RowComparisonResult> run(
            ComparatorParameters params,
            DataComparator comparator,
            List<Mapping> mappingList) throws Exception {

        // ------------------------------------
        // 1️⃣ Fetch source & target data
        // ------------------------------------
        List<Map<String, Object>> source =
                fetchData(
                        params.getSourceConnection(),
                        comparator.getSourceQuery()
                );

        List<Map<String, Object>> target =
                fetchData(
                        params.getTargetConnection(),
                        comparator.getTargetQuery()
                );

        System.out.println("SOURCE ROW COUNT = " + source.size());
        System.out.println("TARGET ROW COUNT = " + target.size());

        // ------------------------------------
        // 2️⃣ Determine JOIN keys
        // ------------------------------------
        List<String> joinKeys;

        if ("mongodb".equalsIgnoreCase(params.getSourceConnection().getSourceType())) {
            // Mongo: JOIN keys must come from mapping list
            joinKeys = List.of(
                    "employee_id",
                    "department_id",
                    "timesheet_id"

            );

        } else {
            // SQL: extract automatically
            joinKeys = SqlJoinKeyExtractor.extractJoinKeys(
                    (String) comparator.getSourceQuery()
            );
        }

        boolean useJoinKeys = !joinKeys.isEmpty();

        if (!useJoinKeys) {
            System.out.println(
                    "⚠ No JOIN keys found. Falling back to row-order comparison."
            );
        }


        System.out.println("JOIN KEYS = " + joinKeys);

        // ------------------------------------
        // Compare rows using JOIN keys
        // ------------------------------------

        MappingConfig config = new MappingConfig(new File("C:\\Users\\Jitu\\Downloads\\Data_Comparison_Mapping.xlsx"));
        MappingBasedRowComparator comparator1 = new MappingBasedRowComparator(config);

        List<RowComparisonResult> results =
                comparator1.compare(source, target);

        System.out.println(results);
        return results;

      /*  if (!joinKeys.isEmpty()) {
            return UnifiedRowComparator.compareByJoinKeys(
                    source,
                    target,
                    joinKeys,
                    mappingList
            );
        } else {
            return UnifiedRowComparator.compareByPrimaryKey(
                    source,
                    target,
                    params.getSourcePrimaryKey().toLowerCase(),
                    params.getTargetPrimaryKey().toLowerCase(),
                    mappingList
            );

        }*/

    }

    /**
     * Fetch router
     */
    public List<Map<String, Object>> fetchData(
            ConnectionConfig cfg,
            Object queryOrFile
    ) throws Exception {

        switch (cfg.getSourceType().toLowerCase()) {

            case "mongodb":
                return fetchFromMongo(cfg, queryOrFile);

            case "file":
                return fetchFromFile(cfg, queryOrFile);

            default:
                return fetchFromJdbc(cfg, (String) queryOrFile);
        }
    }

    private List<Map<String, Object>> fetchFromFile(
            ConnectionConfig cfg,
            Object filePathObj
    ) throws Exception {

        // String filePath = (String) filePathObj;
        String filePath = cfg.getFileName();

        switch (cfg.getFileType().toLowerCase()) {
            case "csv":
                return fileDataReader.readCsv(filePath);

            case "excel":
                return fileDataReader.readExcel(filePath);

            case "json":
                return fileDataReader.readJson(filePath);

            default:
                throw new IllegalArgumentException("Unsupported file type");
        }
    }


    /**
     * JDBC fetch
     */
    public List<Map<String, Object>> fetchFromJdbc(
            ConnectionConfig cfg,
            String query
    ) throws Exception {

        final int MAX_RETRIES = 3;
        final long BACKOFF_MS = 2000;

        int attempt = 0;

        while (true) {
            attempt++;

            try {
                return fetchOnce(cfg, query);
            }
            catch (SQLException e) {

                if (!isRetryable(e) || attempt >= MAX_RETRIES) {
                    log.error("JDBC fetch failed after {} attempts", attempt, e);
                    throw e;
                }

                log.warn(
                        "Transient JDBC error (attempt {}/{}). Retrying in {} ms. Reason: {}",
                        attempt,
                        MAX_RETRIES,
                        BACKOFF_MS,
                        e.getMessage()
                );

                Thread.sleep(BACKOFF_MS * attempt); // exponential-ish backoff
            }
        }
    }

    private static boolean isRetryable(SQLException e) {

        // JDBC recoverable
        if (e instanceof java.sql.SQLRecoverableException) {
            return true;
        }

        String sqlState = e.getSQLState();
        int errorCode = e.getErrorCode();
        String msg = e.getMessage().toLowerCase();

        return
                // Network / IO
                msg.contains("connection reset") ||
                        msg.contains("socket") ||
                        msg.contains("broken pipe") ||

                        // SQLState class 08 = connection exception
                        (sqlState != null && sqlState.startsWith("08")) ||

                        // Common vendor signals
                        errorCode == 17002 ||  // Oracle IO error
                        errorCode == 0;        // Some drivers use 0 for network failure
    }


    private List<Map<String, Object>> fetchOnce(
            ConnectionConfig cfg,
            String query
    ) throws Exception {

        Class.forName(cfg.getDriverClassName());

        Properties props = new Properties();
        props.put("user", cfg.getUsername());
        props.put("password", cfg.getPassword());

        // Generic timeouts (safe for most drivers)
        props.put("connectTimeout", "30000");
        props.put("socketTimeout", "300000");

        // Oracle-specific (ignored by others)
        props.put("oracle.net.CONNECT_TIMEOUT", "30000");
        props.put("oracle.jdbc.ReadTimeout", "300000");

        try (Connection con = DriverManager.getConnection(cfg.getUrl(), props)) {

            con.setAutoCommit(false);

            try (Statement st = con.createStatement(
                    ResultSet.TYPE_FORWARD_ONLY,
                    ResultSet.CONCUR_READ_ONLY
            )) {

                st.setFetchSize(500);

                try (ResultSet rs = st.executeQuery(query)) {

                    List<Map<String, Object>> rows = new ArrayList<>();
                    ResultSetMetaData md = rs.getMetaData();
                    int colCount = md.getColumnCount();

                    while (rs.next()) {
                        Map<String, Object> row = new LinkedHashMap<>();
                        for (int i = 1; i <= colCount; i++) {
                            String label = md.getColumnLabel(i);
                            row.put(
                                    label == null ? null : label.trim(),
                                    rs.getObject(i)
                            );
                        }
                        rows.add(row);
                    }
                    return rows;
                }
            }
        }
    }




    /**
     * Mongo fetch (aggregation pipeline)
     */
    private List<Map<String, Object>> fetchFromMongo(
            ConnectionConfig cfg,
            Object pipelineObj
    ) {

        MongoClient client = MongoClients.create(cfg.getUrl());
        MongoDatabase db = client.getDatabase(cfg.getDatabaseName());
        MongoCollection<Document> collection =
                db.getCollection(cfg.getCollectionName());

        List<Bson> pipeline = new ArrayList<>();

        // pipelineObj is expected to be List<Map<String,Object>>
        List<?> stages = (List<?>) pipelineObj;

        for (Object stage : stages) {
            @SuppressWarnings("unchecked")
            Map<String, Object> stageMap = (Map<String, Object>) stage;

            pipeline.add(
                    BsonDocument.parse(
                            new Document(stageMap).toJson()
                    )
            );
        }


        List<Map<String, Object>> rows = new ArrayList<>();

        for (Document doc : collection.aggregate(pipeline)) {
            Map<String, Object> row = new LinkedHashMap<>();
            for (Map.Entry<String, Object> e : doc.entrySet()) {
                String col = e.getKey().trim();
                if (!SYSTEM_COLUMNS.contains(col)) {
                    row.put(col, normalizeMongoValue(e.getValue()));
                }

            }
            rows.add(row);
        }

        client.close();
        return rows;
    }

    /**
     * Mongo value normalization
     */
    private Object normalizeMongoValue(Object value) {

        if (value == null) return null;

        // MongoDB ObjectId → String
        if (value instanceof ObjectId) {
            return value.toString();
        }

        // MongoDB Date → yyyy-MM-dd (DATE only)
        if (value instanceof Date) {
            return ((Date) value)
                    .toInstant()
                    .atZone(ZoneOffset.UTC)
                    .toLocalDate()
                    .toString(); // yyyy-MM-dd
        }

        // Embedded document → stable JSON
        if (value instanceof Document) {
            return ((Document) value).toJson();
        }

        // Everything else unchanged
        return value;
    }

}