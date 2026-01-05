package com.tyss.data.workbench.be.dao;

import com.tyss.data.workbench.be.data.model.dto.ApiResponse;
import com.tyss.data.workbench.be.data.model.entities.Result;
import org.springframework.http.ResponseEntity;

public interface ResultDao {
    Result saveResult(Result result);

    Result findExecutionResultById(String executionId);
}
