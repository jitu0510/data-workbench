package com.tyss.data.workbench.be.acoe;

import org.bson.Document;
import org.bson.types.ObjectId;

import java.math.BigDecimal;
import java.time.ZoneOffset;
import java.util.*;

public class UnifiedRowComparator {

    // =====================================================
    // PUBLIC ENTRY POINTS
    // =====================================================

    // ---------- PRIMARY KEY MODE ----------
    public static List<RowComparisonResult> compareByPrimaryKey(
            List<Map<String, Object>> sourceRows,
            List<Map<String, Object>> targetRows,
            String sourcePk,
            String targetPk
    ) {

        Map<Object, Map<String, Object>> srcIndex =
                indexByPrimaryKey(sourceRows, sourcePk);

        Map<Object, Map<String, Object>> tgtIndex =
                indexByPrimaryKey(targetRows, targetPk);

        return compareIndexed(srcIndex, tgtIndex);
    }

    // ---------- JOIN KEY MODE ----------
    public static List<RowComparisonResult> compareByJoinKeys(
            List<Map<String, Object>> sourceRows,
            List<Map<String, Object>> targetRows,
            List<String> joinKeys
    ) {

        Map<Object, Map<String, Object>> srcIndex =
                indexByJoinKeys(sourceRows, joinKeys);

        Map<Object, Map<String, Object>> tgtIndex =
                indexByJoinKeys(targetRows, joinKeys);

        return compareIndexed(srcIndex, tgtIndex);
    }

    // =====================================================
    // CORE COMPARISON (SHARED)
    // =====================================================
    private static List<RowComparisonResult> compareIndexed(
            Map<Object, Map<String, Object>> srcIndex,
            Map<Object, Map<String, Object>> tgtIndex
    ) {

        List<RowComparisonResult> results =
                new ArrayList<>(srcIndex.size() + tgtIndex.size());

        Set<Object> seen = new HashSet<>();

        // SOURCE → TARGET
        for (var e : srcIndex.entrySet()) {

            Object key = e.getKey();
            Map<String, Object> sRow = e.getValue();
            Map<String, Object> tRow = tgtIndex.get(key);

            if (tRow == null) {
                results.add(
                        RowComparisonResult.onlyInSource(
                                key.toString(),
                                sRow
                        )
                );
            } else {
                results.add(
                        RowComparisonResult.matched(
                                key.toString(),
                                sRow,
                                tRow,
                                computeCellDiff(sRow, tRow)
                        )
                );
            }
            seen.add(key);
        }

        // TARGET only
        for (var e : tgtIndex.entrySet()) {
            if (!seen.contains(e.getKey())) {
                results.add(
                        RowComparisonResult.onlyInTarget(
                                e.getKey().toString(),
                                e.getValue()
                        )
                );
            }
        }

        return results;
    }

    // =====================================================
    // INDEXING
    // =====================================================

    private static Map<Object, Map<String, Object>> indexByPrimaryKey(
            List<Map<String, Object>> rows,
            String pk
    ) {
        Map<Object, Map<String, Object>> index = new LinkedHashMap<>();

        for (Map<String, Object> row : rows) {
            Object rawPk = row.get(pk);
            Object normPk = normalizeKey(rawPk);

            if (normPk != null) {
                index.put(normPk, row);
            }
        }
        return index;
    }


    private static Object normalizeKey(Object value) {
        if (value == null) return null;

        if (value instanceof Number n)
            return new BigDecimal(n.toString()).stripTrailingZeros();

        if (value instanceof java.sql.Date d)
            return d.toLocalDate();

        if (value instanceof java.sql.Timestamp ts)
            return ts.toInstant().toEpochMilli();

        return value.toString();
    }


    private static Map<Object, Map<String, Object>> indexByJoinKeys(
            List<Map<String, Object>> rows,
            List<String> keys
    ) {
        Map<Object, Map<String, Object>> index =
                new LinkedHashMap<>(rows.size() * 2);

        for (Map<String, Object> row : rows) {

            JoinKey key = new JoinKey(keys, row);
            index.put(key, row);
        }
        return index;
    }

    // =====================================================
    // CELL DIFF
    // =====================================================
    private static Map<String, Boolean> computeCellDiff(
            Map<String, Object> source,
            Map<String, Object> target
    ) {

        Map<String, Boolean> diff =
                new LinkedHashMap<>(source.size());

        for (var e : source.entrySet()) {

            String col = e.getKey();
            Object sVal = normalize(e.getValue());
            Object tVal = normalize(target.get(col));

            boolean mismatch;
            if (sVal instanceof BigDecimal && tVal instanceof BigDecimal) {
                mismatch = ((BigDecimal) sVal)
                        .compareTo((BigDecimal) tVal) != 0;
            } else {
                mismatch = !Objects.equals(sVal, tVal);
            }

            diff.put(col, mismatch);
        }

        return diff;
    }

    // =====================================================
    // NORMALIZATION (SHARED)
    // =====================================================
    private static Object normalize(Object value) {

        if (value == null) return null;

        // ---------- DATE-ONLY NORMALIZATION (STRING) ----------
        if (value instanceof java.sql.Date d) {
            return d.toLocalDate().toString(); // yyyy-MM-dd
        }

        if (value instanceof java.sql.Timestamp ts) {
            return ts.toLocalDateTime()
                    .toLocalDate()
                    .toString(); // yyyy-MM-dd
        }

        if (value instanceof java.util.Date d) {
            return d.toInstant()
                    .atZone(java.time.ZoneId.systemDefault())
                    .toLocalDate()
                    .toString(); // yyyy-MM-dd
        }

        // ---------- OTHER TYPES ----------
        if (value instanceof ObjectId)
            return value.toString();

        if (value instanceof Number n)
            return new BigDecimal(n.toString()).stripTrailingZeros();

        if (value instanceof Document)
            return ((Document) value).toJson();

        return value.toString();
    }


    // =====================================================
    // JOIN KEY VALUE OBJECT (FAST + SAFE)
    // =====================================================
    private static final class JoinKey {

        private final List<Object> values;

        JoinKey(List<String> keys, Map<String, Object> row) {
            List<Object> v = new ArrayList<>(keys.size());
            for (String k : keys) {
                v.add(normalizeKey(row.get(k))); // 🔥 normalize here
            }
            this.values = Collections.unmodifiableList(v);
        }


        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof JoinKey jk)) return false;
            return Objects.equals(values, jk.values);
        }

        @Override
        public int hashCode() {
            return Objects.hash(values);
        }

        @Override
        public String toString() {
            return String.valueOf(values);
        }
    }
}
