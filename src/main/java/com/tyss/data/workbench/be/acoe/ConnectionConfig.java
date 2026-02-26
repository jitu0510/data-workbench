package com.tyss.data.workbench.be.acoe;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class ConnectionConfig {

    private String connectionId;
    private String connectionName;

    private String driverClassName;
    private String url;
    private String username;
    private String password;

    private String sourceType;

    private String databaseName;

    private Boolean file;

    private String fileType; //for File
    private String fileName; //for File
    private String fileId;

    private String collectionName; //for mongodb
}

