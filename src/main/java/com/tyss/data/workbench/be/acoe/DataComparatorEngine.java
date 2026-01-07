package com.tyss.data.workbench.be.acoe;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import org.bson.BsonArray;
import org.bson.BsonDocument;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.bson.types.ObjectId;
import org.springframework.stereotype.Service;

import java.sql.*;
import java.time.ZoneOffset;
import java.util.*;
import java.util.Date;

@Service
public class DataComparatorEngine {

    private static final Set<String> SYSTEM_COLUMNS = Set.of(
            "_id",
            "__v"
    );

    /**
     * Main entry used by ComparatorExecutionService
     */
    public List<RowComparisonResult> run(
            ComparatorParameters params,
            DataComparator comparator
    ) throws Exception {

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
                    "customer_id",
                    "order_id",
                    "payment_id"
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
        // 3️⃣ Compare rows using JOIN keys
        // ------------------------------------
        if (!joinKeys.isEmpty()) {
            return JoinKeyRowComparator.compare(
                    source,
                    target,
                    joinKeys
            );
        } else {
            return PrimaryKeyRowComparator.compare(
                    source,
                    target,
                    params.getSourcePrimaryKey().toLowerCase(),
                    params.getTargetPrimaryKey().toLowerCase()
            );

        }

    }

    /**
     * Fetch router
     */
    public List<Map<String, Object>> fetchData(
            ConnectionConfig cfg,
            Object query
    ) throws Exception {

        if ("mongodb".equalsIgnoreCase(cfg.getSourceType())) {
            return fetchFromMongo(cfg, query);
        } else {
            return fetchFromJdbc(cfg, (String) query);
        }
    }

    /**
     * JDBC fetch
     */
    public List<Map<String, Object>> fetchFromJdbc(
            ConnectionConfig cfg,
            String query
    ) throws Exception {

        Class.forName(cfg.getDriverClassName());

        try (Connection con = DriverManager.getConnection(
                cfg.getUrl(),
                cfg.getUsername(),
                cfg.getPassword());
             Statement st = con.createStatement();
             ResultSet rs = st.executeQuery(query)) {

            List<Map<String, Object>> rows = new ArrayList<>();
            ResultSetMetaData md = rs.getMetaData();

            while (rs.next()) {
                Map<String, Object> row = new LinkedHashMap<>();
                for (int i = 1; i <= md.getColumnCount(); i++) {
                    row.put(
                            md.getColumnLabel(i).toLowerCase(),
                            rs.getObject(i)
                    );
                }
                rows.add(row);
            }
          //  System.out.println(rows);
            return rows;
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
                String col = e.getKey().toLowerCase();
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
