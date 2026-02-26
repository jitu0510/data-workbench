package com.tyss.data.workbench.be.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tyss.data.workbench.be.data.model.dto.ApiResponse;
import com.tyss.data.workbench.be.data.model.entities.DataConnection;
import com.tyss.data.workbench.be.service.DataService;
import com.tyss.data.workbench.be.utils.ResponseUtil;
import lombok.RequiredArgsConstructor;
import org.apache.spark.sql.Dataset;
import org.apache.spark.sql.Row;
import org.apache.spark.sql.SparkSession;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class DataServiceImpl implements DataService {

    private final SparkSession sparkSession;
    private final ObjectMapper objectMapper;

    @Override
    public ResponseEntity<ApiResponse> getColumnsBasedOnQuery(Map<String, Object> parameters) {
        try {

            System.out.println("Parameters: "+parameters);
            DataConnection sourceConnection = extractDataConnection(parameters, "sourceConnection");
            DataConnection targetConnection = extractDataConnection(parameters, "targetConnection");

            String rawSourceQuery = (String) parameters.get("sourceQuery");
            String rawTargetQuery = (String) parameters.get("targetQuery");

            String sourceQuery = cleanSQL(rawSourceQuery);
            String targetQuery = cleanSQL(rawTargetQuery);

            System.out.println("DataConnection: "+sourceConnection);

            Dataset<Row> sourceData = sparkSession.read().format("jdbc")
                    .option("url", sourceConnection.getUrl())
                    .option("user", sourceConnection.getUsername())
                    .option("password", sourceConnection.getPassword())
                    .option("numPartitions", 20)
                    .option("query", wrapAsSubquery(sourceQuery, sourceConnection.getUrl()))
                    .load();

            Dataset<Row> targetData = sparkSession.read().format("jdbc")
                    .option("url", targetConnection.getUrl())
                    .option("user", targetConnection.getUsername())
                    .option("password", targetConnection.getPassword())
                    .option("numPartitions", 20)
                    .option("query", wrapAsSubquery(targetQuery, targetConnection.getUrl()))
                    .load();

            sourceData = dedupeColumns(sourceData);
            targetData = dedupeColumns(targetData);

            parameters.put("sourceColumns", sourceData.columns());
            parameters.put("targetColumns", targetData.columns());

            return ResponseUtil.getOkResponse(parameters);

        } catch (Exception e) {
            e.printStackTrace();
            return ResponseUtil.getBadRequestResponse("SQL query is incorrect: " + e.getMessage());
        }
    }

    // UNIVERSAL SQL wrapper for Spark JDBC
    private String wrapAsSubquery(String sql, String jdbcUrl) {
        String db = detectDbType(jdbcUrl);

        if (db.equals("oracle")) {
            return "SELECT * FROM (" + sql + ") tmp";
        }

        return "SELECT * FROM (" + sql + ") AS tmp";
    }

    private String detectDbType(String url) {
        if (url == null) return "generic";

        String u = url.toLowerCase();
        if (u.contains("mysql") || u.contains("mariadb")) return "mysql";
        if (u.contains("postgresql")) return "postgres";
        if (u.contains("oracle")) return "oracle";
        if (u.contains("sqlserver")) return "sqlserver";
        if (u.contains("db2")) return "db2";

        return "generic";
    }

    // Clean SQL for JDBC
    private String cleanSQL(String q) {
        if (q == null) return null;
        q = q.replaceAll(";\\s*$", "").trim();
        q = q.replaceAll("(?i)order\\s+by[\\s\\S]*$", "").trim();
        return q;
    }

    private Dataset<Row> dedupeColumns(Dataset<Row> df) {
        Set<String> seen = new HashSet<>();
        for (String col : df.columns()) {
            if (seen.contains(col.toLowerCase())) {
                df = df.withColumnRenamed(col, col + "_dup");
            } else {
                seen.add(col.toLowerCase());
            }
        }
        return df;
    }

    private DataConnection extractDataConnection(Map<String, Object> parameters, String key) {
        Map<String, Object> map = (Map<String, Object>) parameters.get(key);
        return objectMapper.convertValue(map, DataConnection.class);
    }
}