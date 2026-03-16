package com.tyss.data.workbench.be.acoe;


import com.tyss.data.workbench.be.acoe.entity.ColumnMeta;
import com.tyss.data.workbench.be.acoe.entity.TableRelationship;
import com.tyss.data.workbench.be.data.model.entities.DataConnection;
import com.tyss.data.workbench.be.service.DynamicDataSourceService;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class FullMetaDataRetrieverService {

    private final DynamicDataSourceService dynamicDataSourceService;

    // ================================================================
    // PUBLIC API
    // ================================================================

    public List<Map<String, Object>> getFullTableMetadata(
            String schemaName,
            String tableName,
            DataConnection conn) {

        System.out.println(schemaName+" "+tableName+" "+conn);
         dynamicDataSourceService.createDataSource(conn);
        JdbcTemplate jdbc = dynamicDataSourceService.getJdbcTemplate(conn.getUrl());
        String db = detectDbType(conn);

        return switch (db) {
            case "oracle" -> getOracleMetadata(jdbc, schemaName, tableName);
            case "mysql" -> getMySQLMetadata(jdbc, schemaName, tableName);
            case "postgres" -> getPostgresMetadata(jdbc, schemaName, tableName);
            case "sqlserver" -> getSqlServerMetadata(jdbc, schemaName, tableName);
            default -> throw new RuntimeException("Unsupported DB type: " + db);
        };
    }

    // ================================================================
    // DB TYPE DETECTOR
    // ================================================================
    private String detectDbType(DataConnection conn) {
        String drv = conn.getDriverClassName().toLowerCase();

        if (drv.contains("oracle")) return "oracle";
        if (drv.contains("mysql")) return "mysql";
        if (drv.contains("postgresql")) return "postgres";
        if (drv.contains("sqlserver") || drv.contains("microsoft")) return "sqlserver";

        return "unknown";
    }

    // ================================================================
    // ORACLE METADATA
    // ================================================================
    private List<Map<String, Object>> getOracleMetadata(
            JdbcTemplate jdbc, String schema, String table) {

        schema = schema.toUpperCase();
        table = table.toUpperCase();

        String sql = """
                    SELECT
                                col.column_name,
                                col.data_type,
                                col.data_length AS char_length,
                                col.data_precision,
                                col.data_scale,
                                col.nullable AS is_nullable,
                                col.data_default AS column_default,
                                com.comments AS column_comment,
                            
                                -- Check if PRIMARY KEY
                                (
                                    SELECT CASE WHEN COUNT(*) > 0 THEN 'YES' ELSE 'NO' END
                                    FROM all_constraints cons
                                    JOIN all_cons_columns ccol
                                      ON cons.constraint_name = ccol.constraint_name
                                     AND cons.owner = ccol.owner
                                    WHERE cons.constraint_type = 'P'
                                      AND cons.owner = col.owner
                                      AND cons.table_name = col.table_name
                                      AND ccol.column_name = col.column_name
                                ) AS is_primary_key,
                            
                                -- Treat PK as UNIQUE too
                                (
                                    SELECT CASE WHEN COUNT(*) > 0 THEN 'YES' ELSE 'NO' END
                                    FROM all_constraints cons
                                    JOIN all_cons_columns ccol
                                      ON cons.constraint_name = ccol.constraint_name
                                     AND cons.owner = ccol.owner
                                    WHERE cons.constraint_type IN ('P','U')   -- ✔ PK and UNIQUE both treated as unique
                                      AND cons.owner = col.owner
                                      AND cons.table_name = col.table_name
                                      AND ccol.column_name = col.column_name
                                ) AS is_unique
                            
                            FROM all_tab_columns col
                            LEFT JOIN all_col_comments com
                              ON col.owner = com.owner
                             AND col.table_name = com.table_name
                             AND col.column_name = com.column_name
                            WHERE col.owner = ?
                              AND col.table_name = ?
                            ORDER BY col.column_id;
                            
                """;

        return jdbc.queryForList(sql, schema, table);
    }

    // ================================================================
    // MYSQL METADATA
    // ================================================================
    private List<Map<String, Object>> getMySQLMetadata(
            JdbcTemplate jdbc, String schema, String table) {

        String sql = """
                    SELECT
                                column_name,
                                data_type,
                                is_nullable,
                                character_maximum_length AS char_length,
                                numeric_precision,
                                numeric_scale,
                                column_default,
                                column_comment,
                                collation_name,
                                extra,
                                CASE WHEN column_key = 'PRI' THEN 'YES' ELSE 'NO' END AS is_primary_key,
                                CASE WHEN column_key IN ('PRI', 'UNI') THEN 'YES' ELSE 'NO' END AS is_unique
                            FROM information_schema.columns
                            WHERE\s
                                table_schema = ?
                                AND table_name = ?
                            ORDER BY ordinal_position;
                """;

        return jdbc.queryForList(sql, schema, table);
    }

    // ================================================================
    // POSTGRES METADATA
    // ================================================================
    private List<Map<String, Object>> getPostgresMetadata(
            JdbcTemplate jdbc, String schema, String table) {

        String sql = """
                    SELECT
                                c.column_name,
                                c.data_type,
                                c.is_nullable,
                                c.character_maximum_length AS char_length,
                                c.numeric_precision,
                                c.numeric_scale,
                                c.column_default,
                                c.collation_name,
                                pgd.description AS column_comment,
                                CASE WHEN tc.constraint_type = 'PRIMARY KEY' THEN 'YES' ELSE 'NO' END AS is_primary_key,
                                CASE\s
                                    WHEN tc.constraint_type IN ('PRIMARY KEY', 'UNIQUE') THEN 'YES'\s
                                    ELSE 'NO'\s
                                END AS is_unique
                            FROM information_schema.columns c
                            LEFT JOIN pg_catalog.pg_statio_all_tables st
                                   ON st.relname = c.table_name
                            LEFT JOIN pg_catalog.pg_description pgd
                                   ON pgd.objoid = st.relid
                                  AND pgd.objsubid = c.ordinal_position
                            LEFT JOIN information_schema.key_column_usage kcu
                                   ON c.column_name = kcu.column_name
                                  AND c.table_name = kcu.table_name
                                  AND c.table_schema = kcu.table_schema
                            LEFT JOIN information_schema.table_constraints tc
                                   ON tc.constraint_name = kcu.constraint_name
                                  AND tc.table_name = c.table_name
                                  AND tc.table_schema = c.table_schema
                            WHERE c.table_schema = ?
                              AND c.table_name = ?
                            ORDER BY c.ordinal_position;
                            
                """;

        return jdbc.queryForList(sql, schema, table);
    }

    // ================================================================
    // SQL SERVER METADATA
    // ================================================================
    private List<Map<String, Object>> getSqlServerMetadata(
            JdbcTemplate jdbc, String schema, String table) {

        System.out.println("SQL Server executing");
        String sql = """
            SELECT
                c.COLUMN_NAME AS column_name,
                c.DATA_TYPE AS data_type,
                c.IS_NULLABLE AS is_nullable,
                c.CHARACTER_MAXIMUM_LENGTH AS char_length,
                c.NUMERIC_PRECISION AS numeric_precision,
                c.NUMERIC_SCALE AS numeric_scale,
                c.COLUMN_DEFAULT AS column_default,
                c.COLLATION_NAME AS collation_name,
                prop.value AS column_comment,
                CASE WHEN pk.COLUMN_NAME IS NOT NULL THEN 'YES' ELSE 'NO' END AS is_primary_key,
                CASE WHEN uq.COLUMN_NAME IS NOT NULL THEN 'YES' ELSE 'NO' END AS is_unique
            FROM INFORMATION_SCHEMA.COLUMNS c
            LEFT JOIN sys.columns sc
                 ON object_id(c.TABLE_SCHEMA + '.' + c.TABLE_NAME) = sc.object_id
                AND sc.name = c.COLUMN_NAME
            LEFT JOIN sys.extended_properties prop
                 ON sc.object_id = prop.major_id
                AND sc.column_id = prop.minor_id
                AND prop.name = 'MS_Description'
            LEFT JOIN (
                  SELECT COLUMN_NAME
                  FROM INFORMATION_SCHEMA.KEY_COLUMN_USAGE
                  WHERE TABLE_SCHEMA = ?
                    AND TABLE_NAME = ?
                    AND CONSTRAINT_NAME LIKE 'PK%'
            ) pk
                ON pk.COLUMN_NAME = c.COLUMN_NAME
            LEFT JOIN (
                  SELECT COLUMN_NAME
                  FROM INFORMATION_SCHEMA.KEY_COLUMN_USAGE
                  WHERE TABLE_SCHEMA = ?
                    AND TABLE_NAME = ?
                    AND CONSTRAINT_NAME LIKE 'UQ%'
            ) uq
                ON uq.COLUMN_NAME = c.COLUMN_NAME
            WHERE c.TABLE_SCHEMA = ?
              AND c.TABLE_NAME = ?
            ORDER BY c.ORDINAL_POSITION
        """;

        return jdbc.queryForList(sql, schema, table, schema, table, schema, table);
    }
}
