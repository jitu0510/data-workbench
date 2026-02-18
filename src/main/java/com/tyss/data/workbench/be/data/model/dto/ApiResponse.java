package com.tyss.data.workbench.be.data.model.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.http.HttpStatus;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ApiResponse {

    private HttpStatus httpStatus;
    private int statusCode;
    private Object response;
}
