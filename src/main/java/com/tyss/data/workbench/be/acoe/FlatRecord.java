package com.tyss.data.workbench.be.acoe;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Data
public class FlatRecord {
    private String primaryKey;
    private List<Map<String, Object>> rows = new ArrayList<>();

    public FlatRecord(String pk) {
        this.primaryKey = pk;
    }

    public void merge(Map<String, Object> row) {
        rows.add(row);
    }

    private ComparisonOutput compare(
            Map<String, FlatRecord> src,
            Map<String, FlatRecord> tgt,
            List<ColumnMapping> mappings
    ) {

        ComparisonOutput out = new ComparisonOutput();

        for (String pk : src.keySet()) {
            if (!tgt.containsKey(pk)) {
                out.onlyInSource(pk, src.get(pk));
                continue;
            }

            List<Difference> diffs =
                    RecordComparator.compare(
                            src.get(pk),
                            tgt.get(pk),
                            mappings);

            if (!diffs.isEmpty()) {
                out.addDifference(pk, diffs);
            }
        }

        for (String pk : tgt.keySet()) {
            if (!src.containsKey(pk)) {
                out.onlyInTarget(pk, tgt.get(pk));
            }
        }

        return out;
    }

}

