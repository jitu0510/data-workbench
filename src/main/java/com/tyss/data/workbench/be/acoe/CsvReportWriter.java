package com.tyss.data.workbench.be.acoe;


import com.tyss.data.workbench.be.acoe.entity.*;
import org.springframework.stereotype.Service;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.util.*;

@Service
public class CsvReportWriter {

    private static final String BASE_DIR = "C:\\ETL-Reports";

    private static final String COL_ROW_KEY = "ROW_KEY";
    private static final String COL_SIDE = "SIDE";
    private static final String COL_STATUS = "STATUS";

    // ======================================================
    // PUBLIC ENTRY POINT
    // ======================================================
    public static String writeJoinKeyDiffCsvReport(
            List<RowComparisonResult> results
    ) throws Exception {

        File dir = new File(BASE_DIR);
        if (!dir.exists()) dir.mkdirs();

        String reportDir =
                BASE_DIR + "\\join_key_csv_" + System.currentTimeMillis();
        new File(reportDir).mkdirs();

        // -------------------------
        // Determine columns
        // -------------------------
        Set<String> columnSet = new LinkedHashSet<>();
        for (RowComparisonResult r : results) {
            if (r.sourceRow != null) {
                columnSet.addAll(r.sourceRow.keySet());
                break;
            }
            if (r.targetRow != null) {
                columnSet.addAll(r.targetRow.keySet());
                break;
            }
        }
        List<String> columns = new ArrayList<>(columnSet);

        writeSummary(results, reportDir);
        writeOnlySource(results, columns, reportDir);
        writeOnlyTarget(results, columns, reportDir);
        writeComparison(results, columns, reportDir);
        writeMismatchedOnly(results, columns, reportDir);

        return reportDir;
    }

    // ======================================================
// RELATIONSHIP REPORT
// ======================================================
    // ======================================================
// RELATIONSHIP REPORT (supports composite keys)
// ======================================================
    // ======================================================
// RELATIONSHIP REPORT FROM TREE (RelationshipNode)
// ======================================================
    public static void writeRelationshipNodeReport(
            RelationshipNode root
    ) throws Exception {

        try (BufferedWriter bw = writer(BASE_DIR, "relationships.csv")) {

            // HEADER
            bw.write("PARENT_TABLE,CHILD_TABLE,PARENT_COLUMN,CHILD_COLUMN,CONSTRAINT_NAME\n");

            // RECURSIVE WALKER
            writeNodeRecursive(root, null, bw);
        }
    }

    private static void writeNodeRecursive(
            RelationshipNode current,
            RelationshipNode parent,
            BufferedWriter bw
    ) throws Exception {

        // If parent exists → write relationship row(s)
        if (parent != null && current.getFkColumns() != null) {

            for (TableRelationship.ColumnMapping map : current.getFkColumns()) {

                bw.write(escape(parent.getTable()));
                bw.write(",");
                bw.write(escape(current.getTable()));
                bw.write(",");
                bw.write(escape(map.getParentColumn()));
                bw.write(",");
                bw.write(escape(map.getChildColumn()));
                bw.write(",");
                bw.write(escape(map.getConstraintName()));
                bw.write("\n");
            }
        }

        // Recurse into children
        if (current.getChildren() != null) {
            for (RelationshipNode child : current.getChildren()) {
                writeNodeRecursive(child, current, bw);
            }
        }
    }


    public void generateDqReport(
            List<DqCsvReportRow> csvRows

    ) throws Exception {

        writeCsvReport(csvRows);
    }


    public void writeCsvReport(List<DqCsvReportRow> rows) throws Exception {

        try (BufferedWriter writer = new BufferedWriter(new FileWriter(BASE_DIR+ "\\Rules_csv_" + System.currentTimeMillis()+".csv"))) {

            writer.write("Primary Key,Column Name,Value,Valid,Errors");
            writer.newLine();

            for (DqCsvReportRow r : rows) {
                writer.write(
                        escape(String.valueOf(r.getPrimaryKey())) + "," +
                                escape(r.getColumnName()) + "," +
                                escape(String.valueOf(r.getValue())) + "," +
                                (r.isValid() ? "PASS" : "FAIL") + "," +
                                escape(String.join("; ", r.getErrors()))
                );
                writer.newLine();
            }
        }
    }

    // ======================================================
    // SUMMARY
    // ======================================================
    private static void writeSummary(
            List<RowComparisonResult> results,
            String dir
    ) throws Exception {

        int totalSource = 0, totalTarget = 0;
        int matched = 0, mismatched = 0;
        int onlySource = 0, onlyTarget = 0;

        for (RowComparisonResult r : results) {
            switch (r.type) {
                case ONLY_IN_SOURCE -> {
                    onlySource++;
                    totalSource++;
                }
                case ONLY_IN_TARGET -> {
                    onlyTarget++;
                    totalTarget++;
                }
                case MATCHED -> {
                    totalSource++;
                    totalTarget++;
                    boolean hasMismatch =
                            r.cellDiff != null &&
                                    r.cellDiff.values().stream().anyMatch(Boolean.TRUE::equals);
                    if (hasMismatch) mismatched++;
                    else matched++;
                }
            }
        }

        try (BufferedWriter bw = writer(dir, "summary.csv")) {
            bw.write("Metric,Count\n");
            bw.write("Total Source Rows," + totalSource + "\n");
            bw.write("Total Target Rows," + totalTarget + "\n");
            bw.write("Matched Rows," + matched + "\n");
            bw.write("Mismatched Rows," + mismatched + "\n");
            bw.write("Only In Source Rows," + onlySource + "\n");
            bw.write("Only In Target Rows," + onlyTarget + "\n");
        }
    }

