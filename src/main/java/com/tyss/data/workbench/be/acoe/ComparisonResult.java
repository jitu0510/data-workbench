package com.tyss.data.workbench.be.acoe;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class ComparisonResult {

    private String status;           // SUCCESS / FAILED
    private String excelPath;
    private ComparisonSummary summary;

    public static ComparisonResult success(
            ComparisonOutput output,
            String excelPath
    ) {
        return new ComparisonResult(
                "SUCCESS",
                excelPath,
                ComparisonSummary.from(output)
        );
    }
}

