package com.tyss.data.workbench.be.acoe;


import org.bson.Document;
import org.bson.types.ObjectId;

import java.math.BigDecimal;
import java.time.ZoneOffset;
import java.util.*;
import java.util.stream.Collectors;

public class JoinKeyRowComparator {

    public static List<RowComparisonResult> compare(
            List<Map<String, Object>> sourceRows,
            List<Map<String, Object>> targetRows,
            List<String> joinKeys
    ) {

        //System.out.println("SR"+sourceRows);
       // System.out.println("TR: "+targetRows);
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
                Object sVal = normalizeValue(s.get(col), col);
                Object tVal = normalizeValue(t.get(col), col);
                boolean mismatch;

                if (sVal instanceof BigDecimal && tVal instanceof BigDecimal) {
                    mismatch = ((BigDecimal) sVal).compareTo((BigDecimal) tVal) != 0;
                } else {
                    mismatch = !Objects.equals(sVal, tVal);
                }

                cellDiff.put(col, mismatch);
            }

            results.add(RowComparisonResult.matched(key, s, t, cellDiff));
        }

        return results;
    }

    private static Object normalizeValue(Object value, String colName) {

        if (value == null) return null;

        // Date normalization (CRITICAL)
        if (value instanceof java.sql.Date d) {
            return d.toLocalDate().toString(); // yyyy-MM-dd
        }

        if (value instanceof java.sql.Timestamp ts) {
            return ts.toInstant()
                    .atZone(ZoneOffset.UTC)
                    .toLocalDate()
                    .toString();
        }

        if (value instanceof java.util.Date d) {
            return d.toInstant()
                    .atZone(ZoneOffset.UTC)
                    .toLocalDate()
                    .toString();
        }

        // ObjectId
        if (value instanceof ObjectId) {
            return value.toString();
        }

        // Numbers (Integer vs Long vs BigDecimal)
        if (value instanceof Number) {
            return new BigDecimal(value.toString());
        }

        // Mongo Document
        if (value instanceof Document) {
            return ((Document) value).toJson();
        }

        return value.toString();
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

