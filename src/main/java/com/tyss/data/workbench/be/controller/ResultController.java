package com.tyss.data.workbench.be.controller;


import com.tyss.data.workbench.be.data.model.dto.ApiResponse;
import com.tyss.data.workbench.be.service.ExecutionResultService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/result")
public class ResultController {

    @Autowired
    private ExecutionResultService executionResultService;

    @GetMapping("/status")
    public ResponseEntity<ApiResponse> getStatusOfExecution(@RequestParam String executionId, @RequestParam String projectId){
        return executionResultService.getExecutionStatus(executionId);
    }

    @GetMapping("/all")
    public ResponseEntity<ApiResponse> getAllExecutions(@RequestParam String projectId){
        return executionResultService.getAllExecutions(projectId);
    }
}
