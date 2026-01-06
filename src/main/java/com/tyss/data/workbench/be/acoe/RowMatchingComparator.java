//package com.tyss.data.workbench.be.acoe;
//
//import java.util.ArrayList;
//import java.util.List;
//import java.util.Map;
//import java.util.Objects;
//
//public class RowMatchingComparator {
//
//    public static List<RowComparisonResult> compare(
//            List<Map<String, Object>> sourceRows,
//            List<Map<String, Object>> targetRows
//    ) {
//
//        List<RowComparisonResult> results = new ArrayList<>();
//        boolean[] targetUsed = new boolean[targetRows.size()];
//
//        for (Map<String, Object> srcRow : sourceRows) {
//
//            int bestIndex = -1;
//            int bestScore = -1;
//
//            for (int i = 0; i < targetRows.size(); i++) {
//                if (targetUsed[i]) continue;
//
//                int score = similarityScore(srcRow, targetRows.get(i));
//                if (score > bestScore) {
//                    bestScore = score;
//                    bestIndex = i;
//                }
//            }
//
//            if (bestIndex != -1 && bestScore > 0) {
//                targetUsed[bestIndex] = true;
//                results.add(
//                        RowComparisonResult.matched(
//                                srcRow,
//                                targetRows.get(bestIndex)
//                        )
//                );
//            } else {
//                results.add(RowComparisonResult.onlyInSource(srcRow));
//            }
//        }
//
//        // Remaining unmatched target rows
//        for (int i = 0; i < targetRows.size(); i++) {
//            if (!targetUsed[i]) {
//                results.add(RowComparisonResult.onlyInTarget(targetRows.get(i)));
//            }
//        }
//
//        return results;
//    }
//
//    private static int similarityScore(
//            Map<String, Object> src,
//            Map<String, Object> tgt
//    ) {
//        int score = 0;
//
//        for (String col : src.keySet()) {
//            Object sv = src.get(col);
//            Object tv = tgt.get(col);
//
//            if (Objects.equals(sv, tv)) {
//                score++;
//            }
//        }
//        return score;
//    }
//
//}
