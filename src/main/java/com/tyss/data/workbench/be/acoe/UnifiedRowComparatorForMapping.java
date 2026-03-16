package com.tyss.data.workbench.be.acoe;

import com.tyss.data.workbench.be.data.model.entities.Mapping;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.*;


public class UnifiedRowComparatorForMapping {

    @Autowired
    private RowComparisonResult rowComparisonResult;
    // =====================================================
    // PUBLIC ENTRY POINTS
    // =====================================================

    // ---------- PRIMARY KEY MODE ----------
    public List<RowComparisonResult> compareByPrimaryKey(
            List<Map<String, Object>> sourceRows,
            List<Map<String, Object>> targetRows,
            String sourcePk,
            String targetPk,
            List<Mapping> mappingList) {

        Map<Object, Map<String, Object>> srcIndex =
                indexByPrimaryKey(sourceRows, sourcePk, mappingList);

        Map<Object, Map<String, Object>> tgtIndex =
                indexByPrimaryKey(targetRows, targetPk, mappingList);

        return compareIndexed(srcIndex, tgtIndex,mappingList);
    }

    // ---------- JOIN KEY MODE ----------
    public List<RowComparisonResult> compareByJoinKeys(
            List<Map<String, Object>> sourceRows,
            List<Map<String, Object>> targetRows,
            List<String> joinKeys,
            List<Mapping> mappingList
    ) {

        System.out.println(sourceRows);
        System.out.println(targetRows);

        Map<Object, Map<String, Object>> srcIndex =
                indexByJoinKeys(sourceRows, joinKeys);

        Map<Object, Map<String, Object>> tgtIndex =
                indexByJoinKeys(targetRows, joinKeys);

        return compareIndexed(srcIndex, tgtIndex, mappingList);
    }

