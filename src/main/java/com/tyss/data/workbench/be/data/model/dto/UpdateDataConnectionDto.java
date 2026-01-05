package com.tyss.data.workbench.be.data.model.dto;

import lombok.Data;

@Data
public class UpdateDataConnectionDto {
    private String connectionName;
    private String server;
    private Integer port;
    private String databaseName;
    private String username;
    private String password;
}
