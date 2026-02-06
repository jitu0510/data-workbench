package com.tyss.data.workbench.be.data.model.entities;

import lombok.Data;

import java.util.Map;

@Data
public class DataConnection extends BaseEntity {

    // Basic connection info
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

    // =============================
    // SSL + Security Configuration
    // =============================

    /**
     * Enable or disable SSL for this connection
     */
    private Boolean sslEnabled;

    /**
     * SSL mode:
     * DISABLED, PREFERRED, REQUIRED, VERIFY_CA, VERIFY_IDENTITY
     */
    private String sslMode;

    /**
     * PEM certificates (for MySQL / PostgreSQL)
     */
    private String sslCaS3Path;       // CA certificate
    private String sslCertS3Path;     // Client certificate
    private String sslKeyS3Path;      // Client private key
    private String sslKeyPassword;      // Optional if key is encrypted

    /**
     * Truststore / Keystore (Java enterprise security)
     * Useful for Spring Boot, corporate security policies, cloud DBs.
     */
    private String trustStorePath;
    private String trustStorePassword;

    private String keyStorePath;
    private String keyStorePassword;

    /**
     * Additional optional parameters (timeout, flags)
     */
    private Boolean allowPublicKeyRetrieval;
    private Map<String, Object> extraParams;
}

