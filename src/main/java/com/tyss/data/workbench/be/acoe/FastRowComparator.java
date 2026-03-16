package com.tyss.data.workbench.be.acoe;


import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

public final class FastRowComparator {

    @Autowired
    private RowComparisonResult rowComparisonResult;

    // =====================================================
    // PUBLIC API (PK MODE)
    // =====================================================
    public List<RowComparisonResult> compareByPrimaryKey(
            List<Map<String, Object>> sourceRows,
            List<Map<String, Object>> targetRows,
            String srcPk,
            String tgtPk
    ) {

        Map<Object, Map<String, Object>> src =
                sourceRows.stream()
                        .collect(Collectors.toMap(
                                r -> normalizeKey(r.get(srcPk)),
                                r -> r
                        ));

        Map<Object, Map<String, Object>> tgt =
                targetRows.stream()
                        .collect(Collectors.toMap(
                                r -> normalizeKey(r.get(tgtPk)),
                                r -> r
                        ));

        // Precompute hashes (VERY IMPORTANT)
        Map<Object, Long> srcHash = src.entrySet().stream()
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        e -> rowHash(e.getValue())
                ));

        Map<Object, Long> tgtHash = tgt.entrySet().stream()
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        e -> rowHash(e.getValue())
                ));

        Set<Object> allKeys = new HashSet<>(src.keySet());
        allKeys.addAll(tgt.keySet());

        List<RowComparisonResult> out = new ArrayList<>();

        for (Object key : allKeys) {

            Map<String, Object> s = src.get(key);
            Map<String, Object> t = tgt.get(key);

            if (s != null && t == null) {
                out.add(rowComparisonResult.onlyInSource(key.toString(), s));
                continue;
            }

            if (s == null) {
                out.add(rowComparisonResult.onlyInTarget(key.toString(), t));
                continue;
            }

            // 🔥 FAST PATH
            if (Objects.equals(srcHash.get(key), tgtHash.get(key))) {
                out.add(rowComparisonResult.matched(
                        key.toString(), s, t, Collections.emptyMap()
                ));
                continue;
            }

            // 🔥 SLOW PATH (only for changed rows)
            out.add(rowComparisonResult.matched(
                    key.toString(),
                    s,
                    t,
                    computeCellDiff(s, t)
            ));
        }

        return out;
    }


    // =====================================================
    // PUBLIC API (JOIN KEY MODE)
    // =====================================================
    public List<RowComparisonResult> compareByJoinKeys(
            List<Map<String, Object>> sourceRows,
            List<Map<String, Object>> targetRows,
            List<String> joinKeys
    ) {

        Map<JoinKey, Map<String, Object>> src =
                indexByJoinKey(sourceRows, joinKeys);

        Map<JoinKey, Map<String, Object>> tgt =
                indexByJoinKey(targetRows, joinKeys);

        return compareIndexedJoin(src, tgt);
    }

    private long rowHash(Map<String, Object> row) {
        long h = 1125899906842597L; // prime
        for (Object v : row.values()) {
            Object n = normalize(v);
            h = 31 * h + (n == null ? 0 : n.hashCode());
        }
        return h;
    }


    // =====================================================
    // CORE COMPARISON (PARALLEL)
    // =====================================================
    private List<RowComparisonResult> compareIndexed(
            Map<Object, Map<String, Object>> src,
            Map<Object, Map<String, Object>> tgt
    ) {

        Set<Object> allKeys = new HashSet<>(src.keySet());
        allKeys.addAll(tgt.keySet());

        return allKeys
                .parallelStream()
                .map(key -> {

                    Map<String, Object> s = src.get(key);
                    Map<String, Object> t = tgt.get(key);

                    if (s != null && t == null) {
                        return rowComparisonResult.onlyInSource(
                                key.toString(), s
                        );
                    }

                    if (s == null) {
                        return rowComparisonResult.onlyInTarget(
                                key.toString(), t
                        );
                    }

                    return rowComparisonResult.matched(
                            key.toString(),
                            s,
                            t,
                            computeCellDiff(s, t)
                    );

                })
                .collect(Collectors.toList());
    }

    private List<RowComparisonResult> compareIndexedJoin(
            Map<JoinKey, Map<String, Object>> src,
            Map<JoinKey, Map<String, Object>> tgt
    ) {

        Set<JoinKey> allKeys = new HashSet<>(src.keySet());
        allKeys.addAll(tgt.keySet());

        return allKeys
                .parallelStream()
                .map(key -> {

                    Map<String, Object> s = src.get(key);
                    Map<String, Object> t = tgt.get(key);

                    if (s != null && t == null) {
                        return rowComparisonResult.onlyInSource(
                                key.toString(), s
                        );
                    }

                    if (s == null) {
                        return rowComparisonResult.onlyInTarget(
                                key.toString(), t
                        );
                    }

                    return rowComparisonResult.matched(
                            key.toString(),
                            s,
                            t,
                            computeCellDiff(s, t)
                    );

                })
                .collect(Collectors.toList());
    }

    // =====================================================
    // INDEXING (FAST + THREAD-SAFE)
    // =====================================================
    private Map<Object, Map<String, Object>> indexByKey(
            List<Map<String, Object>> rows,
            String pk
    ) {
        Map<Object, Map<String, Object>> map = new ConcurrentHashMap<>();

        rows.parallelStream().forEach(row -> {
            Object key = normalizeKey(row.get(pk));
            if (key != null) {
                map.put(key, row);
            }
        });

        return map;
    }

    private Map<JoinKey, Map<String, Object>> indexByJoinKey(
            List<Map<String, Object>> rows,
            List<String> keys
    ) {
        Map<JoinKey, Map<String, Object>> map = new ConcurrentHashMap<>();

        rows.parallelStream().forEach(row -> {
            map.put(new JoinKey(keys, row), row);
        });

        return map;
    }

    // =====================================================
    // CELL DIFF (NUMERIC + DATE SAFE)
    // =====================================================
    private Map<String, Boolean> computeCellDiff(
            Map<String, Object> source,
            Map<String, Object> target
    ) {

        Map<String, Boolean> diff = new LinkedHashMap<>();

        for (String col : source.keySet()) {

            Object s = normalize(source.get(col));
            Object t = normalize(target.get(col));

            boolean mismatch;

            if (s instanceof BigDecimal && t instanceof BigDecimal) {
                mismatch = ((BigDecimal) s).compareTo((BigDecimal) t) != 0;
            } else {
                mismatch = !Objects.equals(s, t);
            }

            diff.put(col, mismatch);
        }

        return diff;
    }

    // =====================================================
    // NORMALIZATION (CRITICAL)
    // =====================================================
    private Object normalizeKey(Object v) {

        if (v == null) return null;

        if (v instanceof Number n)
            return new BigDecimal(n.toString()).stripTrailingZeros();

        if (v instanceof java.sql.Date d)
            return d.toLocalDate();

        if (v instanceof java.sql.Timestamp ts)
            return ts.toInstant().toEpochMilli();

        if (v instanceof ObjectId)
            return v.toString();

        return v.toString();
    }

    private Object normalize(Object v) {

        if (v == null) return null;

        if (v instanceof java.sql.Date d)
            return d.toLocalDate().toString();

        if (v instanceof java.sql.Timestamp ts)
            return ts.toLocalDateTime().toLocalDate().toString();

        if (v instanceof java.util.Date d)
            return d.toInstant()
                    .atZone(ZoneId.systemDefault())
                    .toLocalDate()
                    .toString();

        if (v instanceof Number n)
            return new BigDecimal(n.toString()).stripTrailingZeros();

        if (v instanceof ObjectId)
            return v.toString();

        if (v instanceof Document)
            return ((Document) v).toJson();

        return v.toString();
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
            return o instanceof JoinKey jk &&
                    Objects.equals(values, jk.values);
        }

        @Override
        public int hashCode() {
            return values.hashCode();
        }

        @Override
        public String toString() {
            return values.toString();
        }
    }
}
