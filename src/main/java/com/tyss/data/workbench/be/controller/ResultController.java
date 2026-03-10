package com.tyss.data.workbench.be.controller;


import com.tyss.data.workbench.be.data.model.dto.ApiResponse;
import com.tyss.data.workbench.be.service.ExecutionResultService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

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

    @DeleteMapping("/delete-execution")
    public ResponseEntity<ApiResponse> deleteExecution(@RequestParam("projectId") String projectId,
                                                       @RequestParam("userId") String userId,
                                                       @RequestParam("executionId") String executionId){
        return executionResultService.deleteExecution(projectId, userId, executionId);
    }
}
