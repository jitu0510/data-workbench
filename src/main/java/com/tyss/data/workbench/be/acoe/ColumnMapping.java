package com.tyss.data.workbench.be.acoe;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class ColumnMapping {

    private String sourceColumnName;
    private String targetColumnName;
}
