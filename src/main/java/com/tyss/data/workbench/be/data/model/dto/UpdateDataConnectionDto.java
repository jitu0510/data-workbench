package com.tyss.data.workbench.be.data.model.dto;

import com.tyss.data.workbench.be.data.model.entities.SslConfiguration;
import lombok.Data;

import java.util.Map;

@Data
public class UpdateDataConnectionDto {
    private String connectionName;
    private String server;
    private Integer port;
    private String databaseName;
    private String username;
    private String password;

    // SSL Configuration
    private SslConfiguration sslConfiguration;

    // Flexible properties for DB-specific parameters
    private Map<String, String> additionalProperties;
}
