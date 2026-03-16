package com.tyss.data.workbench.be.service.impl;

import com.tyss.data.workbench.be.data.model.entities.DataConnection;
import com.tyss.data.workbench.be.service.DynamicDataSourceService;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.util.HashMap;
import java.util.Map;
@Service
public class DynamicDataSourceServiceImpl implements DynamicDataSourceService {

    // Thread-safe
    private final Map<String, HikariDataSource> dataSourceMap = new java.util.concurrent.ConcurrentHashMap<>();

    @Override
    public DataSource createDataSource(DataConnection details) {

        return dataSourceMap.computeIfAbsent(details.getUrl(), url -> {

            System.out.println("Creating NEW datasource for: " + url);

            HikariConfig config = new HikariConfig();
            config.setJdbcUrl(details.getUrl());
            config.setUsername(details.getUsername());
            config.setPassword(details.getPassword());
            config.setDriverClassName(details.getDriverClassName());

            // Apply SQL Server specific properties only
            if (details.getDriverClassName().contains("sqlserver")) {
                config.addDataSourceProperty("encrypt", "true");
                config.addDataSourceProperty("trustServerCertificate", "true");
            }

            // IMPORTANT SETTINGS
            config.setMaximumPoolSize(5);   // limit pool
            config.setMinimumIdle(1);
            config.setIdleTimeout(30000);
            config.setConnectionTimeout(20000);
            config.setMaxLifetime(600000);

            return new HikariDataSource(config);
        });
    }

    @Override
    public JdbcTemplate getJdbcTemplate(String url) {

        HikariDataSource dataSource = dataSourceMap.get(url);

        if (dataSource == null) {
            throw new RuntimeException("Data source not found for URL: " + url);
        }

        return new JdbcTemplate(dataSource);
    }

    // Optional: close datasource when deleting connection
    public void closeDataSource(String url) {
        HikariDataSource ds = dataSourceMap.remove(url);
        if (ds != null) {
            ds.close();
        }
    }
}