    // ======================================================
    // ONLY IN SOURCE
    // ======================================================
    private static void writeOnlySource(
            List<RowComparisonResult> results,
            List<String> columns,
            String dir
    ) throws Exception {

        try (BufferedWriter bw = writer(dir, "only_in_source.csv")) {
            writeHeader(bw, columns);

            for (RowComparisonResult r : results) {
                if (r.type != RowComparisonResult.Type.ONLY_IN_SOURCE) continue;

                writeRow(
                        bw,
                        r.rowKey,
                        "SOURCE",
                        "ONLY_IN_SOURCE",
                        columns,
                        r.sourceRow
                );
            }
        }
    }

    // ======================================================
    // ONLY IN TARGET
    // ======================================================
    private static void writeOnlyTarget(
            List<RowComparisonResult> results,
            List<String> columns,
            String dir
    ) throws Exception {

        try (BufferedWriter bw = writer(dir, "only_in_target.csv")) {
            writeHeader(bw, columns);

            for (RowComparisonResult r : results) {
                if (r.type != RowComparisonResult.Type.ONLY_IN_TARGET) continue;

                writeRow(
                        bw,
                        r.rowKey,
                        "TARGET",
                        "ONLY_IN_TARGET",
                        columns,
                        r.targetRow
                );
            }
        }
    }

    // ======================================================
    // ROW & CELL COMPARISON
    // ======================================================
    private static void writeComparison(
            List<RowComparisonResult> results,
            List<String> columns,
            String dir
    ) throws Exception {

        try (BufferedWriter bw = writer(dir, "row_cell_comparison.csv")) {
            writeHeader(bw, columns);

            for (RowComparisonResult r : results) {

                if (r.type != RowComparisonResult.Type.MATCHED) continue;

                boolean hasMismatch =
                        r.cellDiff != null &&
                                r.cellDiff.values().stream().anyMatch(Boolean.TRUE::equals);

                String status = hasMismatch ? "MISMATCHED" : "MATCHED";

                // SOURCE
                writeRow(
                        bw,
                        r.rowKey,
                        "SOURCE",
                        status,
                        columns,
                        r.sourceRow
                );

                // TARGET
                writeRow(
                        bw,
                        r.rowKey,
                        "TARGET",
                        status,
                        columns,
                        r.targetRow
                );

                // EMPTY SPACER ROW
                bw.write("\n");
            }
        }
    }

    private static void writeMismatchedOnly(
            List<RowComparisonResult> results,
            List<String> columns,
            String dir
    ) throws Exception {

        try (BufferedWriter bw = writer(dir, "mismatched_only.csv")) {

            writeHeader(bw, columns);

            for (RowComparisonResult r : results) {

                if (r.type != RowComparisonResult.Type.MATCHED) continue;

                boolean hasMismatch =
                        r.cellDiff != null &&
                                r.cellDiff.values().stream().anyMatch(Boolean.TRUE::equals);

                if (!hasMismatch) continue;

                String status = "MISMATCHED";

                // SOURCE
                writeRow(
                        bw,
                        r.rowKey,
                        "SOURCE",
                        status,
                        columns,
                        r.sourceRow
                );

                // TARGET
                writeRow(
                        bw,
                        r.rowKey,
                        "TARGET",
                        status,
                        columns,
                        r.targetRow
                );

                // Spacer
                bw.write("\n");
            }
        }
    }


    // ======================================================
    // HELPERS
    // ======================================================
    private static void writeHeader(
            BufferedWriter bw,
            List<String> columns
    ) throws Exception {

        bw.write(COL_ROW_KEY + "," + COL_SIDE + "," + COL_STATUS);
        for (String c : columns) {
            bw.write("," + escape(c));
        }
        bw.write("\n");
    }

    private static void writeRow(
            BufferedWriter bw,
            String rowKey,
            String side,
            String status,
            List<String> columns,
            Map<String, Object> data
    ) throws Exception {

        bw.write(escape(rowKey));
        bw.write("," + side);
        bw.write("," + status);

        for (String col : columns) {
            Object v = data != null ? data.get(col) : null;
            bw.write("," + escape(v));
        }
        bw.write("\n");
    }

    private static BufferedWriter writer(String dir, String file)
            throws Exception {
        return new BufferedWriter(
                new FileWriter(dir + File.separator + file),
                1024 * 1024 // 1MB buffer (FAST)
        );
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

