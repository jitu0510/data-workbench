package com.tyss.data.workbench.be.acoe;

import lombok.Data;
import org.springframework.stereotype.Component;

import java.util.Map;

@Data
@Component
public class RowComparisonResult {

    public enum Type {
        MATCHED,
        ONLY_IN_SOURCE,
        ONLY_IN_TARGET
    }

    public Type type;
    public String rowKey;                 // Business key OR ROW_INDEX
    public Map<String, Object> sourceRow;
    public Map<String, Object> targetRow;
    public Map<String, Boolean> cellDiff; // for MATCHED rows

    // ---------------------------
    // JOIN-KEY BASED
    // ---------------------------
    public RowComparisonResult matched(
            String rowKey,
            Map<String, Object> sourceRow,
            Map<String, Object> targetRow,
            Map<String, Boolean> cellDiff
    ) {
        RowComparisonResult r = new RowComparisonResult();
        r.type = Type.MATCHED;
        r.rowKey = rowKey;
        r.sourceRow = sourceRow;
        r.targetRow = targetRow;
        r.cellDiff = cellDiff;
        return r;
    }

    public RowComparisonResult onlyInSource(
            String rowKey,
            Map<String, Object> sourceRow
    ) {
        RowComparisonResult r = new RowComparisonResult();
        r.type = Type.ONLY_IN_SOURCE;
        r.rowKey = rowKey;
        r.sourceRow = sourceRow;
        return r;
    }

    public RowComparisonResult onlyInTarget(
            String rowKey,
            Map<String, Object> targetRow
    ) {
        RowComparisonResult r = new RowComparisonResult();
        r.type = Type.ONLY_IN_TARGET;
        r.rowKey = rowKey;
        r.targetRow = targetRow;
        return r;
    }

    // ---------------------------
    // ROW-INDEX BASED (NO JOIN)
    // ---------------------------
    public RowComparisonResult matchedByIndex(
            int rowIndex,
            Map<String, Object> sourceRow,
            Map<String, Object> targetRow,
            Map<String, Boolean> cellDiff
    ) {
        return matched(
                "ROW#" + rowIndex,
                sourceRow,
                targetRow,
                cellDiff
        );
    }

    public RowComparisonResult onlyInSourceByIndex(
            int rowIndex,
            Map<String, Object> sourceRow
    ) {
        return onlyInSource(
                "ROW#" + rowIndex,
                sourceRow
        );
    }

    public RowComparisonResult onlyInTargetByIndex(
            int rowIndex,
            Map<String, Object> targetRow
    ) {
        return onlyInTarget(
                "ROW#" + rowIndex,
                targetRow
        );
    }
}
