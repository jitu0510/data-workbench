package com.tyss.data.workbench.be.service;

import org.springframework.http.ResponseEntity;

public interface ExecutionResultService {

    ResponseEntity getExecutionStatus(String executionId);
}