    // =====================================================
    // CORE COMPARISON
    // =====================================================
    private List<RowComparisonResult> compareIndexed(
            Map<Object, Map<String, Object>> srcIndex,
            Map<Object, Map<String, Object>> tgtIndex,
            List<Mapping> mappingList
    ) {

        List<RowComparisonResult> results =
                new ArrayList<>(srcIndex.size() + tgtIndex.size());

        Set<Object> seen = new HashSet<>(srcIndex.size() * 2);

        for (var e : srcIndex.entrySet()) {

            Object key = e.getKey();
            Map<String, Object> sRow = e.getValue();
            Map<String, Object> tRow = tgtIndex.get(key);

            if (tRow == null) {
                results.add(
                        rowComparisonResult.onlyInSource(
                                key.toString(),
                                sRow
                        )
                );
            } else {
                // SAFE equality check (works for file + DB)
                if (sRow.equals(tRow)) {
                    results.add(
                            rowComparisonResult.matched(
                                    key.toString(),
                                    sRow,
                                    tRow,
                                    Collections.emptyMap()
                            )
                    );
                } else {
                    results.add(
                            rowComparisonResult.matched(
                                    key.toString(),
                                    sRow,
                                    tRow,
                                    computeCellDiff(sRow, tRow, mappingList)
                            )
                    );
                }
            }
            seen.add(key);
        }

        // TARGET ONLY
        for (var e : tgtIndex.entrySet()) {
            if (!seen.contains(e.getKey())) {
                results.add(
                        rowComparisonResult.onlyInTarget(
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

    private Map<Object, Map<String, Object>> indexByPrimaryKey(
            List<Map<String, Object>> rows,
            String pk,
            List<Mapping> mappingList
    ) {

        Map<Object, Map<String, Object>> index =
                new LinkedHashMap<>(rows.size() * 2);

        for (Map<String, Object> row : rows) {

            Object rawPk = row.get(pk);
            Object normPk = normalizeKey(rawPk);

            if (normPk == null) continue;

            Map<String, Object> normalizedRow = normalizeRow(row);

            if (index.put(normPk, normalizedRow) != null) {
                throw new IllegalStateException(
                        "Duplicate primary key detected: " + normPk
                );
            }
        }
        return index;
    }

    private Map<Object, Map<String, Object>> indexByJoinKeys(
            List<Map<String, Object>> rows,
            List<String> keys
    ) {

        Map<Object, Map<String, Object>> index =
                new LinkedHashMap<>(rows.size() * 2);

        for (Map<String, Object> row : rows) {
            JoinKey key = new JoinKey(keys, row);
            index.put(key, normalizeRow(row));
        }
        return index;
    }

    // =====================================================
    // CELL DIFF
    // =====================================================
    private Map<String, Boolean> computeCellDiff(
            Map<String, Object> source,
            Map<String, Object> target,
            List<Mapping> mappings
    ) {
        Map<String, Boolean> diff = new LinkedHashMap<>();

        for (Mapping m : mappings) {

            String srcCol = m.getSourceColumnName();
            String tgtCol = m.getTargetColumnName();

            Object sVal = getCaseInsensitive(source, srcCol);
            Object tVal = getCaseInsensitive(target, tgtCol);

            boolean isEqual = valuesEqual(sVal, tVal);

            diff.put(srcCol, !isEqual);
        }

        return diff;
    }

    private Object getCaseInsensitive(Map<String, Object> row, String key) {
        if (row == null || key == null) return null;

        for (Map.Entry<String, Object> e : row.entrySet()) {
            if (e.getKey().equalsIgnoreCase(key)) {
                return e.getValue();
            }
        }
        return null;
    }

    private boolean valuesEqual(Object sVal, Object tVal) {
        if (sVal == null && tVal == null) return true;
        if (sVal == null || tVal == null) return false;

        // Numbers
        if (sVal instanceof Number && tVal instanceof Number) {
            double a = ((Number) sVal).doubleValue();
            double b = ((Number) tVal).doubleValue();
            return Math.abs(a - b) < 0.0001;
        }

        // String
        return sVal.toString().equalsIgnoreCase(tVal.toString());
    }



    // =====================================================
    // NORMALIZATION
    // =====================================================
    private Map<String, Object> normalizeRow(
            Map<String, Object> row
    ) {

        Map<String, Object> norm =
                new LinkedHashMap<>(row.size());

        for (var e : row.entrySet()) {
            norm.put(e.getKey(), normalizeValue(e.getValue()));
        }
        return norm;
    }

    private Object normalizeKey(Object value) {

        if (value == null) return null;

        // ✅ CRITICAL FIX: numeric strings from files
        if (value instanceof String s) {
            s = s.trim();
            if (s.matches("-?\\d+(\\.\\d+)?")) {
                return new BigDecimal(s).stripTrailingZeros().toPlainString();
            }
            return s;
        }

        if (value instanceof BigDecimal bd)
            return bd.stripTrailingZeros().toPlainString();

        if (value instanceof Number n)
            return new BigDecimal(n.toString()).stripTrailingZeros().toPlainString();

        if (value instanceof java.sql.Date d)
            return d.toLocalDate();

        if (value instanceof Timestamp ts)
            return ts.toInstant().toEpochMilli();

        return value;
    }

    private Object normalizeValue(Object value) {

        if (value == null) return null;

        if (value instanceof String s) {
            s = s.trim();
            if (s.matches("-?\\d+(\\.\\d+)?([eE][-+]?\\d+)?")) {
                // Normalize numeric strings
                return new BigDecimal(s).stripTrailingZeros().toPlainString();
            }
            return s;
        }

        if (value instanceof BigDecimal bd)
            return bd.stripTrailingZeros().toPlainString();

        if (value instanceof Number n)
            return new BigDecimal(n.toString()).stripTrailingZeros().toPlainString();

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
    // JOIN KEY VALUE OBJECT
    // =====================================================
    private final class JoinKey {

        private final List<Object> values;

        JoinKey(List<String> keys, Map<String, Object> row) {
            List<Object> v = new ArrayList<>(keys.size());
            for (String k : keys) {
                v.add(normalizeKey(row.get(k)));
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
            return values.toString();
        }
    }
}
