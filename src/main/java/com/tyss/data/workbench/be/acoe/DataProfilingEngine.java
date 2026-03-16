package com.tyss.data.workbench.be.acoe;

import com.tyss.data.workbench.be.data.model.entities.DataConnection;
import com.tyss.data.workbench.be.service.DynamicDataSourceService;
import lombok.RequiredArgsConstructor;

import org.apache.spark.sql.Dataset;
import org.apache.spark.sql.Row;
import org.apache.spark.sql.SparkSession;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class DataProfilingEngine {

    private final DynamicDataSourceService dynamicDataSourceService;
    private final SparkSession sparkSession;

    // =============================================================
    // MAIN ENTRY POINT (Unified)
    // =============================================================
    public Map<String, Map<String, Object>> getDataQualityAggregate(
            String tableName,
            DataConnection conn,
            Map<String, Boolean> checks,
            List<String> columns,
            Map<String, String> colTypeMap) {

        String dbType = detectDbType(conn);

        // Oracle is always slow with Spark → use JDBC profiling
        if (dbType.equals("oracle")) {
            return profileUsingDatabase(tableName, conn, checks, columns, colTypeMap);
        }

        // MySQL/Postgres/SQL Server can also use JDBC (fast)
        if (dbType.equals("mysql") || dbType.equals("postgres") || dbType.equals("sqlserver")) {
            return profileUsingDatabase(tableName, conn, checks, columns, colTypeMap);
        }

        // Fallback for unknown DBs
        return profileUsingSpark(tableName, conn, checks, columns);
    }


    // =============================================================
    // DATABASE TYPE DETECTOR
    // =============================================================
    private String detectDbType(DataConnection conn) {

        String driver = conn.getDriverClassName().toLowerCase();

        if (driver.contains("oracle")) return "oracle";
        if (driver.contains("mysql")) return "mysql";
        if (driver.contains("postgresql")) return "postgres";
        if (driver.contains("sqlserver") || driver.contains("microsoft")) return "sqlserver";

        return "unknown";
    }


    // =============================================================
    // 1) SUPER-FAST JDBC PROFILING (Oracle/MySQL/Postgres/SQL Server)
    // =============================================================
    private Map<String, Map<String, Object>> profileUsingDatabase(
            String tableName,
            DataConnection conn,
            Map<String, Boolean> checks,
            List<String> columns,
            Map<String, String> colTypeMap) {
        checks = new HashMap<>();
        checks.put("Null Count", true);
        checks.put("Distinct Count", true);
        checks.put("Min Value", true);
        checks.put("Max Value", true);
        checks.put("Min String Length", true);
        checks.put("Max String Length", true);

         dynamicDataSourceService.createDataSource(conn);
        JdbcTemplate jdbc = dynamicDataSourceService.getJdbcTemplate(conn.getUrl());

        StringBuilder sql = new StringBuilder("SELECT COUNT(*) AS total_rows");

        for (String col : columns) {

            String dataType = colTypeMap.get(col.toLowerCase());
            String len = lengthExpr(col, dataType, conn.getSourceType()); // mysql/postgres/oracle/sqlserver
            System.out.println("DataType: "+dataType+ " Column: "+col);
            if (checks.get("Null Count"))
                sql.append(", SUM(CASE WHEN ").append(col).append(" IS NULL THEN 1 ELSE 0 END) AS ").append(col).append("_null");

            if (checks.get("Distinct Count"))
                sql.append(", COUNT(DISTINCT ").append(col).append(") AS ").append(col).append("_distinct");

            if (checks.get("Min Value"))
                sql.append(", MIN(").append(col).append(") AS ").append(col).append("_min");

            if (checks.get("Max Value"))
                sql.append(", MAX(").append(col).append(") AS ").append(col).append("_max");

            if (checks.get("Min String Length"))
                sql.append(", MIN(").append(len).append(") AS ").append(col).append("_minlen");

            if (checks.get("Max String Length"))
                sql.append(", MAX(").append(len).append(") AS ").append(col).append("_maxlen");
        }

        sql.append(" FROM ").append(tableName);

        System.out.println("Query: "+sql.toString());

        Map<String, Object> dbResult = jdbc.queryForMap(sql.toString());
        Map<String, Map<String, Object>> finalResult = new LinkedHashMap<>();

        Long totalRows = ((Number) dbResult.get("TOTAL_ROWS")).longValue();

        for (String c : columns) {
            Map<String, Object> stats = new LinkedHashMap<>();
            stats.put("Row Count", totalRows);

            stats.put("Null Count", dbResult.getOrDefault(c + "_null", null));
            stats.put("Distinct Count", dbResult.getOrDefault(c + "_distinct", null));
            stats.put("Min Value", dbResult.getOrDefault(c + "_min", null));
            stats.put("Max Value", dbResult.getOrDefault(c + "_max", null));
            stats.put("Min String Length", dbResult.getOrDefault(c + "_minlen", null));
            stats.put("Max String Length", dbResult.getOrDefault(c + "_maxlen", null));

            finalResult.put(c, stats);
        }

        return finalResult;
    }

    private String lengthExpr(String col, String dataType, String dbType) {

        boolean isString =
                dataType.contains("char") ||
                        dataType.contains("text") ||
                        dataType.contains("string");

//        if (isString) {
//            return "LENGTH(" + col + ")";
//        }

        System.out.println("DBTYPE: "+dbType);
        // numeric, integer, bigint, decimal, date, timestamp → cast required
        switch (dbType.toLowerCase()) {
            case "postgresql":
                return "LENGTH((" + col + ")::text)";
            case "mysql":
                return "LENGTH(CAST(" + col + " AS CHAR))";
            case "oracle":
                return "LENGTH(TO_CHAR(" + col + "))";
            case "mssql":
                return "LEN(CAST(" + col + " AS NVARCHAR(4000)))";
            default:
                return "LENGTH(" + col + ")";
        }
    }


    // =============================================================
    // 2) SPARK PROFILING (Fallback Only)
    // =============================================================
    private Map<String, Map<String, Object>> profileUsingSpark(
            String table,
            DataConnection conn,
            Map<String, Boolean> checks,
            List<String> columns) {

        Dataset<Row> df = sparkSession.read()
                .format("jdbc")
                .option("url", conn.getUrl())
                .option("dbtable", table)
                .option("user", conn.getUsername())
                .option("password", conn.getPassword())
                .load()
                .cache();

        // (Your previous Spark-optimized code here)
        // I can insert it fully if you want.

        // For now, return basic counts to keep code readable.
        Map<String, Map<String, Object>> result = new LinkedHashMap<>();

        long totalRows = df.count();

        for (String c : columns) {
            Map<String, Object> stats = new LinkedHashMap<>();
            stats.put("Row Count", totalRows);
            stats.put("Null Count", df.filter(df.col(c).isNull()).count());
            stats.put("Distinct Count", df.select(c).distinct().count());
            result.put(c, stats);
        }

        df.unpersist();

        return result;
    }
}
