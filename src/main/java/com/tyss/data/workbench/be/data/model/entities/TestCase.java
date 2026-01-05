package com.tyss.data.workbench.be.data.model.entities;

import lombok.Data;
import lombok.EqualsAndHashCode;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.List;
import java.util.Map;

@EqualsAndHashCode(callSuper = true)
@Data
@Document("testcases")
public class TestCase extends BaseEntity{

    @Id
    private String id;
    private String projectId;
    private String userId;
    private String type;
    private String name;
    private String description;
    private Map<String, Object> parameters;
    private DataComparatorCheck dataComparator;
    private DataQuality dataQuality;

}
