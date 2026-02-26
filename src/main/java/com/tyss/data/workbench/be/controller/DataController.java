package com.tyss.data.workbench.be.controller;

import com.tyss.data.workbench.be.data.model.dto.ApiResponse;
import com.tyss.data.workbench.be.data.model.dto.RegexRequest;
import com.tyss.data.workbench.be.data.model.dto.RegexResponse;
import com.tyss.data.workbench.be.data.model.dto.TimezoneDTO;
import com.tyss.data.workbench.be.service.DataService;
import com.tyss.data.workbench.be.utils.CommonUtils;
import com.tyss.data.workbench.be.utils.TimezoneDataUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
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

    @PostMapping("/validate-regex-pattern")
    public ResponseEntity validateRegexPattern(@RequestBody RegexRequest regexRequest){
        boolean isValid = CommonUtils.isPatternValid(regexRequest.getPattern());
        RegexResponse regexResponse = new RegexResponse();
        if(isValid) {
            regexResponse.setMessage("Pattern is Valid");
            return ResponseEntity.ok(regexResponse);
        }
        regexResponse.setMessage("Invalid Pattern: "+regexRequest.getPattern());
        return new ResponseEntity(regexResponse, HttpStatus.BAD_REQUEST);
    }

    @GetMapping("/timezones")
    public ResponseEntity<ApiResponse> getAllTimeZones(){
        ApiResponse apiResponse = new ApiResponse();
        apiResponse.setResponse(TimezoneDataUtil.getTimezones());
        apiResponse.setHttpStatus(HttpStatus.OK);
        apiResponse.setStatusCode(200);
        return ResponseEntity.ok(apiResponse);

    }
}
