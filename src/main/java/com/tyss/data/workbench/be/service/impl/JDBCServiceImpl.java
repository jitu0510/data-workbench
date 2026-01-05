package com.tyss.data.workbench.be.service.impl;

import com.tyss.data.workbench.be.data.model.entities.DataConnection;
import com.tyss.data.workbench.be.service.JDBCService;
import jakarta.annotation.PostConstruct;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Service
public class JDBCServiceImpl implements JDBCService {

    private final ConcurrentHashMap<String, DataSource> dataSourceMap = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, LocalDateTime> accessTimeMap = new ConcurrentHashMap<>();
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);

    @PostConstruct
    public void scheduleDataSourceCleanup() {
        scheduler.scheduleAtFixedRate(() -> {
            LocalDateTime now = LocalDateTime.now();
            accessTimeMap.forEach((connectionId, lastAccessTime) -> {
                if (lastAccessTime.plusMinutes(30).isBefore(now)) {
                    removeDataSource(connectionId);
                }
            });
        }, 30, 30, TimeUnit.MINUTES);
    }

    public DataSource createDataSource(DataConnection dataConnection) {
        DriverManagerDataSource dataSource = new DriverManagerDataSource();
        dataSource.setDriverClassName(dataConnection.getDriverClassName());

        String sourceType = dataConnection.getSourceType().toLowerCase();

        if ("oracle".equals(sourceType)) {
            dataSource.setUrl("jdbc:oracle:thin:@//" +
                    dataConnection.getServer() + ":" +
                    dataConnection.getPort() + "/" +
                    dataConnection.getDatabaseName());
        } else if ("snowflake".equals(sourceType)) {
            // Snowflake JDBC URL format
            dataSource.setUrl("jdbc:snowflake://" + dataConnection.getServer() +
                    ".snowflakecomputing.com/?warehouse=" + dataConnection.getWarehouse() +
                    "&db=" + dataConnection.getDatabaseName() +
                    "&schema=" + dataConnection.getSchema() +
                    "&user=" + dataConnection.getUsername() +
                    "&password" + dataConnection.getPassword());
        } else {
            dataSource.setUrl("jdbc:" + dataConnection.getSourceType() + "://" +
                    dataConnection.getServer() + ":" +
                    dataConnection.getPort() + "/" +
                    dataConnection.getDatabaseName());
        }

        dataSource.setUsername(dataConnection.getUsername());
        dataSource.setPassword(dataConnection.getPassword());

        return dataSource;
    }


    public boolean testConnection(DataConnection dataConnection) {
        DataSource dataSource = createDataSource(dataConnection);
        try (Connection connection = dataSource.getConnection()) {
            return connection.isValid(5);
        } catch (SQLException e) {
            return false;
        }
    }

    public String connectDatabase(DataConnection dataConnection) {
        if (testConnection(dataConnection)) {
            DataSource dataSource = createDataSource(dataConnection);
            String connectionId = dataConnection.getConnectionId();
            dataSourceMap.put(connectionId, dataSource);
            accessTimeMap.put(connectionId, LocalDateTime.now());
            return dataConnection.getDatabaseName() + " connected";
        } else {
            throw new IllegalArgumentException("Failed to connect to database: " + dataConnection.getDatabaseName());
        }
    }

    public DataSource getDataSource(String connectionId) {
        if (dataSourceMap.containsKey(connectionId)) {
            accessTimeMap.put(connectionId, LocalDateTime.now());
            return dataSourceMap.get(connectionId);
        }
        return null;
    }

    public void removeDataSource(String connectionId) {
        dataSourceMap.remove(connectionId);
        accessTimeMap.remove(connectionId);
    }

    public List<String> getAllSchemas(String connectionId) {
        accessTimeMap.put(connectionId, LocalDateTime.now());
        DataSource dataSource = dataSourceMap.get(connectionId);
        if (Objects.isNull(dataSource)) {
            throw new IllegalArgumentException("No database connection found for: " + connectionId);
        }
        return getSchemaNames(dataSource);
    }

    private List<String> getSchemaNames(DataSource dataSource) {
        List<String> names = new ArrayList<>();

        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData metaData = connection.getMetaData();
            String databaseProductName = metaData.getDatabaseProductName().toLowerCase();

            try (ResultSet schemas = metaData.getSchemas()) {
                while (schemas.next()) {
                    names.add(schemas.getString("TABLE_SCHEM"));  // standard column name
                }
            }

            // Optional fallback for DBs that us e catalogs (like MySQL)
            if (names.isEmpty()) {
                try (ResultSet catalogs = metaData.getCatalogs()) {
                    while (catalogs.next()) {
                        names.add(catalogs.getString(1));
                    }
                }
            }

        } catch (SQLException e) {
            throw new RuntimeException("Error retrieving schema or database names", e);
        }

        return names;
    }


    public List<String> getAllTables(String connectionId, String schemaName, String dbName) {
        accessTimeMap.put(connectionId, LocalDateTime.now());
        DataSource dataSource = dataSourceMap.get(connectionId);
        if (Objects.isNull(dataSource)) {
            throw new IllegalArgumentException("No database connection found for: " + connectionId);
        }
        return getTableNames(dataSource, schemaName, dbName);
    }

    private List<String> getTableNames(DataSource dataSource, String schemaName, String dbName) {
        List<String> tableNames = new ArrayList<>();
        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData metaData = connection.getMetaData();
            String databaseProductName = metaData.getDatabaseProductName().toLowerCase();
            ResultSet tables;
            if (databaseProductName.contains("postgresql")) {
                tables = metaData.getTables(null, schemaName, "%", new String[]{"TABLE"});
            }
            else if (databaseProductName.contains("snowflake")) {
               //Change it later
                tables = metaData.getTables(dbName, schemaName, "%", new String[]{"TABLE"});

            }else {
                tables = metaData.getTables(schemaName, null, "%", new String[]{"TABLE"});
            }
            while (tables.next()) {
                tableNames.add(tables.getString("TABLE_NAME"));
            }
        } catch (SQLException e) {
            throw new NoSuchElementException("Error retrieving table names", e);
        }
        return tableNames;
    }

    public List<Map<String, Object>> getAllColumns(String connectionId, String schemaName, String tableName) {
        accessTimeMap.put(connectionId, LocalDateTime.now());
        DataSource dataSource = dataSourceMap.get(connectionId);
        if (Objects.isNull(dataSource)) {
            throw new IllegalArgumentException("No database connection found for: " + connectionId);
        }
        return getColumnNames(dataSource, schemaName, tableName);
    }

    private List<Map<String, Object>> getColumnNames(DataSource dataSource, String schemaName, String tableName) {
        List<Map<String, Object>> columnDetails = new ArrayList<>();

        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData metaData = connection.getMetaData();
            String dbName = metaData.getDatabaseProductName().toLowerCase();

            ResultSet columns;
            ResultSet primaryKeys;
            ResultSet uniqueConstraints;

            if (dbName.contains("postgresql")) {
                columns = metaData.getColumns(null, schemaName, tableName, null);
                primaryKeys = metaData.getPrimaryKeys(null, schemaName, tableName);
                uniqueConstraints = metaData.getIndexInfo(null, schemaName, tableName, true, false);
            } else {
                columns = metaData.getColumns(null, schemaName.toUpperCase(), tableName.toUpperCase(), null);
                primaryKeys = metaData.getPrimaryKeys(null, schemaName.toUpperCase(), tableName.toUpperCase());
                uniqueConstraints = metaData.getIndexInfo(null, schemaName.toUpperCase(), tableName.toUpperCase(), true, false);
            }

            Set<String> pkColumns = new HashSet<>();
            Set<String> uniqueColumns = new HashSet<>();

            while (primaryKeys.next()) {
                pkColumns.add(primaryKeys.getString("COLUMN_NAME"));
            }

            while (uniqueConstraints.next()) {
                String colName = uniqueConstraints.getString("COLUMN_NAME");
                if (colName != null) uniqueColumns.add(colName);
            }

            while (columns.next()) {
                Map<String, Object> col = new HashMap<>();
                String columnName = columns.getString("COLUMN_NAME");

                col.put("name", columnName);
                col.put("type", columns.getString("TYPE_NAME"));
                col.put("size", columns.getInt("COLUMN_SIZE"));
                col.put("precision", columns.getInt("DECIMAL_DIGITS"));
                col.put("isNullable", "YES".equals(columns.getString("IS_NULLABLE")));
                col.put("isAutoIncrement", "YES".equals(columns.getString("IS_AUTOINCREMENT")));
                col.put("primaryKey", pkColumns.contains(columnName));
                col.put("unique", uniqueColumns.contains(columnName));

                columnDetails.add(col);
            }

        } catch (SQLException e) {
            throw new NoSuchElementException("Error retrieving table details", e);
        }

        return columnDetails;
    }

}
