package com.tyss.data.workbench.be.acoe;


import java.util.*;

public class PrimaryKeyRowComparator {

    public static List<RowComparisonResult> compare(
            List<Map<String, Object>> sourceRows,
            List<Map<String, Object>> targetRows,
            String sourcePk,
            String targetPk
    ) {

        Map<String, Map<String, Object>> srcIndex =
                indexByPk(sourceRows, sourcePk);

        Map<String, Map<String, Object>> tgtIndex =
                indexByPk(targetRows, targetPk);

        List<RowComparisonResult> results = new ArrayList<>();

        // SOURCE → TARGET
        for (Map.Entry<String, Map<String, Object>> e : srcIndex.entrySet()) {

            String pk = e.getKey();
            Map<String, Object> sRow = e.getValue();
            Map<String, Object> tRow = tgtIndex.get(pk);

            if (tRow == null) {
                results.add(
                        RowComparisonResult.onlyInSource(pk, sRow)
                );
            } else {
                Map<String, Boolean> cellDiff =
                        computeCellDiff(sRow, tRow);

                results.add(
                        RowComparisonResult.matched(
                                pk,
                                sRow,
                                tRow,
                                cellDiff
                        )
                );
            }
        }

        // TARGET → SOURCE
        for (Map.Entry<String, Map<String, Object>> e : tgtIndex.entrySet()) {
            if (!srcIndex.containsKey(e.getKey())) {
                results.add(
                        RowComparisonResult.onlyInTarget(
                                e.getKey(),
                                e.getValue()
                        )
                );
            }
        }

        return results;
    }

    // -----------------------
    // Helpers
    // -----------------------
    private static Map<String, Map<String, Object>> indexByPk(
            List<Map<String, Object>> rows,
            String pk
    ) {

        Map<String, Map<String, Object>> index = new LinkedHashMap<>();

        for (Map<String, Object> row : rows) {

            Object pkVal = row.get(pk);

            if (pkVal == null) {
                // skip rows without PK
                continue;
            }

            index.put(String.valueOf(pkVal), row);
        }

        return index;
    }

    private static Map<String, Boolean> computeCellDiff(
            Map<String, Object> source,
            Map<String, Object> target
    ) {

        Map<String, Boolean> diff = new LinkedHashMap<>();

        Set<String> columns = new LinkedHashSet<>();
        columns.addAll(source.keySet());
        columns.addAll(target.keySet());

        for (String col : columns) {
            diff.put(
                    col,
                    !Objects.equals(
                            source.get(col),
                            target.get(col)
                    )
            );
        }

        return diff;
    }
}
