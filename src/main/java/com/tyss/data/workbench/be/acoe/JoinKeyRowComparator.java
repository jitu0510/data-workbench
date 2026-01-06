package com.tyss.data.workbench.be.acoe;


import java.util.*;
import java.util.stream.Collectors;

public class JoinKeyRowComparator {

    public static List<RowComparisonResult> compare(
            List<Map<String, Object>> sourceRows,
            List<Map<String, Object>> targetRows,
            List<String> joinKeys
    ) {

        Map<String, Map<String, Object>> srcMap = index(sourceRows, joinKeys);
        Map<String, Map<String, Object>> tgtMap = index(targetRows, joinKeys);

        Set<String> allKeys = new LinkedHashSet<>();
        allKeys.addAll(srcMap.keySet());
        allKeys.addAll(tgtMap.keySet());

        List<RowComparisonResult> results = new ArrayList<>();

        for (String key : allKeys) {

            Map<String, Object> s = srcMap.get(key);
            Map<String, Object> t = tgtMap.get(key);

            if (s == null) {
                results.add(RowComparisonResult.onlyInTarget(key, t));
                continue;
            }
            if (t == null) {
                results.add(RowComparisonResult.onlyInSource(key, s));
                continue;
            }

            Map<String, Boolean> cellDiff = new HashMap<>();
            for (String col : s.keySet()) {
                cellDiff.put(col, !Objects.equals(s.get(col), t.get(col)));
            }

            results.add(RowComparisonResult.matched(key, s, t, cellDiff));
        }

        return results;
    }

    private static Map<String, Map<String, Object>> index(
            List<Map<String, Object>> rows,
            List<String> keys
    ) {
        Map<String, Map<String, Object>> map = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            String k = keys.stream()
                    .map(key -> String.valueOf(row.get(key)))
                    .collect(Collectors.joining("|"));
            map.put(k, row);
        }
        return map;
    }
}

