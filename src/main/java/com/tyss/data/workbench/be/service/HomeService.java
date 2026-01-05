package com.tyss.data.workbench.be.service;

import com.tyss.data.workbench.be.data.model.dto.ApiResponse;
import org.springframework.http.ResponseEntity;

import java.time.LocalDate;

public interface HomeService {
    ResponseEntity<ApiResponse> getStatistics(LocalDate startDate, LocalDate endDate, String projectId);

    ResponseEntity<ApiResponse> getRecentActivities(String projectId);
}
