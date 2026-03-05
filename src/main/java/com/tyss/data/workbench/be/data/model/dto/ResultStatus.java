package com.tyss.data.workbench.be.data.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResultStatus {

    private String status; //Pass or Fail
    private String executionStatus; //Running, ...
    private String lastUpdatedOn;
    private Long executionDuration;
}
