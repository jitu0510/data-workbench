package com.tyss.data.workbench.be.controller;


import com.fasterxml.jackson.databind.ObjectMapper;
import com.tyss.data.workbench.be.data.model.dto.ApiResponse;
import com.tyss.data.workbench.be.data.model.dto.TestCaseDto;
import com.tyss.data.workbench.be.service.HomeService;
import com.tyss.data.workbench.be.service.TestCaseService;
import com.tyss.data.workbench.be.utils.MappingFileUtil;
import com.tyss.data.workbench.be.utils.MappingValidationUtil;
import com.tyss.data.workbench.be.utils.ResponseUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/testcase")
public class TestCaseController {

    private final TestCaseService testCaseService;
    private final ObjectMapper objectMapper;



    @PostMapping("/execute")
    public ResponseEntity<ApiResponse> executeTestCase(@RequestBody Map<String, Object> testCaseDtoMap) {
        try {
            TestCaseDto testCaseDto = objectMapper.convertValue(testCaseDtoMap, TestCaseDto.class);
            return testCaseService.exectueTestCase(testCaseDto);
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseUtil.getBadRequestResponse(e.getMessage());
        }
    }

    @GetMapping("/download/{fileName}")
    public ResponseEntity<InputStreamResource> downloadFile(@PathVariable String fileName) throws IOException {
        return testCaseService.downloadFile(fileName);
    }

    @PostMapping("/save")
    public ResponseEntity<ApiResponse> saveTestCase(@RequestBody Map<String, Object> testCaseDtoMap) {
        System.out.println("testCaseDtoMap "+testCaseDtoMap);
        try {
            TestCaseDto testCaseDto = objectMapper.convertValue(testCaseDtoMap, TestCaseDto.class);
            System.out.println(testCaseDto);
            return testCaseService.saveTestCase(testCaseDto);
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseUtil.getBadRequestResponse(e.getMessage());
        }
    }

    @PostMapping("/mapping-file/save")
    public ResponseEntity saveMappingTestCase(@RequestBody Map<String, Object> testCaseDtoMap, @RequestParam String projectId, @RequestParam String fileId) throws Exception {

        return testCaseService.saveMappingTestCase(testCaseDtoMap, projectId, fileId);
    }

    @PostMapping("/executeTestCase")
    public ResponseEntity<ApiResponse> execute(@RequestParam String testCaseId, @RequestParam String userId) {
       return testCaseService.executeAsynchronously(testCaseId, userId);
    }

    @PostMapping("/executeAsync")
    public ResponseEntity<ApiResponse> executeAsync(@RequestParam String testCaseId, @RequestParam String userId) {
        return testCaseService.executeAsync(testCaseId, userId);
    }

    @PostMapping("/schedule-execution")
    public ResponseEntity<ApiResponse> scheduleExecution(@RequestParam String testCaseId, @RequestParam String userId, @RequestParam String scheduledAt, @RequestParam String timezone) {
        return testCaseService.scheduleExecution(testCaseId, userId, scheduledAt, timezone);
    }

    @GetMapping
    public ResponseEntity<ApiResponse> getAllTestCases(@RequestParam String testCaseType, @RequestParam String projectId) {
        return testCaseService.getAllTestCases(testCaseType, projectId);
    }


    @GetMapping("/results")
    public ResponseEntity<ApiResponse> getTestCaseResult(@RequestParam String testCaseId) {
        return testCaseService.getTestCaseResult(testCaseId);
    }

    @GetMapping("/{testCaseId}")
    public ResponseEntity<ApiResponse> getTestCase(@PathVariable String testCaseId) {
        return testCaseService.getTestCase(testCaseId);
    }

    @DeleteMapping
    public ResponseEntity<ApiResponse> deleteTestCase(@RequestParam String testCaseId) {
        return testCaseService.deleteTestCase(testCaseId);
    }

    @GetMapping("/executionStatus")
    public ResponseEntity<ApiResponse> getExecutionStatus(@RequestParam List<String> executionIds) {
        return testCaseService.getExecutionStatus(executionIds);
    }

    @GetMapping("/getResult")
    public ResponseEntity<ApiResponse> getResult(@RequestParam String executionId) {
        return testCaseService.getExecutionResult(executionId);
    }

    @GetMapping("/download")
    public ResponseEntity<InputStreamResource> downloadResultFile(@RequestParam String executionId) throws IOException {
        return testCaseService.downloadResultFile(executionId);
    }

}
