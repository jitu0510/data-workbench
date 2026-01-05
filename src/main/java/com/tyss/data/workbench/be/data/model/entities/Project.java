package com.tyss.data.workbench.be.data.model.entities;

import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.Set;

@EqualsAndHashCode(callSuper = true)
@Data
@Builder
@Document(collection = "projects")
public class Project extends BaseEntity {

    @Id
    private String projectId;
    private String projectName;
    private String projectDescription;
    private String projectType;
    private Set<DataConnection> dataConnections;

}
