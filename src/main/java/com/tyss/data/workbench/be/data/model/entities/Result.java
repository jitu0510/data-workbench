package com.tyss.data.workbench.be.data.model.entities;

import com.tyss.data.workbench.be.acoe.ComparisonSummary;
import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Map;

@Data
@Document("execution_results")
public class Result extends BaseEntity{

    @Id
    private String executionId;
    private String projectId;
    private String projectName;
    private String testCaseName;
    private String testCaseId;
    private Long executionDuration;
    private String type;
    private Map<String,Object> results;
    private String resultFileName;
    private String status;
    private String executionStatus;
    private ComparisonSummary summary;
    private String reportPath;
    @Indexed
    private Boolean isScheduled;

    private String timezone;

    private Instant scheduledAt;

    private String scheduledAtLocal;

    private String error;
}
