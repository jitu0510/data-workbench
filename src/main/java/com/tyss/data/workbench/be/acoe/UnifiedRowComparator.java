package com.tyss.data.workbench.be.acoe;

import com.tyss.data.workbench.be.acoe.entity.enums.CompareType;
import com.tyss.data.workbench.be.acoe.entity.enums.Transformation;
import org.bson.Document;
import org.bson.types.ObjectId;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.*;

import com.tyss.data.workbench.be.acoe.entity.enums.CompareType;
import com.tyss.data.workbench.be.acoe.entity.enums.Transformation;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;


import com.tyss.data.workbench.be.acoe.entity.enums.CompareType;
import com.tyss.data.workbench.be.acoe.entity.enums.Transformation;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

@Component
public class UnifiedRowComparator {

    private static final Map<String, DateTimeFormatter> FORMATTER_CACHE = new ConcurrentHashMap<>();

    @Autowired
    private RowComparisonResult rowComparisonResult;

    // =====================================================
    // ENTRY POINT USING PRIMARY KEY
    // =====================================================

    public List<RowComparisonResult> compareByPrimaryKey(
            List<Map<String, Object>> sourceRows,
            List<Map<String, Object>> targetRows,
            String sourcePk,
            String targetPk,
            List<ColumnMapping> mappings
    ) {

        Map<Object, Map<String, Object>> srcIndex =
                indexByPrimaryKey(sourceRows, sourcePk);

        Map<Object, Map<String, Object>> tgtIndex =
                indexByPrimaryKey(targetRows, targetPk);

        // Release large lists immediately
        sourceRows.clear();
        targetRows.clear();

        return compareIndexed(srcIndex, tgtIndex, mappings);
    }

    // =====================================================
    // ENTRY POINT USING JOIN KEYS
    // =====================================================

    public List<RowComparisonResult> compareByJoinKeys(
            List<Map<String, Object>> sourceRows,
            List<Map<String, Object>> targetRows,
            List<String> joinKeys,
            List<ColumnMapping> mappings
    ) {

        Map<Object, List<Map<String, Object>>> srcIndex =
                indexByJoinKeys(sourceRows, joinKeys);

        Map<Object, List<Map<String, Object>>> tgtIndex =
                indexByJoinKeys(targetRows, joinKeys);

        // Release large lists immediately
        sourceRows.clear();
        targetRows.clear();

        return compareIndexedLists(srcIndex, tgtIndex, mappings);
    }

    // =====================================================
    // JOIN KEY LIST COMPARISON
    // =====================================================

    private List<RowComparisonResult> compareIndexedLists(
            Map<Object, List<Map<String, Object>>> srcIndex,
            Map<Object, List<Map<String, Object>>> tgtIndex,
            List<ColumnMapping> mappings
    ) {

        ConcurrentLinkedQueue<RowComparisonResult> results = new ConcurrentLinkedQueue<>();

        Set<Object> seen = ConcurrentHashMap.newKeySet();

        for (var e : srcIndex.entrySet()) {

            Object key = e.getKey();
            List<Map<String, Object>> srcRows = e.getValue();
            List<Map<String, Object>> tgtRows = tgtIndex.get(key);

            if (tgtRows == null) {

                for (Map<String, Object> sRow : srcRows) {
                    results.add(rowComparisonResult.onlyInSource(
                            key.toString(), sRow
                    ));
                }

            } else {

                int max = Math.max(srcRows.size(), tgtRows.size());

                for (int i = 0; i < max; i++) {

                    Map<String, Object> sRow =
                            i < srcRows.size() ? srcRows.get(i) : null;

                    Map<String, Object> tRow =
                            i < tgtRows.size() ? tgtRows.get(i) : null;

                    if (sRow == null) {
                        results.add(rowComparisonResult.onlyInTarget(
                                key.toString(), tRow
                        ));
                    } else if (tRow == null) {
                        results.add(rowComparisonResult.onlyInSource(
                                key.toString(), sRow
                        ));
                    } else {

                        Map<String, Boolean> diff =
                                computeCellDiff(sRow, tRow, mappings);

                        results.add(rowComparisonResult.matched(
                                key.toString(),
                                sRow,
                                tRow,
                                diff
                        ));
                    }
                }
            }

            seen.add(key);
        }

        for (var e : tgtIndex.entrySet()) {

            if (!seen.contains(e.getKey())) {

                for (Map<String, Object> row : e.getValue()) {

                    results.add(rowComparisonResult.onlyInTarget(
                            e.getKey().toString(),
                            row
                    ));
                }
            }
        }

        return new ArrayList<>(results);
    }

    // =====================================================
    // MAIN COMPARISON
    // =====================================================

