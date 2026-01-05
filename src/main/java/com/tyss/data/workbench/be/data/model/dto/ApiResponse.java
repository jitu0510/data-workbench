package com.tyss.data.workbench.be.data.model.dto;

import lombok.Data;
import org.springframework.http.HttpStatus;

@Data
public class ApiResponse {

    private HttpStatus httpStatus;
    private int statusCode;
    private Object response;
}
