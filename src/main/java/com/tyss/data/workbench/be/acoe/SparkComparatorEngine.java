//package com.tyss.data.workbench.be.acoe;
//
//import org.apache.spark.sql.*;
//import org.apache.spark.sql.types.*;
//
//import java.util.*;
//
//import static org.apache.spark.sql.functions.*;
//
//public class SparkComparatorEngine {
//
//    private static SparkSession spark() {
//        return SparkSession.builder()
//                .appName("ETL-Comparator")
//                .master("local[*]")   // local or cluster
//                .getOrCreate();
//    }
//
//    // =================================================
//    // PRIMARY KEY (SPARK)
//    // =================================================
//    public static List<RowComparisonResult> compareByPrimaryKey(
//            List<Map<String, Object>> sourceRows,
//            List<Map<String, Object>> targetRows,
//            String sourcePk,
//            String targetPk
//    ) {
//
//        SparkSession spark = spark();
//
//        Dataset<Row> srcDf = toDataFrame(spark, sourceRows).alias("s");
//        Dataset<Row> tgtDf = toDataFrame(spark, targetRows).alias("t");
//
//        Dataset<Row> joined =
//                srcDf.join(
//                        tgtDf,
//                        srcDf.col(sourcePk).equalTo(tgtDf.col(targetPk)),
//                        "full_outer"
//                );
//
//        return collectResults(joined, sourcePk, targetPk);
//    }
//
//    // =================================================
//    // JOIN KEYS (SPARK)
//    // =================================================
//    public static List<RowComparisonResult> compareByJoinKeys(
//            List<Map<String, Object>> sourceRows,
//            List<Map<String, Object>> targetRows,
//            List<String> joinKeys
//    ) {
//
//        SparkSession spark = spark();
//
//        Dataset<Row> srcDf = toDataFrame(spark, sourceRows).alias("s");
//        Dataset<Row> tgtDf = toDataFrame(spark, targetRows).alias("t");
//
//        Column cond = null;
//        for (String k : joinKeys) {
//            Column c = srcDf.col(k).equalTo(tgtDf.col(k));
//            cond = (cond == null) ? c : cond.and(c);
//        }
//
//        Dataset<Row> joined = srcDf.join(tgtDf, cond, "full_outer");
//
//        return collectResults(joined, joinKeys.get(0), joinKeys.get(0));
//    }
//
//    // =================================================
//    // RESULT COLLECTION
//    // =================================================
//    private static List<RowComparisonResult> collectResults(
//            Dataset<Row> joined,
//            String srcKey,
//            String tgtKey
//    ) {
//
//        List<RowComparisonResult> results = new ArrayList<>();
//
//        for (Row r : joined.collectAsList()) {
//
//            Map<String, Object> s = extractSide(r, "s");
//            Map<String, Object> t = extractSide(r, "t");
//
//            Object key =
//                    s != null ? s.get(srcKey) :
//                            t != null ? t.get(tgtKey) : "UNKNOWN";
//
//            if (s == null) {
//                results.add(RowComparisonResult.onlyInTarget(
//                        String.valueOf(key), t));
//            } else if (t == null) {
//                results.add(RowComparisonResult.onlyInSource(
//                        String.valueOf(key), s));
//            } else {
//                results.add(RowComparisonResult.matched(
//                        String.valueOf(key),
//                        s,
//                        t,
//                        JavaComparatorEngine.computeCellDiff(s, t)
//                ));
//            }
//        }
//
//        return results;
//    }
//
//    // =================================================
//    // HELPERS
//    // =================================================
//    private static Dataset<Row> toDataFrame(
//            SparkSession spark,
//            List<Map<String, Object>> rows
//    ) {
//        if (rows.isEmpty()) {
//            return spark.emptyDataFrame();
//        }
//
//        // infer schema dynamically
//        StructType schema = inferSchema(rows.get(0));
//
//        List<Row> sparkRows = new ArrayList<>();
//        for (Map<String, Object> map : rows) {
//            sparkRows.add(RowFactory.create(
//                    schema.fieldNames()
//                            .stream()
//                            .map(map::get)
//                            .toArray()
//            ));
//        }
//
//        return spark.createDataFrame(sparkRows, schema);
//    }
//
//    private static StructType inferSchema(Map<String, Object> row) {
//        List<StructField> fields = new ArrayList<>();
//        for (String k : row.keySet()) {
//            fields.add(DataTypes.createStructField(
//                    k, DataTypes.StringType, true
//            ));
//        }
//        return DataTypes.createStructType(fields);
//    }
//
//    private static Map<String, Object> extractSide(Row r, String alias) {
//
//        Map<String, Object> map = new LinkedHashMap<>();
//        boolean hasData = false;
//
//        for (String col : r.schema().fieldNames()) {
//            if (col.startsWith(alias + ".")) {
//                Object v = r.getAs(col);
//                map.put(col.substring(2), v);
//                if (v != null) hasData = true;
//            }
//        }
//        return hasData ? map : null;
//    }
//}
