package com.tyss.data.workbench.be.acoe;


import org.apache.spark.sql.Row;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.util.*;

public class MappingBasedRowComparator {

    private final MappingConfig mapping;

    @Autowired
    private RowComparisonResult rowComparisonResult;

    public MappingBasedRowComparator(MappingConfig mapping) {
        this.mapping = mapping;
    }

    // ------------------------------------------------------------
    // PUBLIC API
    // ------------------------------------------------------------
    public List<RowComparisonResult> compare(
            List<Map<String, Object>> sourceRows,
            List<Map<String, Object>> targetRows
    ) {

        Map<String, Map<String, Object>> srcIndex = indexRows(sourceRows, true);
        Map<String, Map<String, Object>> tgtIndex = indexRows(targetRows, false);

        List<RowComparisonResult> results = new ArrayList<>();
        Set<String> visited = new HashSet<>();

        // --------------------------------------------------------
        // PROCESS SOURCE SIDE
        // --------------------------------------------------------
        for (var entry : srcIndex.entrySet()) {

            String pk = entry.getKey();
            Map<String, Object> sRow = entry.getValue();
            Map<String, Object> tRow = tgtIndex.get(pk);

            if (tRow == null) {
                results.add(rowComparisonResult.onlyInSource(pk, sRow));
            } else {
                Map<String, Boolean> diff = compareRow(sRow, tRow);

                if (diff.values().stream().allMatch(v -> !v)) {
                    results.add(rowComparisonResult.matched(
                            pk, sRow, tRow, Collections.emptyMap()));
                } else {
                    results.add(rowComparisonResult.matched(
                            pk, sRow, tRow, diff));
                }
            }

            visited.add(pk);
        }

        // --------------------------------------------------------
        // PROCESS TARGET SIDE (ONLY_IN_TARGET)
        // --------------------------------------------------------
        for (var entry : tgtIndex.entrySet()) {
            if (!visited.contains(entry.getKey())) {
                results.add(rowComparisonResult.onlyInTarget(
                        entry.getKey(), entry.getValue()));
            }
        }

        //   System.out.println(results);
        return results;
    }

    // ------------------------------------------------------------
    // INDEX ROWS USING PRIMARY KEYS FROM MAPPING
    // ------------------------------------------------------------
    private Map<String, Map<String, Object>> indexRows(
            List<Map<String, Object>> rows,
            boolean sourceSide
    ) {

        Map<String, Map<String, Object>> index = new LinkedHashMap<>();

        for (Map<String, Object> row : rows) {

            String pk = buildPrimaryKey(row, sourceSide);
            if (pk == null) continue;

            Map<String, Object> normalized = normalizeWithMapping(row, sourceSide);

            if (index.put(pk, normalized) != null) {
                throw new IllegalStateException("Duplicate PK detected: " + pk);
            }
        }

        return index;
    }



    private String buildPrimaryKey(
            Map<String, Object> row,
            boolean sourceSide
    ) {

        List<FieldRule> pkRules = mapping.getPrimaryKeyRules();
        if (pkRules.isEmpty()) return null;

        List<String> parts = new ArrayList<>();

        for (FieldRule rule : pkRules) {

            String col = sourceSide
                    ? rule.sourceColumn
                    : rule.targetColumn;

            Object val = row.get(col);

            if (val == null) {
                return null; // PK missing → skip row
            }

            parts.add(normalizeBasic(val).toString());
        }

        return String.join("|", parts);
    }



    // ------------------------------------------------------------
    // NORMALIZATION WITH TRANSFORM RULES
    // ------------------------------------------------------------
    private Map<String, Object> normalizeWithMapping(
            Map<String, Object> row,
            boolean sourceSide
    ) {
        Map<String, Object> norm = new LinkedHashMap<>();

        for (String srcCol : mapping.getAllSourceColumns()) {

            FieldRule rule = mapping.getRule(srcCol);

            // Column name to read
            String actualCol = sourceSide
                    ? rule.sourceColumn       // e.g., EMP_NAME
                    : rule.targetColumn;      // e.g., FULL_NAME

            // Column name to store
            String storeCol = sourceSide
                    ? rule.sourceColumn       // store EMP_NAME for source
                    : rule.targetColumn;      // store FULL_NAME for target

            Object raw = row.get(actualCol);

            if (raw != null && rule.transformation != null) {
                raw = applyTransformation(rule, raw.toString());
            }

            norm.put(storeCol, normalizeBasic(raw));
        }

        return norm;
    }



    private Object normalizeBasic(Object value) {

        if (value == null) return null;

        if (value instanceof String s) {
            s = s.trim();
            if (s.matches("-?\\d+(\\.\\d+)?([eE][-+]?\\d+)?")) {
                return new BigDecimal(s).stripTrailingZeros().toPlainString();
            }
            return s;
        }

        if (value instanceof Number n) {
            return new BigDecimal(n.toString()).stripTrailingZeros().toPlainString();
        }

        return value;
    }


    private Object applyTransformation(FieldRule rule, String val) {

        val = val == null ? "" : val.trim();

        switch (rule.transformation.toUpperCase()) {
            case "TRIM":
                return val.trim();
            case "UPPER":
                return val.trim().toUpperCase();
            case "LOWER":
                return val.trim().toLowerCase();
            default:
                return val;
        }
    }

    // ------------------------------------------------------------
    // COMPARE ROW BASED ON MAPPING RULES
    // ------------------------------------------------------------
    private Map<String, Boolean> compareRow(
            Map<String, Object> src,
            Map<String, Object> tgt
    ) {

        Map<String, Boolean> diff = new LinkedHashMap<>();

        for (String srcCol : mapping.getAllSourceColumns()) {

            FieldRule rule = mapping.getRule(srcCol);

            if (!rule.compareFlag) {
                diff.put(srcCol, false);
                continue;
            }

            Object sVal = src.get(srcCol);
            Object tVal = tgt.get(rule.targetColumn);

            boolean mismatch = !compareWithRule(rule, sVal, tVal);

            diff.put(srcCol, mismatch);
        }

        return diff;
    }

    // ------------------------------------------------------------
    // HANDLE EXACT/IGNORE_CASE/NUMERIC_TOLERANCE
    // ------------------------------------------------------------
    private boolean compareWithRule(FieldRule rule, Object src, Object tgt) {

        // NULL / BLANK EQUIVALENCE
        if (rule.nullEqualsBlank) {
            if ((src == null || src.toString().isEmpty()) &&
                    (tgt == null || tgt.toString().isEmpty())) {
                return true;
            }
        }

        if (src == null && tgt == null) return true;
        if (src == null || tgt == null) return false;

        String s = src.toString();
        String t = tgt.toString();

        switch (rule.compareType.toUpperCase()) {

            case "IGNORE_CASE":
                return s.equalsIgnoreCase(t);

            case "NUMERIC_TOLERANCE":
                BigDecimal a = new BigDecimal(s);
                BigDecimal b = new BigDecimal(t);
                BigDecimal diff = a.subtract(b).abs();
                return diff.compareTo(rule.tolerance) <= 0;

            case "EXACT":
            default:
                return s.equals(t);
        }
    }
}
