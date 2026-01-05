package com.tyss.data.workbench.be.service;

import com.tyss.data.workbench.be.data.model.dto.ApiResponse;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Map;


public interface DataService {
    ResponseEntity<ApiResponse> getColumnsBasedOnQuery(Map<String, Object> queries);
}
