package com.tyss.data.workbench.be.acoe;

import com.tyss.data.workbench.be.data.model.entities.Mapping;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.util.List;
import java.util.Map;

public class CsvReportWriterForMapping {

    private static final String BASE_DIR = "C:\\ETL-Reports";

    public static String writeJoinKeyDiffCsvReport(
            List<RowComparisonResult> results,
            List<Mapping> mappings
    ) throws Exception {

        System.out.println(results);
        File baseDir = new File(BASE_DIR);
        if (!baseDir.exists()) baseDir.mkdirs();

        String reportDir =
                BASE_DIR + "\\join_key_csv_" + System.currentTimeMillis();
        new File(reportDir).mkdirs();

        writeComparison(results, mappings, reportDir);
        return reportDir;
    }

    // ======================================================
    // COMPARISON SHEET (MAIN CSV)
    // ======================================================
    private static void writeComparison(
            List<RowComparisonResult> results,
            List<Mapping> mappings,
            String dir
    ) throws Exception {

        //System.out.println("Results: "+results);
        try (BufferedWriter bw = writer(dir, "row_cell_comparison.csv")) {

            writeHeader(bw, mappings);

            for (RowComparisonResult r : results) {

                if (r.type == RowComparisonResult.Type.MATCHED) {
                    // use existing status (already computed)
                    String status = r.cellDiff.values().stream().anyMatch(Boolean.TRUE::equals)
                            ? "MISMATCHED"
                            : "MATCHED";

                    // SOURCE
                    writeRow(bw, r.rowKey, "SOURCE", status,
                            mappings, r.sourceRow, null);

                    // TARGET
                    writeRow(bw, r.rowKey, "TARGET", status,
                            mappings, null, r.targetRow);

                    bw.write("\n"); // spacer
                }

                else if (r.type == RowComparisonResult.Type.ONLY_IN_SOURCE) {
                    writeRow(bw, r.rowKey, "SOURCE", "ONLY_IN_SOURCE",
                            mappings, r.sourceRow, null);
                }

                else if (r.type == RowComparisonResult.Type.ONLY_IN_TARGET) {
                    writeRow(bw, r.rowKey, "TARGET", "ONLY_IN_TARGET",
                            mappings, null, r.targetRow);
                }
            }
        }
    }

    // ======================================================
    // HEADER
    // ======================================================
    private static void writeHeader(
            BufferedWriter bw,
            List<Mapping> mappings
    ) throws Exception {

        bw.write("ROW_KEY,SIDE,STATUS");

        for (Mapping m : mappings) {
            // Header format REQUIRED:   EMP_ID vs ID
            bw.write("," + m.getSourceColumnName() + " vs " + m.getTargetColumnName());
        }
        bw.write("\n");
    }

    // ======================================================
    // ROW OUTPUT
    // ======================================================
    private static void writeRow(
            BufferedWriter bw,
            String rowKey,
            String side,
            String status,
            List<Mapping> mappings,
            Map<String, Object> sourceRow,
            Map<String, Object> targetRow
    ) throws Exception {

        bw.write(escape(rowKey));
        bw.write("," + side);
        bw.write("," + status);

        for (Mapping m : mappings) {

            Object value;

            if ("SOURCE".equals(side)) {
                value = getCaseInsensitive(sourceRow, m.getSourceColumnName());
            } else {
                value = getCaseInsensitive(targetRow, m.getTargetColumnName());
            }

            bw.write("," + escape(value));
        }

        bw.write("\n");
    }

    // ======================================================
    // UTIL METHODS
    // ======================================================
    private static BufferedWriter writer(String dir, String file)
            throws Exception {
        return new BufferedWriter(
                new FileWriter(dir + File.separator + file),
                1024 * 1024
        );
    }

    private static Object getCaseInsensitive(Map<String, Object> row, String key) {
        if (row == null || key == null) return null;

        for (Map.Entry<String, Object> e : row.entrySet()) {
            if (e.getKey().equalsIgnoreCase(key)) {
                return e.getValue();
            }
        }
        return null;
    }

    private static String escape(Object v) {
        if (v == null) return "";
        String s = String.valueOf(v);
        if (s.contains(",") || s.contains("\"") || s.contains("\n")) {
            s = s.replace("\"", "\"\"");
            return "\"" + s + "\"";
        }
        return s;
    }
}
