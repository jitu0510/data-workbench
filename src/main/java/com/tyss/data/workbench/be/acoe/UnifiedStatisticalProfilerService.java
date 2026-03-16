package com.tyss.data.workbench.be.acoe;

import com.tyss.data.workbench.be.data.model.entities.DataConnection;
import com.tyss.data.workbench.be.service.DynamicDataSourceService;
import lombok.RequiredArgsConstructor;
import org.apache.spark.sql.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Date;
import java.util.*;

import static org.apache.spark.sql.functions.*;

@Service
@RequiredArgsConstructor
public class UnifiedStatisticalProfilerService {

    private final DynamicDataSourceService dynamicDataSourceService;
    private final SparkSession sparkSession;

    private DataConnection connection;

    // =====================================================================
    // PUBLIC MAIN ENTRY
    // =====================================================================
     public Map<String, Map<String, Object>> computeStatistics(
            String tableName,
            List<Map<String, Object>> metadata,
            DataConnection conn) {

        this.connection = conn;
        dynamicDataSourceService.createDataSource(conn);
        JdbcTemplate jdbc = dynamicDataSourceService.getJdbcTemplate(conn.getUrl());
        String dbType = detectDbType(conn);

        Map<String, Map<String, Object>> result = new LinkedHashMap<>();

        for (Map<String, Object> meta : metadata) {

            String col = normalize(meta.get("column_name"));
            String dataType = normalize(meta.get("data_type"));

            Map<String, Object> colStats = new LinkedHashMap<>();
            colStats.put("Data Type", dataType);

            try {

                // ============================================================
                // ORACLE
                // ============================================================
                if (dbType.equals("oracle")) {

                    if (isNumeric(dataType)) {
                        result.put(col, computeOracleNumericStats(jdbc, tableName, col));
                        continue;
                    }
                    if (isString(dataType)) {
                        result.put(col, computeOracleStringStats(jdbc, tableName, col));
                        continue;
                    }
                    if (isDate(dataType)) {
                        result.put(col, computeOracleDateStats(jdbc, tableName, col));
                        continue;
                    }
                }

                // ============================================================
                // SQL SERVER
                // ============================================================
                else if (dbType.equals("sqlserver") || dbType.equals("mssql")) {

                    if (isNumeric(dataType)) {
                        result.put(col, computeSqlServerNumericStats(jdbc, tableName, col));
                        continue;
                    }
                    if (isString(dataType)) {
                        result.put(col, computeSqlServerStringStats(jdbc, tableName, col));
                        continue;
                    }
                    if (isDate(dataType)) {
                        result.put(col, computeSqlServerDateStats(jdbc, tableName, col));
                        continue;
                    }
                }

                // ============================================================
                // GENERIC (MYSQL / POSTGRES)
                // ============================================================
                else if (isNumeric(dataType)) {
                    result.put(col, computeNumericStats(dbType, jdbc, tableName, col));
                }
                else if (isString(dataType)) {
                    result.put(col, computeStringStats(dbType, jdbc, tableName, col));
                }
                else if (isDate(dataType)) {
                    result.put(col, computeDateStats(dbType, jdbc, tableName, col));
                }
                else {
                    Map<String, Object> unsupported = new LinkedHashMap<>();
                    unsupported.put("Data Type", dataType);
                    unsupported.put("Message", "Statistics not applicable");
                    result.put(col, unsupported);
                }

            } catch (Exception ex) {
                ex.printStackTrace();
            }
        }

        return result;
    }

    private Double computeOraclePercentile(
            JdbcTemplate jdbc,
            String table,
            String col,
            double pct
    ) {
        String sql = """
        SELECT value FROM (
            SELECT %1$s AS value,
                   ROW_NUMBER() OVER (ORDER BY %1$s) AS rn,
                   COUNT(*) OVER () AS total
            FROM %2$s SAMPLE(10)
            WHERE %1$s IS NOT NULL
        )
        WHERE rn = CEIL(total * ?)
        FETCH FIRST 1 ROW ONLY
    """.formatted(col, table);

        try {
            return jdbc.queryForObject(sql, Double.class, pct);
        } catch (Exception e) {
            return null;
        }
    }

