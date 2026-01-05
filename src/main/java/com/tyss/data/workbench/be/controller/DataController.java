package com.tyss.data.workbench.be.controller;

import com.tyss.data.workbench.be.data.model.dto.ApiResponse;
import com.tyss.data.workbench.be.service.DataService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/data")
public class DataController {
    private final DataService dataService;

    @PostMapping("/getColumnsBasedOnQuery")
    public ResponseEntity<ApiResponse> getColumnsBasedOnQuery(@RequestBody Map<String, Object> queries){
        return dataService.getColumnsBasedOnQuery(queries);
    }
}
