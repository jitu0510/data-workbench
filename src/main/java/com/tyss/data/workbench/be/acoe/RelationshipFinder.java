package com.tyss.data.workbench.be.acoe;

import com.tyss.data.workbench.be.acoe.entity.ForeignKeyMetadata;
import com.tyss.data.workbench.be.acoe.entity.RelationshipNode;
import com.tyss.data.workbench.be.acoe.entity.TableRelationship;
import com.tyss.data.workbench.be.data.model.entities.DataConnection;
import com.tyss.data.workbench.be.service.DynamicDataSourceService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class RelationshipFinder {

    @Autowired
    private DynamicDataSourceService dynamicDataSourceService;

    // ============================================================================================
    // ONLY: find PARENTS of a given table (i.e., X depends on Y)
    // ============================================================================================
    public List<TableRelationship> getParentsOf(String tableName, String schema, DataConnection conn) {

        dynamicDataSourceService.createDataSource(conn);
        JdbcTemplate jdbc = dynamicDataSourceService.getJdbcTemplate(conn.getUrl());

        // Load FK metadata
        List<ForeignKeyMetadata> fkList = loadForeignKeys(jdbc, schema, conn.getDriverClassName());

        // Filter: ONLY rows where TABLE_NAME = child table (X)
        List<ForeignKeyMetadata> filtered = fkList.stream()
                .filter(fk -> fk.getTableName().equalsIgnoreCase(tableName))
                .collect(Collectors.toList());

        return buildRelationships(filtered);
    }


    public RelationshipNode getHierarchy(String rootTable,
                                         String schema,
                                         DataConnection conn) {

        Set<String> visited = new HashSet<>();
        return buildHierarchy(rootTable, schema, conn, visited);
    }

    private RelationshipNode buildHierarchy(String rootTable,
                                            String schema,
                                            DataConnection conn,
                                            Set<String> visited) {

        if (visited.contains(rootTable.toLowerCase())) {
            return RelationshipNode.builder()
                    .table(rootTable)
                    .fkColumns(List.of())
                    .children(List.of())
                    .build();
        }

        visited.add(rootTable.toLowerCase());

        List<TableRelationship> children =
                getChildrenOf(rootTable, schema, conn);

        List<RelationshipNode> childNodes = new ArrayList<>();

        for (TableRelationship rel : children) {

            childNodes.add(
                    RelationshipNode.builder()
                            .table(rel.getChildTable())
                            .fkColumns(rel.getColumnMappings())
                            .children(
                                    buildHierarchy(
                                            rel.getChildTable(),
                                            schema,
                                            conn,
                                            visited
                                    ).getChildren()
                            )
                            .build()
            );
        }

        return RelationshipNode.builder()
                .table(rootTable)
                .fkColumns(List.of())
                .children(childNodes)
                .build();
    }





    // ============================================================================================
    // ONLY: find CHILDREN of a given table (i.e., Y depends on X)
    // ============================================================================================
    public List<TableRelationship> getChildrenOf(String tableName, String schema, DataConnection conn) {

        dynamicDataSourceService.createDataSource(conn);
        JdbcTemplate jdbc = dynamicDataSourceService.getJdbcTemplate(conn.getUrl());

        // Load FK metadata
        List<ForeignKeyMetadata> fkList = loadForeignKeys(jdbc, schema, conn.getDriverClassName());

        // Filter: ONLY rows where REFERENCED_TABLE_NAME = parent table (X)
        List<ForeignKeyMetadata> filtered = fkList.stream()
                .filter(fk -> fk.getReferencedTableName().equalsIgnoreCase(tableName))
                .collect(Collectors.toList());

        return buildRelationships(filtered);
    }

    // ============================================================================================
    // INTERNAL: Convert FK rows → List<TableRelationship>
    // ============================================================================================
    private List<TableRelationship> buildRelationships(List<ForeignKeyMetadata> fkRows) {

        Map<String, List<ForeignKeyMetadata>> grouped =
                fkRows.stream().collect(Collectors.groupingBy(ForeignKeyMetadata::getConstraintName));

        List<TableRelationship> result = new ArrayList<>();

        for (String fkName : grouped.keySet()) {
            List<ForeignKeyMetadata> rows = grouped.get(fkName);
            ForeignKeyMetadata first = rows.get(0);

            result.add(
                    TableRelationship.builder()
                            .childTable(first.getTableName())
                            .parentTable(first.getReferencedTableName())
                            .columnMappings(
                                    rows.stream()
                                            .map(r -> TableRelationship.ColumnMapping.builder()
                                                    .childColumn(r.getColumnName())
                                                    .parentColumn(r.getReferencedColumnName())
                                                    .constraintName(r.getConstraintName())
                                                    .build()
                                            )
                                            .collect(Collectors.toList())
                            )
                            .build()
            );
        }

        return result;
    }

    // ============================================================================================
    // Load REAL FK metadata from DB (MySQL, PostgreSQL, Oracle)
    // ============================================================================================
    private List<ForeignKeyMetadata> loadForeignKeys(JdbcTemplate jdbc, String schema, String driver) {

        String sql;
        driver = driver.toLowerCase();

        if (driver.contains("mysql")) {
            sql = """
            SELECT 
                CONSTRAINT_NAME,
                TABLE_NAME,
                COLUMN_NAME,
                REFERENCED_TABLE_NAME,
                REFERENCED_COLUMN_NAME
            FROM INFORMATION_SCHEMA.KEY_COLUMN_USAGE
            WHERE TABLE_SCHEMA = ?
              AND REFERENCED_TABLE_NAME IS NOT NULL
        """;
        }
        else if (driver.contains("postgres")) {
            sql = """
            SELECT
                tc.constraint_name,
                tc.table_name,
                kcu.column_name,
                ccu.table_name AS referenced_table_name,
                ccu.column_name AS referenced_column_name
            FROM information_schema.table_constraints tc
            JOIN information_schema.key_column_usage kcu
                 ON tc.constraint_name = kcu.constraint_name
            JOIN information_schema.constraint_column_usage ccu
                 ON ccu.constraint_name = tc.constraint_name
            WHERE tc.constraint_type = 'FOREIGN KEY'
              AND tc.table_schema = ?
        """;
        }
        else if (driver.contains("oracle")) {
            sql = """
            SELECT
                a.constraint_name,
                a.table_name,
                acc.column_name,
                a_r.table_name AS referenced_table_name,
                acc_r.column_name AS referenced_column_name
            FROM all_constraints a
            JOIN all_constraints a_r
                ON a.r_constraint_name = a_r.constraint_name
            JOIN all_cons_columns acc
                ON a.constraint_name = acc.constraint_name
            JOIN all_cons_columns acc_r
                ON a.r_constraint_name = acc_r.constraint_name
                AND acc.position = acc_r.position
            WHERE a.constraint_type = 'R'
              AND a.owner = UPPER(?)
        """;
        }
        else if (driver.contains("sqlserver") || driver.contains("mssql")) {
            sql = """
            SELECT
                fk.name AS CONSTRAINT_NAME,
                tp.name AS TABLE_NAME,
                cp.name AS COLUMN_NAME,
                tr.name AS REFERENCED_TABLE_NAME,
                cr.name AS REFERENCED_COLUMN_NAME
            FROM sys.foreign_keys fk
            JOIN sys.foreign_key_columns fkc
                 ON fk.object_id = fkc.constraint_object_id
            JOIN sys.tables tp
                 ON fkc.parent_object_id = tp.object_id
            JOIN sys.columns cp
                 ON fkc.parent_object_id = cp.object_id
                AND fkc.parent_column_id = cp.column_id
            JOIN sys.tables tr
                 ON fkc.referenced_object_id = tr.object_id
            JOIN sys.columns cr
                 ON fkc.referenced_object_id = cr.object_id
                AND fkc.referenced_column_id = cr.column_id
            JOIN sys.schemas s
                 ON tp.schema_id = s.schema_id
            WHERE s.name = ?
        """;
        }
        else {
            throw new RuntimeException("Unsupported database: " + driver);
        }

        return jdbc.query(sql,
                (rs, i) -> new ForeignKeyMetadata(
                        rs.getString("CONSTRAINT_NAME"),
                        rs.getString("TABLE_NAME"),
                        rs.getString("COLUMN_NAME"),
                        rs.getString("REFERENCED_TABLE_NAME"),
                        rs.getString("REFERENCED_COLUMN_NAME")
                ),
                schema
        );
    }
}
