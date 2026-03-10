package com.tyss.data.workbench.be.service;

import com.tyss.data.workbench.be.data.model.dto.ApiResponse;
import com.tyss.data.workbench.be.data.model.entities.Result;
import org.springframework.http.ResponseEntity;

public interface ExecutionResultService {

    ResponseEntity getExecutionStatus(String executionId);
    Result getExecutionResult(String executionId);

    ResponseEntity<ApiResponse> getAllExecutions(String projectId);

    ResponseEntity<ApiResponse> deleteExecution(String projectId, String userId, String executionId);
}
