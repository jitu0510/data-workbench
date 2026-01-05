package com.tyss.data.workbench.be.acoe;

import lombok.Data;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Data
public class ComparisonOutput {

    private Map<String, FlatRecord> onlyInSource = new LinkedHashMap<>();
    private Map<String, FlatRecord> onlyInTarget = new LinkedHashMap<>();
    private Map<String, List<Difference>> differences = new LinkedHashMap<>();

    public void onlyInSource(String pk, FlatRecord r) {
        onlyInSource.put(pk, r);
    }

    public void onlyInTarget(String pk, FlatRecord r) {
        onlyInTarget.put(pk, r);
    }

    public void addDifference(String pk, List<Difference> diffs) {
        differences.put(pk, diffs);
    }
}

