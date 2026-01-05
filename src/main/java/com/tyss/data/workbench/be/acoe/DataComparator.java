package com.tyss.data.workbench.be.acoe;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.util.List;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class DataComparator {

    private List<ColumnMapping> mappingList;

    private String sourceQuery;
    private String targetQuery;
}
