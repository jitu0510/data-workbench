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

            String sourceDataSet = (String) parameters.get("sourceDataSet");
            String targetDataSet = (String) parameters.get("targetDataSet");

            String sourceSchema = (String) parameters.get("sourceSchema");
            String targetSchema = (String) parameters.get("targetSchema");

            String sourceTable = (String) parameters.get("sourceTable");
            String targetTable = (String) parameters.get("targetTable");


            String rawSourceQuery = (String) parameters.get("sourceQuery");
            String rawTargetQuery = (String) parameters.get("targetQuery");

            String sourceQuery = cleanSQL(rawSourceQuery);
            String targetQuery = cleanSQL(rawTargetQuery);

            System.out.println("DataConnection: "+sourceConnection);
            String sourceUrlUpdated = sourceConnection.getUrl();
            String targetUrlUpdated = targetConnection.getUrl();
            if(sourceConnection.getDriverClassName().contains("mysql")) {
                String sourceUrl = sourceConnection.getUrl();
                int lastSlash1 = sourceUrl.lastIndexOf('/');
                sourceUrlUpdated = sourceUrl.substring(0, lastSlash1 + 1) + sourceSchema;
            }

            if(targetConnection.getDriverClassName().contains("mysql")) {
                String targetUrl = targetConnection.getUrl();
                int lastSlash2 = targetUrl.lastIndexOf('/');
                targetUrlUpdated = targetUrl.substring(0, lastSlash2 + 1) + targetSchema;
            }

            Dataset<Row> sourceData = sparkSession.read().format("jdbc")
                    .option("url", sourceUrlUpdated)
                    .option("user", sourceConnection.getUsername())
                    .option("password", sourceConnection.getPassword())
                    .option("numPartitions", 20)
                    .option("query", wrapAsSubquery(sourceQuery, sourceUrlUpdated))
                    .load();

            Dataset<Row> targetData = sparkSession.read().format("jdbc")
                    .option("url", targetUrlUpdated)
                    .option("user", targetConnection.getUsername())
                    .option("password", targetConnection.getPassword())
                    .option("numPartitions", 20)
                    .option("query", wrapAsSubquery(targetQuery, targetUrlUpdated))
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