    private Map<String, Object> computeOracleNumericStats(
            JdbcTemplate jdbc,
            String table,
            String col
    ) {
        // basic numeric stats
        String sql = """
        SELECT
            MIN(%1$s) AS min_val,
            MAX(%1$s) AS max_val,
            AVG(%1$s) AS mean_val,
            SUM(%1$s) AS sum_val,
            STDDEV(%1$s) AS stddev_val,
            VARIANCE(%1$s) AS variance_val
        FROM %2$s
    """.formatted(col, table);

        Map<String, Object> base = jdbc.queryForMap(sql);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("Min", base.get("MIN_VAL"));
        out.put("Max", base.get("MAX_VAL"));
        out.put("Mean", base.get("MEAN_VAL"));
        out.put("Sum", base.get("SUM_VAL"));
        out.put("StdDev", base.get("STDDEV_VAL"));
        out.put("Variance", base.get("VARIANCE_VAL"));

        // percentiles (sample-based)
        out.put("P10", computeOraclePercentile(jdbc, table, col, 0.10));
        out.put("P25", computeOraclePercentile(jdbc, table, col, 0.25));
        out.put("P50", computeOraclePercentile(jdbc, table, col, 0.50));
        out.put("P75", computeOraclePercentile(jdbc, table, col, 0.75));
        out.put("P90", computeOraclePercentile(jdbc, table, col, 0.90));

        // range
        try {
            double min = Double.parseDouble(base.get("MIN_VAL").toString());
            double max = Double.parseDouble(base.get("MAX_VAL").toString());
            out.put("Range", max - min);
        } catch (Exception e) {
            out.put("Range", null);
        }

        return out;
    }

    private Map<String, Object> computeSqlServerNumericStats(JdbcTemplate jdbc, String table, String col) {

        String sql = String.format("""
        SELECT
            COUNT(*) AS total_rows,
            COUNT(%s) AS non_null_rows,
            COUNT(*) - COUNT(%s) AS null_rows,
            COUNT(DISTINCT %s) AS distinct_count,
            MIN(%s) AS min_value,
            MAX(%s) AS max_value,
            AVG(CAST(%s AS FLOAT)) AS avg_value
        FROM %s
    """, col, col, col, col, col, col, table);

        return jdbc.queryForMap(sql);
    }

    private Map<String, Object> computeSqlServerStringStats(JdbcTemplate jdbc, String table, String col) {

        String sql = """
        SELECT
            COUNT(*) AS total_rows,
            COUNT(%s) AS non_null_rows,
            COUNT(*) - COUNT(%s) AS null_rows,
            COUNT(DISTINCT %s) AS distinct_count,
            MIN(LEN(%s)) AS min_length,
            MAX(LEN(%s)) AS max_length
        FROM %s
    """.formatted(col, col, col, col, col, table);

        return jdbc.queryForMap(sql);
    }
    private Map<String, Object> computeSqlServerDateStats(JdbcTemplate jdbc, String table, String col) {

        String sql = String.format("""
        SELECT
            COUNT(*) AS total_rows,
            COUNT(%s) AS non_null_rows,
            COUNT(*) - COUNT(%s) AS null_rows,
            MIN(%s) AS min_date,
            MAX(%s) AS max_date,
            DATEDIFF(DAY, MIN(%s), MAX(%s)) AS date_range_days
        FROM %s
    """, col, col, col, col, col, col, table);

        return jdbc.queryForMap(sql);
    }


