package com.tyss.data.workbench.be.data.model.entities;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.tyss.data.workbench.be.acoe.entity.ColumnQualityRule;
import com.tyss.data.workbench.be.data.model.dto.FactDto;
import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
public class DataQuality {

    private List<String> columnNames;
    private MetaData metaData;
    private MetaData statics;
    private MetaData dataProfile;
    private Boolean relationship;

    private Map<String, Boolean> aggregate;
    private List<FactDto> expectedValue;
    private Map<String, ColumnQualityRule> rules;

    @Data
    public static class MetaData {
        private List<String> columnNames;
    }
}


