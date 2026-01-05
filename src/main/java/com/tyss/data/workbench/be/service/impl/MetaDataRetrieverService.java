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

    public List<Map<String, Object>> getTableMetadata(String tableName, DataConnection sourceDetails) {

        DataSource dataSource = dynamicDataSourceService.createDataSource(sourceDetails);
        JdbcTemplate jdbcTemplate = dynamicDataSourceService.getJdbcTemplate(sourceDetails.getUrl());

        String query = "SELECT column_name, is_nullable, data_type, character_maximum_length, numeric_precision, numeric_scale " +
                "FROM information_schema.columns " +
                "WHERE table_name = ?";
        return jdbcTemplate.queryForList(query, tableName);
    }

    public List<Map<String, Object>> getPrimaryKey(String tableName, String dataSourceUrl) {
        JdbcTemplate jdbcTemplate = dynamicDataSourceService.getJdbcTemplate(dataSourceUrl);

        String query = "SELECT kcu.column_name " +
                "FROM information_schema.table_constraints tc " +
                "JOIN information_schema.key_column_usage kcu " +
                "ON tc.constraint_name = kcu.constraint_name " +
                "WHERE tc.table_name = ? AND tc.constraint_type = 'PRIMARY KEY'";
        return jdbcTemplate.queryForList(query, tableName);
    }
}