    private Map<String, Object> computeOracleStringStats(
            JdbcTemplate jdbc,
            String table,
            String col
    ) {
        Map<String, Object> out = new LinkedHashMap<>();

        // Length stats
        String lenSql = """
        SELECT
            MIN(LENGTH(%1$s)) AS min_len,
            MAX(LENGTH(%1$s)) AS max_len,
            AVG(LENGTH(%1$s)) AS avg_len
        FROM %2$s
    """.formatted(col, table);

        Map<String, Object> len = jdbc.queryForMap(lenSql);

        out.put("Min Length", len.get("MIN_LEN"));
        out.put("Max Length", len.get("MAX_LEN"));
        out.put("Avg Length", len.get("AVG_LEN"));

        // MODE (fast)
        String modeSql = """
        SELECT value FROM (
            SELECT %1$s AS value,
                   COUNT(*) AS cnt,
                   RANK() OVER (ORDER BY COUNT(*) DESC) AS rnk
            FROM %2$s
            GROUP BY %1$s
        )
        WHERE rnk = 1
        FETCH FIRST 1 ROW ONLY
    """.formatted(col, table);

        try {
            Map<String, Object> mode = jdbc.queryForMap(modeSql);
            out.put("Mode", mode.get("VALUE"));
        } catch (Exception e) {
            out.put("Mode", null);
        }

        return out;
    }



    private Object findOracleStringMode(
            JdbcTemplate jdbc,
            String schema,
            String table,
            String col
    ) {
        String modeSql = """
        SELECT endpoint_actual_value AS value
        FROM all_tab_histograms
        WHERE owner = ?
          AND table_name = ?
          AND column_name = ?
        ORDER BY endpoint_number
        FETCH FIRST 1 ROW ONLY
    """;

        try {
            Map<String, Object> r = jdbc.queryForMap(
                    modeSql, schema.toUpperCase(), table.toUpperCase(), col.toUpperCase());
            return r.get("VALUE");
        } catch (Exception e) {
            return null;
        }
    }


    private Map<String, Object> computeOracleDateStats(
            JdbcTemplate jdbc,
            String table,
            String col
    ) {
        Map<String, Object> out = new LinkedHashMap<>();

        // Min / Max / Range
        String minMaxSql = """
        SELECT
            MIN(%1$s) AS min_date,
            MAX(%1$s) AS max_date
        FROM %2$s
    """.formatted(col, table);

        Map<String, Object> r = jdbc.queryForMap(minMaxSql);

        Object min = r.get("MIN_DATE");
        Object max = r.get("MAX_DATE");

        out.put("Min Date", min);
        out.put("Max Date", max);

        if (min != null && max != null) {
            long diff = (((java.sql.Timestamp) max).getTime()
                    - ((java.sql.Timestamp) min).getTime())
                    / (1000L * 60 * 60 * 24);
            out.put("Range (Days)", diff);
        }

        // Median
        String medianSql = """
        SELECT APPROX_MEDIAN(%1$s) AS med
        FROM %2$s
    """.formatted(col, table);

        Map<String, Object> med = jdbc.queryForMap(medianSql);
        out.put("Median Date", med.get("MED"));

        // Mode
        String modeSql = """
        SELECT value FROM (
            SELECT %1$s AS value,
                   COUNT(*) AS cnt,
                   RANK() OVER (ORDER BY COUNT(*) DESC) AS rnk
            FROM %2$s
            GROUP BY %1$s
        )
        WHERE rnk = 1
        FETCH FIRST 1 ROW ONLY
    """.formatted(col, table);

        try {
            Map<String, Object> mode = jdbc.queryForMap(modeSql);
            out.put("Mode Date", mode.get("VALUE"));
        } catch (Exception e) {
            out.put("Mode Date", null);
        }

        return out;
    }
    // =====================================================================
    // DB TYPE DETECTOR
    // =====================================================================
    private String detectDbType(DataConnection conn) {
        String dr = conn.getDriverClassName().toLowerCase();

        if (dr.contains("oracle")) return "oracle";
        if (dr.contains("mysql")) return "mysql";
        if (dr.contains("postgresql")) return "postgres";
        if (dr.contains("sqlserver") || dr.contains("microsoft")) return "sqlserver";

        return "unknown";
    }


    // =====================================================================
    // TYPE CHECKS
    // =====================================================================
    private boolean isNumeric(String t) {
        t = t.toLowerCase();
        return t.contains("int")
                || t.contains("number")
                || t.contains("decimal")
                || t.contains("numeric")
                || t.contains("float")
                || t.contains("double");
    }

