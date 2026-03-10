package com.tyss.data.workbench.be.service.impl;

import com.tyss.data.workbench.be.dao.ProjectDao;
import com.tyss.data.workbench.be.dao.UserDao;
import com.tyss.data.workbench.be.data.model.dto.ApiResponse;
import com.tyss.data.workbench.be.data.model.dto.ResultStatus;
import com.tyss.data.workbench.be.data.model.entities.Project;
import com.tyss.data.workbench.be.data.model.entities.Result;
import com.tyss.data.workbench.be.data.model.entities.TestCase;
import com.tyss.data.workbench.be.data.model.entities.User;
import com.tyss.data.workbench.be.repository.ResultRepository;
import com.tyss.data.workbench.be.service.AmazonClientService;
import com.tyss.data.workbench.be.service.ExecutionResultService;
import com.tyss.data.workbench.be.utils.Constants;
import com.tyss.data.workbench.be.utils.ResponseUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Service
public class ExecutionResultServiceImpl implements ExecutionResultService {

    @Autowired
    private ResultRepository resultRepository;

    @Autowired
    private UserDao userDao;

    @Autowired
    private ProjectDao projectDao;

    @Autowired
    private AmazonClientService amazonClientService;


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

    @Override
    public ResponseEntity<ApiResponse> deleteExecution(String projectId, String userId, String executionId) {
        User user = userDao.findUserByUserId(userId);
        if(user.getRole().equals("ADMIN")){
            Project project = projectDao.getProject(projectId);
            Optional<Result> optionalResult = resultRepository.findById(executionId);
            if(optionalResult.isPresent()){
                Result result = optionalResult.get();
                if(!result.getProjectId().equals(projectId)){
                    throw new RuntimeException("Invalid projectId: "+projectId);
                }
                if(result.getStatus().equals(Constants.RUNNING)){
                    throw new RuntimeException("Running Executions cannot be deleted");
                }
                if(Objects.nonNull(result.getReportPath()))
                    amazonClientService.deleteFile(result.getReportPath());
                resultRepository.delete(result);
                return ResponseEntity.ok(new ApiResponse(HttpStatus.NO_CONTENT,204,"Execution with executionId "+executionId+" deleted successfully"));
            }else{
                throw new RuntimeException("ExecutionId: "+executionId + " is not valid");
            }

        }else{
            throw new RuntimeException("You are not authorized to perform this operation");
        }

    }
}
