package com.tyss.data.workbench.be.service.impl;

import com.tyss.data.workbench.be.data.model.entities.DataConnection;
import com.tyss.data.workbench.be.service.JDBCService;
import com.tyss.data.workbench.be.utils.Constants;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.*;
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

        if (Constants.ORACLE.equals(sourceType)) {
            dataSource.setUrl("jdbc:oracle:thin:@//" +
                    dataConnection.getServer() + ":" +
                    dataConnection.getPort() + "/" +
                    dataConnection.getDatabaseName());
        } else if (Constants.SNOWFLAKE.equals(sourceType)) {
            // Snowflake JDBC URL format
            dataSource.setUrl("jdbc:snowflake://" + dataConnection.getServer() +
                    ".snowflakecomputing.com/?warehouse=" + dataConnection.getWarehouse() +
                    "&db=" + dataConnection.getDatabaseName() +
                    "&schema=" + dataConnection.getSchema() +
                    "&user=" + dataConnection.getUsername() +
                    "&password" + dataConnection.getPassword());
        }else if (Constants.MS_SQL.equals(sourceType)) {
            dataSource.setUrl("jdbc:sqlserver://" +
                    dataConnection.getServer() + ":" +
                    dataConnection.getPort() +
                    ";databaseName=" + dataConnection.getDatabaseName() +
                    ";encrypt=true;trustServerCertificate=true");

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

    public List<Map<String, Object>> fetchRows(DataSource ds, String table, String pkColumn) throws SQLException {

        List<Map<String, Object>> list = new ArrayList<>();

        String query = "SELECT * FROM " + table + " ORDER BY " + pkColumn;

        try (Connection con = ds.getConnection();
             PreparedStatement ps = con.prepareStatement(query);
             ResultSet rs = ps.executeQuery()) {

            ResultSetMetaData meta = rs.getMetaData();
            int colCount = meta.getColumnCount();

            while (rs.next()) {
                LinkedHashMap<String, Object> row = new LinkedHashMap<>();

                for (int i = 1; i <= colCount; i++) {
                    row.put(meta.getColumnName(i), rs.getObject(i));
                }

                list.add(row);
            }
        }

        return list;
    }

    public List<String> getPrimaryKeys(DataSource dataSource, String databaseName, String tableName) throws Exception {

        List<String> primaryKeys = new ArrayList<>();

        try (Connection connection = dataSource.getConnection()) {

            DatabaseMetaData metaData = connection.getMetaData();

            String product = metaData.getDatabaseProductName().toLowerCase();

            String catalog = null;
            String schema = null;

            if (product.contains("mysql")) {
                catalog = databaseName;
            }
            else if (product.contains("postgres")) {
                schema = "public";
            }
            else if (product.contains("oracle")) {
                catalog = databaseName.toUpperCase();
            }
            else if (product.contains("sql server")) {
                catalog = databaseName;
                schema = "dbo";
            }
            System.out.println(product);
            System.out.println(catalog+" "+schema);

            try (ResultSet rs = metaData.getPrimaryKeys(catalog, schema, tableName)) {

                while (rs.next()) {
                    primaryKeys.add(rs.getString("COLUMN_NAME"));
                }
            }
        }

        return primaryKeys;
    }





    @Override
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

    @Override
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

            } else if (databaseProductName.contains("snowflake")) {

                tables = metaData.getTables(dbName, schemaName, "%", new String[]{"TABLE"});

            } else if (databaseProductName.contains("microsoft sql server")) {

                tables = metaData.getTables(dbName, schemaName, "%", new String[]{"TABLE"});

            } else {

                // MySQL / Oracle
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

            String catalog = null;
            String schema = schemaName;
            String table = tableName;

            if (dbName.contains("mysql")) {
                catalog = schemaName;
                schema = null;
            }

            else if (dbName.contains("postgresql")) {
                catalog = null;
                schema = schemaName;
            }

            else if (dbName.contains("microsoft sql server")) {
                catalog = connection.getCatalog();
                schema = (schemaName == null || schemaName.isBlank()) ? "dbo" : schemaName;
            }

            else if (dbName.contains("oracle")) {
                schema = schemaName.toUpperCase();
                table = tableName.toUpperCase();
            }

            ResultSet columns = metaData.getColumns(catalog, schema, table, null);
            ResultSet primaryKeys = metaData.getPrimaryKeys(catalog, schema, table);
            ResultSet uniqueConstraints = metaData.getIndexInfo(catalog, schema, table, true, false);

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