    private List<RowComparisonResult> compareIndexed(
            Map<Object, Map<String, Object>> srcIndex,
            Map<Object, Map<String, Object>> tgtIndex,
            List<ColumnMapping> mappings
    ) {

        ConcurrentLinkedQueue<RowComparisonResult> results = new ConcurrentLinkedQueue<>();

        Set<Object> seen = ConcurrentHashMap.newKeySet();

        for (var e : srcIndex.entrySet()) {

            Object key = e.getKey();
            Map<String, Object> sRow = e.getValue();
            Map<String, Object> tRow = tgtIndex.get(key);

            if (tRow == null) {

                results.add(rowComparisonResult.onlyInSource(
                        key.toString(),
                        sRow
                ));

            } else {

                if (sRow.equals(tRow)) {

                    results.add(rowComparisonResult.matched(
                            key.toString(),
                            sRow,
                            tRow,
                            Collections.emptyMap()
                    ));

                } else {

                    Map<String, Boolean> diff =
                            computeCellDiff(sRow, tRow, mappings);

                    results.add(rowComparisonResult.matched(
                            key.toString(),
                            sRow,
                            tRow,
                            diff
                    ));
                }
            }

            seen.add(key);
        }

        for (var e : tgtIndex.entrySet()) {

            if (!seen.contains(e.getKey())) {

                results.add(rowComparisonResult.onlyInTarget(
                        e.getKey().toString(),
                        e.getValue()
                ));
            }
        }

        return new ArrayList<>(results);
    }

    // =====================================================
    // COLUMN DIFF
    // =====================================================

    private Map<String, Boolean> computeCellDiff(
            Map<String, Object> source,
            Map<String, Object> target,
            List<ColumnMapping> mappings
    ) {

        Map<String, Boolean> diff = new LinkedHashMap<>();

        for (ColumnMapping mapping : mappings) {

            if (mapping.getCompareFlag() != null
                    && !mapping.getCompareFlag()) {
                continue;
            }

            String srcCol =
                    mapping.getSourceColumnName().toLowerCase();

            String tgtCol =
                    mapping.getTargetColumnName().toLowerCase();

            Object sVal = source.get(srcCol);
            Object tVal = target.get(tgtCol);

            boolean equal =
                    compareValues(sVal, tVal, mapping);

            diff.put(srcCol, !equal);
        }

        return diff;
    }

    // =====================================================
    // VALUE COMPARISON
    // =====================================================

    private boolean compareValues(
            Object a,
            Object b,
            ColumnMapping mapping
    ) {

        Long ts1 = parseTimestamp(a, mapping.getSourceTimestampFormat());
        Long ts2 = parseTimestamp(b, mapping.getTargetTimestampFormat());

        if (ts1 != null && ts2 != null) {
            return Objects.equals(ts1, ts2);
        }

        Long d1 = parseDateWithFormat(a, mapping.getSourceDateFormat());
        Long d2 = parseDateWithFormat(b, mapping.getTargetDateFormat());

        if (d1 != null && d2 != null) {
            return Objects.equals(d1, d2);
        }

        if (Boolean.TRUE.equals(mapping.getNullEqualsBlank())) {
            if (a == null || "null".equals(a)) a = "";
            if (b == null || "null".equals(b)) b = "";
        }

        a = applyTransformation(a, mapping.getTransformation());
        b = applyTransformation(b, mapping.getTransformation());

        CompareType method =
                mapping.getCompareType() != null
                        ? mapping.getCompareType()
                        : CompareType.EXACT;

        return switch (method) {

            case EXACT -> Objects.equals(a, b);

            case IGNORE_CASE -> {
                if (a == null || b == null) yield false;
                yield a.toString().equalsIgnoreCase(b.toString());
            }

            case NUMERIC_TOLERANCE -> {

                if (a == null || b == null) yield false;

                try {

                    BigDecimal x = new BigDecimal(a.toString());
                    BigDecimal y = new BigDecimal(b.toString());

                    BigDecimal tol =
                            mapping.getTolerance() != null
                                    ? BigDecimal.valueOf(mapping.getTolerance())
                                    : BigDecimal.ZERO;

                    BigDecimal diff =
                            x.subtract(y).abs();

                    yield diff.compareTo(tol) <= 0;

                } catch (Exception e) {
                    yield false;
                }
            }
        };
    }

    // =====================================================
    // DATE PARSING
    // =====================================================

