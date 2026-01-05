package com.tyss.data.workbench.be.acoe;

import lombok.Data;

@Data
public class ComparisonSummary {

    private int totalSourceRecords;
    private int totalTargetRecords;

    private int onlyInSource;
    private int onlyInTarget;
    private int differences;

    public static ComparisonSummary from(ComparisonOutput out) {
        ComparisonSummary s = new ComparisonSummary();
        s.onlyInSource = out.getOnlyInSource().size();
        s.onlyInTarget = out.getOnlyInTarget().size();
        s.differences = out.getDifferences().size();
        return s;
    }
}

