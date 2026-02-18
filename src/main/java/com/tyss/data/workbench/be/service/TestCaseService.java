package com.tyss.data.workbench.be.service;

import com.tyss.data.workbench.be.data.model.dto.ApiResponse;
import com.tyss.data.workbench.be.data.model.dto.TestCaseDto;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ResponseEntity;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.List;
import java.util.Map;

public interface TestCaseService {

    ResponseEntity<ApiResponse> executeAsync(String testCaseId, String userId);
    ResponseEntity<ApiResponse> scheduleExecution(
            String testCaseId,
            String userId,
            String scheduledAt
    );
    ResponseEntity<ApiResponse> exectueTestCase(TestCaseDto testCaseDto) throws Exception;

    ResponseEntity<InputStreamResource> downloadFile(String fileName) throws IOException;

    ResponseEntity<ApiResponse> saveTestCase(TestCaseDto testCaseDto);

    ResponseEntity<ApiResponse> execute(String tescaseId, String userId) throws Exception;

    ResponseEntity<ApiResponse> executeSynchronously(String tescaseId, String userId);

    ResponseEntity<ApiResponse> executeAsynchronously(String testCaseId, String userId);

    ResponseEntity<ApiResponse> getTestCaseResult(String testCaseId);

    ResponseEntity<ApiResponse> getAllTestCases(String testCaseType, String projectId);

    ResponseEntity<ApiResponse> getTestCase(String testCaseId);

    ResponseEntity<ApiResponse> deleteTestCase(String testCaseId);

    ResponseEntity<ApiResponse> getExecutionStatus(List<String> executionIds);

    ResponseEntity<ApiResponse> getExecutionResult(String executionId);

    ResponseEntity<InputStreamResource> downloadResultFile(String executionId) throws IOException;

    ResponseEntity saveMappingTestCase(Map<String, Object> testCaseDtoMap, String projectId, String fileId) throws Exception;
}
