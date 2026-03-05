package com.tyss.data.workbench.be.service.impl;

import com.tyss.data.workbench.be.data.model.dto.ApiResponse;
import com.tyss.data.workbench.be.data.model.dto.ResultStatus;
import com.tyss.data.workbench.be.data.model.entities.Result;
import com.tyss.data.workbench.be.data.model.entities.TestCase;
import com.tyss.data.workbench.be.repository.ResultRepository;
import com.tyss.data.workbench.be.service.ExecutionResultService;
import com.tyss.data.workbench.be.utils.ResponseUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Service
public class ExecutionResultServiceImpl implements ExecutionResultService {

    @Autowired
    private ResultRepository resultRepository;

    @Override
    public ResponseEntity<ApiResponse> getExecutionStatus(String executionId) {
        Optional optionalResult = resultRepository.findById(executionId);
        if(optionalResult.isPresent()){
            Result result = (Result)optionalResult.get();
            ResultStatus resultStatus = ResultStatus.builder()
                    .status(result.getStatus())
                    .executionStatus(result.getExecutionStatus())
                    .lastUpdatedOn(result.getLastUpdatedOn())
                    .build();
            if(result.getExecutionDuration() != null){
                resultStatus.setExecutionDuration(result.getExecutionDuration());
            }
            return new ResponseEntity(new ApiResponse(HttpStatus.OK, 200, resultStatus), HttpStatus.OK);

        }else{
            return new ResponseEntity(new ApiResponse(HttpStatus.BAD_REQUEST, 400, "ExecutionId: "+executionId +" is not valid"), HttpStatus.BAD_REQUEST);
        }
    }

    @Override
    public Result getExecutionResult(String executionId) {
        Optional optionalResult = resultRepository.findById(executionId);
        if(optionalResult.isPresent()){
            return (Result) optionalResult.get();
        }
        throw new RuntimeException("Invalid Execution Id: "+executionId);
    }

    @Override
    public ResponseEntity<ApiResponse> getAllExecutions(String projectId) {

        List<Result> results = resultRepository.findByProjectId(projectId);
        if (!results.isEmpty()) {
            Collections.reverse(results);
            return ResponseUtil.getOkResponse(results);
        }

        return ResponseUtil.getBadRequestResponse("Execution Results not found!");
    }
}