    private Long parseDateWithFormat(Object value, String format) {

        if (value == null || format == null || format.isBlank())
            return null;

        try {

            DateTimeFormatter formatter =
                    formatter(format);

            return java.time.LocalDateTime.parse(
                            value.toString().trim(),
                            formatter
                    ).atZone(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli();

        } catch (Exception e1) {

            try {

                DateTimeFormatter formatter =
                        formatter(format);

                return java.time.LocalDate.parse(
                                value.toString().trim(),
                                formatter
                        ).atStartOfDay(ZoneId.systemDefault())
                        .toInstant()
                        .toEpochMilli();

            } catch (Exception e2) {
                return null;
            }
        }
    }

    private Long parseTimestamp(Object value, String format) {

        if (value == null || format == null || format.isBlank())
            return null;

        String s = value.toString().trim();

        if (s.isEmpty() || s.equalsIgnoreCase("null"))
            return null;

        try {

            DateTimeFormatter formatter =
                    formatter(format);

            return java.time.LocalDateTime.parse(
                            s,
                            formatter
                    ).atZone(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli();

        } catch (Exception e1) {

            try {

                DateTimeFormatter formatter =
                        formatter(format);

                return java.time.LocalDate.parse(
                                s,
                                formatter
                        ).atStartOfDay(ZoneId.systemDefault())
                        .toInstant()
                        .toEpochMilli();

            } catch (Exception e2) {
                return null;
            }
        }
    }

    private DateTimeFormatter formatter(String pattern) {

        return FORMATTER_CACHE.computeIfAbsent(
                pattern,
                DateTimeFormatter::ofPattern
        );
    }

    // =====================================================
    // TRANSFORMATIONS
    // =====================================================

    private Object applyTransformation(
            Object val,
            Transformation t
    ) {

        if (val == null || t == null) return val;

        String s = val.toString();

        return switch (t) {

            case TRIM -> s.trim();
            case LOWER -> s.toLowerCase();
            case UPPER -> s.toUpperCase();
            default -> s;
        };
    }

    // =====================================================
    // INDEXING
    // =====================================================

    private Map<Object, Map<String, Object>> indexByPrimaryKey(
            List<Map<String, Object>> rows,
            String pk
    ) {

        Map<Object, Map<String, Object>> index =
                new LinkedHashMap<>();

        for (Map<String, Object> row : rows) {

            Object rawPk = row.get(pk);

            Object normPk = normalizeKey(rawPk);

            if (normPk == null) continue;

            index.put(normPk, row);
        }

        return index;
    }

    private Map<Object, List<Map<String, Object>>> indexByJoinKeys(
            List<Map<String, Object>> rows,
            List<String> keys
    ) {

        Map<Object, List<Map<String, Object>>> index =
                new LinkedHashMap<>();

        for (Map<String, Object> row : rows) {

            JoinKey key = new JoinKey(keys, row);

            index.computeIfAbsent(
                    key,
                    k -> new ArrayList<>()
            ).add(row);
        }

        return index;
    }

    // =====================================================
    // NORMALIZATION
    // =====================================================

    private Object normalizeKey(Object value) {

        if (value == null) return null;

        try {

            return new BigDecimal(
                    value.toString()
            ).stripTrailingZeros()
                    .toPlainString();

        } catch (Exception ignore) {

            return value.toString().trim();
        }
    }

    private Object normalizeValue(Object value) {

        if (value == null) return null;

        if (value instanceof String s) {

            s = s.trim();

            if (s.matches("-?\\d+(\\.\\d+)?")) {

                return new BigDecimal(s)
                        .stripTrailingZeros()
                        .toPlainString();
            }

            return s;
        }

        if (value instanceof BigDecimal bd)
            return bd.stripTrailingZeros().toPlainString();

        if (value instanceof Number n)
            return new BigDecimal(n.toString())
                    .stripTrailingZeros()
                    .toPlainString();

        if (value instanceof java.sql.Date d)
            return d.toLocalDate().toString();

        if (value instanceof Timestamp ts)
            return ts.toInstant().toEpochMilli();

        if (value instanceof java.util.Date d)
            return d.toInstant().toEpochMilli();

        if (value instanceof ObjectId)
            return value.toString();

        if (value instanceof Document)
            return ((Document) value).toJson();

        return value;
    }

    // =====================================================
    // JOIN KEY OBJECT
    // =====================================================

    private final class JoinKey {

        private final List<Object> values;

        JoinKey(List<String> keys, Map<String, Object> row) {

            List<Object> v = new ArrayList<>();

            for (String k : keys) {

                v.add(normalizeKey(row.get(k)));
            }

            this.values = Collections.unmodifiableList(v);
        }

        @Override
        public boolean equals(Object o) {

            return (o instanceof JoinKey jk)
                    && Objects.equals(values, jk.values);
        }

        @Override
        public int hashCode() {

            return Objects.hash(values);
        }

        @Override
        public String toString() {

            return values.toString();
        }
    }
}