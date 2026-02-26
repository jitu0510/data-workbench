package com.tyss.data.workbench.be.controller;

import com.tyss.data.workbench.be.data.model.dto.ApiResponse;
import com.tyss.data.workbench.be.service.HomeService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RequestMapping("/api/home")
@RequiredArgsConstructor
@RestController
public class HomeController {

    private final HomeService homeService;

    @GetMapping("/{startDate}/{endDate}/{projectId}")
    public ResponseEntity<ApiResponse> getStatistics(@PathVariable(value = "startDate") LocalDate startDate, @PathVariable(value = "endDate") LocalDate endDate, @PathVariable(value = "projectId") String projectId){
        return homeService.getStatistics(startDate, endDate, projectId);
    }

//    @GetMapping("/execution-stats/{startDate}/{endDate}/{projectId}")
//    public ResponseEntity<ApiResponse> getStats(
//            @PathVariable(value = "startDate") LocalDate startDate, @PathVariable(value = "endDate") LocalDate endDate, @PathVariable(value = "projectId") String projectId) {
//
//        return homeService.getExecutionStatistics(startDate, endDate, projectId);
//    }

    @GetMapping("/execution-stats/{startDate}/{endDate}/{projectId}")
    public ResponseEntity<ApiResponse> getStats(
            @PathVariable(value = "startDate") LocalDate startDate, @PathVariable(value = "endDate") LocalDate endDate, @PathVariable(value = "projectId") String projectId) {

        return homeService.getExecutionSummary(startDate, endDate, projectId);
    }

    @GetMapping("/{projectId}")
    public ResponseEntity<ApiResponse> getRecentActivities(@PathVariable String projectId){
        return homeService.getRecentActivities(projectId);
    }
}
