package com.tyss.data.workbench.be.data.model.entities;

import lombok.Data;

import java.util.Map;

@Data
public class DataConnection extends BaseEntity {

    private String connectionId;
    private String connectionName;
    private String driverClassName;
    private String server;
    private Integer port;
    private String databaseName;
    private String warehouse;
    private String schema;
    private String role;
    private String username;
    private String password;
    private String sourceType;
    private String url;

    // SSL Configuration
    private SslConfiguration sslConfiguration;

    // Flexible properties for DB-specific parameters
    private Map<String, String> additionalProperties;

}
