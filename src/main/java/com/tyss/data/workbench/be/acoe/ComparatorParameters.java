package com.tyss.data.workbench.be.acoe;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.util.List;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class ComparatorParameters {

    private ConnectionConfig sourceConnection;
    private ConnectionConfig targetConnection;

    private String sourceSchema;
    private String targetSchema;

    private String sourceTable;
    private String targetTable;

    private String sourcePrimaryKey;
    private String targetPrimaryKey;

    private List<String> compareType;
}

