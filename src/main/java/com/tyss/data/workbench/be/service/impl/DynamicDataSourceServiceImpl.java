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
    private final Map<String, DataSource> dataSourceMap = new HashMap<>();
    @Override
    public DataSource createDataSource(DataConnection details) {
        System.out.println("Storing Key: [" + details.getUrl() + "]");
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(details.getUrl());
        config.setUsername(details.getUsername());
        config.setPassword(details.getPassword());
        config.setDriverClassName(details.getDriverClassName());

        HikariDataSource dataSource = new HikariDataSource(config);
        dataSourceMap.put(details.getUrl(), dataSource);
        return dataSource;
    }
    @Override
    public JdbcTemplate getJdbcTemplate(String url) {
        System.out.println("Requesting Key: [" + url + "]");
        DataSource dataSource = dataSourceMap.get(url);
        if (dataSource == null) {
            throw new RuntimeException("Data source not found for URL: " + url);
        }
        return new JdbcTemplate(dataSource);
    }
}
