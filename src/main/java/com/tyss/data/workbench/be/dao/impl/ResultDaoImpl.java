package com.tyss.data.workbench.be.dao.impl;

import com.tyss.data.workbench.be.dao.ResultDao;
import com.tyss.data.workbench.be.data.model.dto.ApiResponse;
import com.tyss.data.workbench.be.data.model.entities.Result;
import com.tyss.data.workbench.be.repository.ResultRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class ResultDaoImpl implements ResultDao {

    private final ResultRepository resultRepository;
    @Override
    public Result saveResult(Result result) {
        return resultRepository.save(result);
    }

    @Override
    public Result findExecutionResultById(String executionId) {
        return resultRepository.findById(executionId).orElse(null);
    }


}
