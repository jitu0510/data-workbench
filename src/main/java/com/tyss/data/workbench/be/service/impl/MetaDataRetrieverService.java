package com.tyss.data.workbench.be.service.impl;

import com.tyss.data.workbench.be.data.model.entities.DataConnection;
import com.tyss.data.workbench.be.service.DynamicDataSourceService;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class MetaDataRetrieverService {

    private final DynamicDataSourceService dynamicDataSourceService;

    // ==========================================================
    // PUBLIC APIs
    // ==========================================================
    public List<Map<String, Object>> getTableMetadata(
            String schemaName,
            String tableName,
            DataConnection sourceDetails) {

        dynamicDataSourceService.createDataSource(sourceDetails);
        JdbcTemplate jdbcTemplate =
                dynamicDataSourceService.getJdbcTemplate(sourceDetails.getUrl());

        String dbType = detectDbType(sourceDetails);

        switch (dbType) {
            case "mysql":
            case "postgres":
                return queryForMySqlOrPostgres(jdbcTemplate, schemaName, tableName);

            case "oracle":
                return queryForOracle(jdbcTemplate, schemaName, tableName);

            case "sqlserver":
                return queryForSqlServer(jdbcTemplate, schemaName, tableName);

            default:
                throw new RuntimeException("Unsupported database type: " + dbType);
        }
    }


    public List<String> getPrimaryKey(
            String schemaName,
            String tableName,
            DataConnection sourceDetails) {

        JdbcTemplate jdbcTemplate =
                dynamicDataSourceService.getJdbcTemplate(sourceDetails.getUrl());

        String dbType = detectDbType(sourceDetails);

        switch (dbType) {
            case "mysql":
            case "postgres":
                return pkForMySqlOrPostgres(jdbcTemplate, schemaName, tableName);

            case "oracle":
                return pkForOracle(jdbcTemplate, schemaName, tableName);

            case "sqlserver":
                return pkForSqlServer(jdbcTemplate, schemaName, tableName);

            default:
                throw new RuntimeException("Unsupported database type: " + dbType);
        }
    }


    // ==========================================================
    // DB TYPE DETECTION
    // ==========================================================
    private String detectDbType(DataConnection conn) {
        String driver = conn.getDriverClassName().toLowerCase();

        if (driver.contains("mysql")) return "mysql";
        if (driver.contains("postgresql")) return "postgres";
        if (driver.contains("oracle")) return "oracle";
        if (driver.contains("sqlserver") || driver.contains("microsoft")) return "sqlserver";

        throw new RuntimeException("Unsupported database type: " + driver);
    }

    // ==========================================================
    // MYSQL & POSTGRESQUEL METADATA QUERY
    // ==========================================================
    private List<Map<String, Object>> queryForMySqlOrPostgres(
            JdbcTemplate jdbcTemplate, String schemaName, String tableName) {

        String query = """
            SELECT 
                column_name,
                is_nullable,
                data_type,
                character_maximum_length,
                numeric_precision,
                numeric_scale
            FROM information_schema.columns
            WHERE table_schema = ?
              AND table_name = ?
            ORDER BY ordinal_position
        """;

        return jdbcTemplate.queryForList(query, schemaName, tableName);
    }

    // ==========================================================
    // ORACLE METADATA QUERY
    // ==========================================================
    private List<Map<String, Object>> queryForOracle(
            JdbcTemplate jdbcTemplate, String schemaName, String tableName) {

        schemaName = schemaName.toUpperCase();
        tableName = tableName.toUpperCase();

        String query = """
            SELECT 
                column_name,
                nullable AS is_nullable,
                data_type,
                data_length AS character_maximum_length,
                data_precision AS numeric_precision,
                data_scale AS numeric_scale
            FROM all_tab_columns
            WHERE owner = ?
              AND table_name = ?
            ORDER BY column_id
        """;

        return jdbcTemplate.queryForList(query, schemaName, tableName);
    }

    // ==========================================================
    // SQL SERVER METADATA QUERY
    // ==========================================================
    private List<Map<String, Object>> queryForSqlServer(
            JdbcTemplate jdbcTemplate, String schemaName, String tableName) {

        String query = """
            SELECT 
                COLUMN_NAME AS column_name,
                IS_NULLABLE AS is_nullable,
                DATA_TYPE AS data_type,
                CHARACTER_MAXIMUM_LENGTH AS character_maximum_length,
                NUMERIC_PRECISION AS numeric_precision,
                NUMERIC_SCALE AS numeric_scale
            FROM INFORMATION_SCHEMA.COLUMNS
            WHERE TABLE_SCHEMA = ?
              AND TABLE_NAME = ?
            ORDER BY ORDINAL_POSITION
        """;

        return jdbcTemplate.queryForList(query, schemaName, tableName);
    }


    // ==========================================================
    // PRIMARY KEY (MYSQL & POSTGRES)
    // ==========================================================
    private List<String> pkForMySqlOrPostgres(
            JdbcTemplate jdbcTemplate, String schemaName, String tableName) {

        String sql = """
            SELECT kcu.column_name
            FROM information_schema.table_constraints tc
            JOIN information_schema.key_column_usage kcu
                 ON tc.constraint_name = kcu.constraint_name
                AND tc.table_schema = kcu.table_schema
            WHERE tc.table_schema = ?
              AND tc.table_name = ?
              AND tc.constraint_type = 'PRIMARY KEY'
            ORDER BY kcu.ordinal_position
        """;

        return jdbcTemplate.queryForList(sql, String.class, schemaName, tableName);
    }


    // ==========================================================
    // PRIMARY KEY (ORACLE)
    // ==========================================================
    private List<String> pkForOracle(
            JdbcTemplate jdbcTemplate, String schemaName, String tableName) {

        schemaName = schemaName.toUpperCase();
        tableName = tableName.toUpperCase();

        String sql = """
            SELECT cols.column_name
            FROM all_constraints cons
            JOIN all_cons_columns cols
                 ON cons.constraint_name = cols.constraint_name
                AND cons.owner = cols.owner
            WHERE cons.constraint_type = 'P'
              AND cons.owner = ?
              AND cons.table_name = ?
            ORDER BY cols.position
        """;

        return jdbcTemplate.queryForList(sql, String.class, schemaName, tableName);
    }


    // ==========================================================
    // PRIMARY KEY (SQL SERVER)
    // ==========================================================
    private List<String> pkForSqlServer(
            JdbcTemplate jdbcTemplate, String schemaName, String tableName) {

        String sql = """
            SELECT COLUMN_NAME
            FROM INFORMATION_SCHEMA.KEY_COLUMN_USAGE
            WHERE TABLE_SCHEMA = ?
              AND TABLE_NAME = ?
            ORDER BY ORDINAL_POSITION
        """;

        return jdbcTemplate.queryForList(sql, String.class, schemaName, tableName);
    }
}
