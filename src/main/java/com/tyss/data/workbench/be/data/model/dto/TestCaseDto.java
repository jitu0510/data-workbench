package com.tyss.data.workbench.be.data.model.dto;

import com.tyss.data.workbench.be.data.model.entities.DataComparatorCheck;
import com.tyss.data.workbench.be.data.model.entities.DataQuality;
import lombok.Data;
import java.util.Map;

@Data
public class TestCaseDto {

    private String projectId;
    private String userId;
    private String type;
    private String name;
    private String description;
    private Map<String, Object> parameters;
    private DataComparatorCheck dataComparator;
    private DataQuality dataQuality;
}
