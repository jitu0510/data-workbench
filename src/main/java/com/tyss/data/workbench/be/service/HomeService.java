package com.tyss.data.workbench.be.service;

import com.tyss.data.workbench.be.data.model.dto.ApiResponse;
import org.springframework.http.ResponseEntity;

import java.time.LocalDate;
import java.util.Map;

public interface HomeService {
    ResponseEntity<ApiResponse> getStatistics(LocalDate startDate, LocalDate endDate, String projectId);

    ResponseEntity<ApiResponse> getRecentActivities(String projectId);

    ResponseEntity<ApiResponse> getExecutionStatistics(LocalDate startDate, LocalDate endDate, String projectId);


    ResponseEntity<ApiResponse> getExecutionSummary(
            LocalDate startDate,
            LocalDate endDate,
            String projectId
    );
}