    private boolean isString(String t) {
        t = t.toLowerCase();
        return t.contains("char")
                || t.contains("text")
                || t.contains("clob");
    }

    private boolean isDate(String t) {
        t = t.toLowerCase();
        return t.contains("date")
                || t.contains("timestamp")
                || t.contains("datetime");
    }


    // =====================================================================
    // NUMERIC STATS (DB-SPECIFIC SQL)
    // =====================================================================
    private Map<String, Object> computeNumericStats(String db, JdbcTemplate jdbc, String table, String col) {

        String sql = switch (db) {
            case "oracle" -> """
                SELECT
                    MIN(%s) AS min,
                    MAX(%s) AS max,
                    AVG(%s) AS mean,
                    SUM(%s) AS sum,
                    STDDEV(%s) AS stddev,
                    VARIANCE(%s) AS variance
                FROM %s
            """.formatted(col, col, col, col, col, col, table);

            case "mysql", "postgres" -> """
                SELECT
                    MIN(%s) AS min,
                    MAX(%s) AS max,
                    AVG(%s) AS mean,
                    SUM(%s) AS sum,
                    STDDEV(%s) AS stddev,
                    VARIANCE(%s) AS variance
                FROM %s
            """.formatted(col, col, col, col, col, col, table);

            case "sqlserver" -> """
                SELECT
                    MIN(%s) AS min,
                    MAX(%s) AS max,
                    AVG(%s) AS mean,
                    SUM(%s) AS sum,
                    STDEV(%s) AS stddev,
                    VAR(%s) AS variance
                FROM %s
            """.formatted(col, col, col, col, col, col, table);

            default -> throw new RuntimeException("DB not supported");
        };

        Map<String, Object> stats = jdbc.queryForMap(sql);

        // Add percentiles using Spark fallback for precision
        Map<String, Object> percentiles = computeNumericPercentiles(table, col);
        stats.putAll(percentiles);

        Double min = toDouble(stats.get("min"));
        Double max = toDouble(stats.get("max"));
        if (min != null && max != null) {
            stats.put("Range", max - min);
        }

        return stats;
    }


    // =====================================================================
    // NUMERIC PERCENTILES (SPARK)
    // =====================================================================
    private Map<String, Object> computeNumericPercentiles(String table, String col) {

        Dataset<Row> df = readSpark(table,this.connection);

        double[] pct = {0.10, 0.25, 0.50, 0.75, 0.90};
        double[] vals = df.stat().approxQuantile(col, pct, 0.01);

        Map<String, Object> map = new LinkedHashMap<>();
        map.put("P10", vals[0]);
        map.put("P25", vals[1]);
        map.put("P50", vals[2]); // MEDIAN
        map.put("P75", vals[3]);
        map.put("P90", vals[4]);

        return map;
    }


    // =====================================================================
    // STRING STATS
    // =====================================================================
    private Map<String, Object> computeStringStats(String db, JdbcTemplate jdbc, String table, String col) {

        Map<String, Object> stats = new LinkedHashMap<>();

        // Length-based stats using SQL LENGTH()
        String sql = """
            SELECT 
                MIN(LENGTH(%s)) AS min_len,
                MAX(LENGTH(%s)) AS max_len,
                AVG(LENGTH(%s)) AS avg_len
            FROM %s
        """.formatted(col, col, col, table);

        Map<String, Object> res = jdbc.queryForMap(sql);
        stats.put("Min Length", res.get("min_len"));
        stats.put("Max Length", res.get("max_len"));
        stats.put("Avg Length", res.get("avg_len"));

        // Mode (most frequent string)

        String modeSql = buildModeQuery(db, table, col);

        try {
            Map<String, Object> mode = jdbc.queryForMap(modeSql);
            stats.put("Mode", mode.get("VALUE")); // Oracle returns uppercase
        } catch (Exception e) {
            stats.put("Mode", null);
        }


        return stats;
    }

