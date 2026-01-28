package com.tyss.data.workbench.be.service;

import com.tyss.data.workbench.be.data.model.entities.DataConnection;

import javax.sql.DataSource;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

public interface JDBCService {
    boolean testConnection(DataConnection dataConnection);
    DataSource createDataSource(DataConnection dataConnection);
    String connectDatabase(DataConnection dataConnection);
    List<String> getAllSchemas(String connectionId);
    DataSource getDataSource(String connectionId);
    List<Map<String, Object>> fetchRows(DataSource dataSource, String schema, String table) throws SQLException;
    List<String> getAllTables(String connectionId, String schemaName, String dbName);
    List<Map<String, Object>> getAllColumns(String connectionId, String schemaName, String tableName);
    List<String> getPrimaryKeys(DataSource dataSource, String schema, String tableName) throws Exception;

    }
