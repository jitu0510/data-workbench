package com.tyss.data.workbench.be.acoe;

import com.tyss.data.workbench.be.acoe.entity.*;
import com.tyss.data.workbench.be.data.model.enums.CompareType;
import com.tyss.data.workbench.be.service.AmazonClientService;
import com.tyss.data.workbench.be.utils.CommonUtils;
import com.tyss.data.workbench.be.utils.Constants;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class CsvReportWriter {

    @Autowired
    private AmazonClientService amazonClientService;

    private static final String BASE_DIR = "C:\\ETL-Reports";
    private static final String COL_ROW_KEY = "ROW_KEY";
    private static final String COL_SIDE = "SIDE";
    private static final String COL_STATUS = "STATUS";

    private boolean isPassed = true;

    // ==========================================================
    // PUBLIC ENTRY POINT (Now accepts List<ColumnMapping>)
    // ==========================================================
    public String writeJoinKeyDiffCsvReport(
            List<RowComparisonResult> results,
            List<ColumnMapping> mappings
    ) throws Exception {

        File dir = new File(BASE_DIR);
        if (!dir.exists()) dir.mkdirs();

        String reportDir =
                BASE_DIR + "\\join_key_csv_" + System.currentTimeMillis();
        new File(reportDir).mkdirs();

        // Build source-column list only
        Set<String> columnSet = new LinkedHashSet<>();

        // ALWAYS build using mapping source columns
        for (ColumnMapping m : mappings) {
            columnSet.add(m.getSourceColumnName().toLowerCase());
        }

        List<String> columns = new ArrayList<>(columnSet);



        System.out.println(mappings);
        Map<String, String> columnMap = toMappingMap(mappings);

        writeSummary(results, reportDir);
        writeOnlySource(results, columns, reportDir, columnMap);
        writeOnlyTarget(results, columns, reportDir, columnMap);
        writeComparison(results, columns, reportDir, columnMap);
        writeMismatchedOnly(results, columns, reportDir, columnMap);

        return reportDir+"~acoe~"+isPassed;
    }

    public String writeJoinKeyDiffCsvReport(
            List<RowComparisonResult> results,
            List<ColumnMapping> mappings,
            List<String> compareType,
            String projectId,
            String executionId
    ) throws Exception {


        // 1. Create temp folder
        Path tempDir = CommonUtils.createTempDir("temp_execution_results"+UUID.randomUUID().toString());
        String folderName = "execution_result_" + System.currentTimeMillis();
        Path reportDir = tempDir.resolve(folderName);
        Files.createDirectories(reportDir);

        // Build mapping columns
        Set<String> columnSet = mappings.stream()
                .map(m -> m.getSourceColumnName().toLowerCase())
                .collect(Collectors.toCollection(LinkedHashSet::new));

        List<String> columns = new ArrayList<>(columnSet);
        Map<String, String> columnMap = toMappingMap(mappings);

        // 2. Write CSV files inside temp directory
        writeSummary(results, reportDir.toString());
        for(String type : compareType){
            if(type.equalsIgnoreCase("Only in A not in B")){
                writeOnlySource(results, columns, reportDir.toString(), columnMap);
            }
            if(type.equalsIgnoreCase("Only in B not in A")){
                writeOnlyTarget(results, columns, reportDir.toString(), columnMap);
            }
            if(type.equalsIgnoreCase("Difference")){
                writeMismatchedOnly(results, columns, reportDir.toString(), columnMap);
            }
        }
        writeComparison(results, columns, reportDir.toString(), columnMap);


        try {
            // 3. Zip the folder
            Path zipPath = CommonUtils.zipDirectory(reportDir);

            // 4. Upload to S3
            String s3Key = amazonClientService.uploadZipToS3(zipPath, projectId, executionId,folderName);

            // 5. Cleanup temp files
            CommonUtils.deleteDirectory(tempDir);
            Files.deleteIfExists(zipPath);

            return s3Key+"~acoe~"+isPassed;
        } catch (Exception ex) {
            // cleanup temp files even if error occurs
            CommonUtils.deleteDirectory(tempDir);
            throw ex;
        }
    }

    // ==========================================================
    // Convert mapping list → lookup map
    // ==========================================================
    private static Map<String, String> toMappingMap(List<ColumnMapping> mappings) {
        Map<String, String> map = new HashMap<>();
        if (mappings == null) return map;

        for (ColumnMapping m : mappings) {
            map.put(
                    m.getSourceColumnName().toLowerCase(),
                    m.getTargetColumnName().toLowerCase()
            );
        }
        return map;
    }


    // ==========================================================
    // SUMMARY REPORT
    // ==========================================================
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

    // ==========================================================
    // ONLY IN SOURCE
    // ==========================================================
    private void writeOnlySource(
            List<RowComparisonResult> results,
            List<String> columns,
            String dir,
            Map<String, String> mapping
    ) throws Exception {

        try (BufferedWriter bw = writer(dir, "only_in_source.csv")) {
            writeHeader(bw, columns);

            for (RowComparisonResult r : results) {
                if (r.type != RowComparisonResult.Type.ONLY_IN_SOURCE) continue;
                System.out.println("Setting isPassed 207");
                isPassed = false;
                writeRow(
                        bw,
                        r.rowKey,
                        "SOURCE",
                        "ONLY_IN_SOURCE",
                        columns,
                        r.sourceRow,
                        mapping
                );
            }
        }
    }

    // ==========================================================
    // ONLY IN TARGET
    // ==========================================================
    private void writeOnlyTarget(
            List<RowComparisonResult> results,
            List<String> columns,
            String dir,
            Map<String, String> mapping
    ) throws Exception {

        try (BufferedWriter bw = writer(dir, "only_in_target.csv")) {
            writeHeader(bw, columns);

            for (RowComparisonResult r : results) {
                if (r.type != RowComparisonResult.Type.ONLY_IN_TARGET) continue;
                System.out.println("Setting isPassed 237");
                isPassed = false;
                writeRow(
                        bw,
                        r.rowKey,
                        "TARGET",
                        "ONLY_IN_TARGET",
                        columns,
                        r.targetRow,
                        mapping
                );
            }
        }
    }

    // ==========================================================
    // MATCHED + DIFF REPORT
    // ==========================================================
    private static void writeComparison(
            List<RowComparisonResult> results,
            List<String> columns,
            String dir,
            Map<String, String> mapping
    ) throws Exception {

        try (BufferedWriter bw = writer(dir, "row_cell_comparison.csv")) {
            writeHeader(bw, columns);

            for (RowComparisonResult r : results) {

                if (r.type != RowComparisonResult.Type.MATCHED) continue;

                boolean hasMismatch =
                        r.cellDiff != null &&
                                r.cellDiff.values().stream().anyMatch(Boolean.TRUE::equals);

                String status = hasMismatch ? "MISMATCHED" : "MATCHED";

                writeRow(bw, r.rowKey, "SOURCE", status, columns, r.sourceRow, mapping);
                writeRow(bw, r.rowKey, "TARGET", status, columns, r.targetRow, mapping);

                bw.write("\n"); // spacer
            }
        }
    }

    // ==========================================================
    // MISMATCHED ONLY
    // ==========================================================
    private void writeMismatchedOnly(
            List<RowComparisonResult> results,
            List<String> columns,
            String dir,
            Map<String, String> mapping
    ) throws Exception {

        try (BufferedWriter bw = writer(dir, "mismatched_only.csv")) {
            writeHeader(bw, columns);

            for (RowComparisonResult r : results) {

                if (r.type != RowComparisonResult.Type.MATCHED) continue;

                boolean hasMismatch =
                        r.cellDiff != null &&
                                r.cellDiff.values().stream().anyMatch(Boolean.TRUE::equals);

                if(hasMismatch){
                    System.out.println("Setting isPassed 297");
                    isPassed = false;
                }
                if (!hasMismatch) continue;

                writeRow(bw, r.rowKey, "SOURCE", "MISMATCHED", columns, r.sourceRow, mapping);
                writeRow(bw, r.rowKey, "TARGET", "MISMATCHED", columns, r.targetRow, mapping);

                bw.write("\n"); // spacer
            }
        }
    }

    // ==========================================================
    // WRITE HEADER
    // ==========================================================
    private static void writeHeader(BufferedWriter bw, List<String> columns) throws Exception {
        bw.write(COL_ROW_KEY + "," + COL_SIDE + "," + COL_STATUS);
        for (String c : columns) {
            bw.write("," + escape(c));
        }
        bw.write("\n");
    }

    // ==========================================================
    // WRITE ROW (mapping-aware)
    // ==========================================================
    private static void writeRow(
            BufferedWriter bw,
            String rowKey,
            String side,
            String status,
            List<String> columns,
            Map<String, Object> data,
            Map<String, String> mapping
    ) throws Exception {

        bw.write(escape(rowKey));
        bw.write("," + side);
        bw.write("," + status);

        for (String col : columns) {

            Object value = null;

            if (data != null) {

                String sourceCol = col.toLowerCase();

                if (side.equals("SOURCE")) {
                    value = data.get(sourceCol);
                } else {
                    String targetCol = mapping.getOrDefault(sourceCol, sourceCol);

                    // *** SUPER IMPORTANT FIX ***
                    // Make lookup case-insensitive against targetRow
                    value = data.get(targetCol.toLowerCase());
                }
            }

            bw.write("," + escape(value));
        }

        bw.write("\n");
    }



    // ==========================================================
    // HELPERS
    // ==========================================================
    private static BufferedWriter writer(String dir, String file)
            throws Exception {
        return new BufferedWriter(
                new FileWriter(dir + File.separator + file),
                1024 * 1024
        );
    }

    public void generateDqReport(
            List<DqCsvReportRow> csvRows,
            Path reportFolder

    ) throws Exception {

        writeCsvReport(csvRows, reportFolder);
    }

    public void writeCsvReport(List<DqCsvReportRow> rows, Path reportFolder) throws Exception {

        // Ensure folder exists
        Files.createDirectories(reportFolder);

        String fileName = "Rules_csv_" + System.currentTimeMillis() + ".csv";
        Path csvPath = reportFolder.resolve(fileName);

        try (BufferedWriter writer = Files.newBufferedWriter(csvPath)) {

            writer.write("Primary Key,Column Name,Value,Valid,Errors");
            writer.newLine();

            for (DqCsvReportRow r : rows) {
                writer.write(
                        escape(String.valueOf(r.getPrimaryKey())) + "," +
                                escape(r.getColumnName()) + "," +
                                escape(String.valueOf(r.getValue())) + "," +
                                (r.isValid() ? Constants.PASSED : Constants.FAILED) + "," +
                                escape(String.join("; ", r.getErrors()))
                );
                writer.newLine();
            }
        }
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