    private String buildModeQuery(String db, String table, String col) {

        return switch (db) {

            case "oracle" -> """
            SELECT value FROM (
                SELECT %s AS value, COUNT(*) AS cnt
                FROM %s
                GROUP BY %s
                ORDER BY cnt DESC
            ) WHERE ROWNUM = 1
        """.formatted(col, table, col);

            case "mysql", "postgres" -> """
            SELECT %s AS value
            FROM %s
            GROUP BY %s
            ORDER BY COUNT(*) DESC
            LIMIT 1
        """.formatted(col, table, col);

            case "sqlserver" -> """
            SELECT TOP 1 %s AS value
            FROM %s
            GROUP BY %s
            ORDER BY COUNT(*) DESC
        """.formatted(col, table, col);

            default -> throw new RuntimeException("Unsupported DB for MODE query");
        };
    }



    // =====================================================================
    // DATE STATS (Option A)
    // =====================================================================
    private Map<String, Object> computeDateStats(String db, JdbcTemplate jdbc, String table, String col) {

        String sql = """
            SELECT
                MIN(%s) AS min_date,
                MAX(%s) AS max_date
            FROM %s
        """.formatted(col, col, table);

        Map<String, Object> map = jdbc.queryForMap(sql);

        // Fallback to Spark for median + mode
        Dataset<Row> df = readSpark(table, this.connection);
        Dataset<Row> cleaned = df.filter(col(col).isNotNull());

        List<Object> sorted = cleaned
                .select(col(col))
                .sort(col(col).asc())
                .limit(1000000) // prevent huge dataset
                .toJavaRDD()
                .map(r -> r.get(0))
                .collect();

        map.put("Median Date", computeMedianDate(sorted));
        map.put("Mode Date", computeModeDate(sorted));

        Date min = toDate(map.get("min_date"));
        Date max = toDate(map.get("max_date"));

        if (min != null && max != null) {
            long range = (max.getTime() - min.getTime()) / (1000 * 60 * 60 * 24);
            map.put("Range", range);
        }

        return map;
    }


    // =====================================================================
    // SPARK FALLBACK
    // =====================================================================
    private Map<String, Object> computeUsingSpark(String table, String col) {

        Dataset<Row> df = readSpark(table, this.connection);

        Map<String, Object> stats = new LinkedHashMap<>();

        stats.put("Min", df.agg(min(col)).first().get(0));
        stats.put("Max", df.agg(max(col)).first().get(0));
        stats.put("Mean", df.agg(avg(col)).first().get(0));

        return stats;
    }


    // =====================================================================
    // UTILS
    // =====================================================================
    private Dataset<Row> readSpark(String table, DataConnection conn) {

        return sparkSession.read()
                .format("jdbc")
                .option("url", conn.getUrl())
                .option("dbtable", table)
                .option("user", conn.getUsername())
                .option("password", conn.getPassword())
                .option("driver", conn.getDriverClassName())
                .load();
    }


    private Double toDouble(Object o) {
        if (o == null) return null;
        return Double.parseDouble(o.toString());
    }

    private Date toDate(Object o) {
        if (o instanceof Date d) return d;
        if (o instanceof java.sql.Timestamp t) return new Date(t.getTime());
        return null;
    }

    private String normalize(Object o) {
        return o == null ? "" : o.toString();
    }

    private Date computeMedianDate(List<Object> values) {
        if (values.isEmpty()) return null;
        int size = values.size();
        if (size % 2 == 1) return toDate(values.get(size / 2));
        long t1 = toDate(values.get(size / 2 - 1)).getTime();
        long t2 = toDate(values.get(size / 2)).getTime();
        return new Date((t1 + t2) / 2);
    }

    private Date computeModeDate(List<Object> values) {
        if (values.isEmpty()) return null;

        Map<Long, Integer> freq = new HashMap<>();
        for (Object v : values) {
            long ts = toDate(v).getTime();
            freq.put(ts, freq.getOrDefault(ts, 0) + 1);
        }

        long best = -1;
        int max = 0;
        for (var e : freq.entrySet()) {
            if (e.getValue() > max) {
                max = e.getValue();
                best = e.getKey();
            }
        }
        return new Date(best);
    }

}

