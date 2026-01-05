package com.tyss.data.workbench.be.service;

import com.tyss.data.workbench.be.data.model.entities.DataConnection;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;

public interface DynamicDataSourceService {

    public DataSource createDataSource(DataConnection details);
    public JdbcTemplate getJdbcTemplate(String url);
}
