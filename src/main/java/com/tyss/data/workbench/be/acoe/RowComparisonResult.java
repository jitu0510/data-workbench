package com.tyss.data.workbench.be.acoe;

import java.util.Map;

public class RowComparisonResult {

    public enum Type {
        MATCHED,
        ONLY_IN_SOURCE,
        ONLY_IN_TARGET
    }

    public Type type;
    public String rowKey;                 // 🔑 REQUIRED
    public Map<String, Object> sourceRow;
    public Map<String, Object> targetRow;
    public Map<String, Boolean> cellDiff; // for MATCHED rows



    public static RowComparisonResult matched(
            String rowKey,
            Map<String, Object> sourceRow,
            Map<String, Object> targetRow,
            Map<String, Boolean> cellDiff
    ) {
        RowComparisonResult r = new RowComparisonResult();
        r.type = Type.MATCHED;
        r.rowKey = rowKey;          // ✅ preserve identity
        r.sourceRow = sourceRow;
        r.targetRow = targetRow;
        r.cellDiff = cellDiff;
        return r;
    }


    public static RowComparisonResult onlyInSource(
            String rowKey,
            Map<String, Object> sourceRow
    ) {
        RowComparisonResult r = new RowComparisonResult();
        r.type = Type.ONLY_IN_SOURCE;
        r.rowKey = rowKey;          // ✅ preserve identity
        r.sourceRow = sourceRow;
        return r;
    }


    public static RowComparisonResult onlyInTarget(
            String rowKey,
            Map<String, Object> targetRow
    ) {
        RowComparisonResult r = new RowComparisonResult();
        r.type = Type.ONLY_IN_TARGET;
        r.rowKey = rowKey;          // ✅ preserve identity
        r.targetRow = targetRow;
        return r;
    }

}

