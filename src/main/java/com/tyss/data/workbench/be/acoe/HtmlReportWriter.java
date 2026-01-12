package com.tyss.data.workbench.be.acoe;

import java.io.File;
import java.io.FileWriter;
import java.util.*;

public class HtmlReportWriter {

    private static final String BASE_DIR = "C:\\ETL-Reports";
    private static final int PAGE_SIZE = 50; // groups per page

    // ======================================================
    // PUBLIC ENTRY POINT
    // ======================================================
    public static String writeJoinKeyDiffHtmlReport(
            List<RowComparisonResult> results
    ) throws Exception {

        File dir = new File(BASE_DIR);
        if (!dir.exists()) dir.mkdirs();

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

        StringBuilder html = new StringBuilder();
        html.append(htmlHeader());
        html.append(summaryCards(totalSource, totalTarget, matched, mismatched, onlySource, onlyTarget));
        html.append(tabButtons());
        html.append(compareTable(results, columns));
        html.append(onlyTable(results, columns, RowComparisonResult.Type.ONLY_IN_SOURCE));
        html.append(onlyTable(results, columns, RowComparisonResult.Type.ONLY_IN_TARGET));
        html.append(htmlFooter());

        String path = BASE_DIR + "\\join_key_cell_diff_" + System.currentTimeMillis() + ".html";
        try (FileWriter fw = new FileWriter(path)) {
            fw.write(html.toString());
        }
        return path;
    }

    // ======================================================
    // HTML HEADER + SCRIPT
    // ======================================================
    private static String htmlHeader() {
        return """
<!DOCTYPE html>
<html>
<head>
<meta charset="UTF-8">
<title>ETL Comparison Report</title>

<style>
body {
    font-family: Inter, Arial, sans-serif;
    background: #f4f6fb;
    margin: 0;
    padding: 20px;
}

h1 {
    margin-bottom: 16px;
}

.cards {
    display: grid;
    grid-template-columns: repeat(6, 1fr);
    gap: 14px;
    margin-bottom: 20px;
}

.card {
    background: white;
    border-radius: 10px;
    padding: 16px;
    text-align: center;
    box-shadow: 0 4px 10px rgba(0,0,0,.08);
}

.card h2 {
    margin: 0;
    font-size: 22px;
}

.tabs {
    margin-bottom: 10px;
}

.tabs button {
    padding: 10px 18px;
    margin-right: 8px;
    border: none;
    border-radius: 8px;
    background: #e5e7eb;
    cursor: pointer;
    font-weight: 600;
}

.tabs button.active {
    background: #4f46e5;
    color: white;
}

table {
    width: 100%%;
    border-collapse: collapse;
    background: white;
    margin-top: 12px;
}

th {
    position: sticky;
    top: 0;
    background: #eef2ff;
    z-index: 1;
}

th, td {
    border: 1px solid #d1d5db;
    padding: 8px;
    font-size: 13px;
    white-space: nowrap;
}

tr.src { background: #e0f2fe; }
tr.tgt { background: #f3e8ff; }
tr.only-src { background: #fef9c3; }
tr.only-tgt { background: #ffedd5; }

td.mismatch {
    background: #fecaca;
    font-weight: bold;
}

tr.spacer td {
    border: none;
    height: 8px;
    background: #f4f6fb;
}

.pagination {
    margin-top: 10px;
    text-align: right;
}

.pagination button {
    padding: 6px 12px;
    margin-left: 6px;
    border-radius: 6px;
    border: 1px solid #d1d5db;
    cursor: pointer;
}

.hidden {
    display: none;
}
</style>

<script>
function showTab(id) {
    document.querySelectorAll(".tab").forEach(t => t.classList.add("hidden"));
    document.getElementById(id).classList.remove("hidden");

    document.querySelectorAll(".tabs button")
        .forEach(b => b.classList.remove("active"));
    document.getElementById("btn-" + id).classList.add("active");

    showPage(id, 1);
}

function showPage(tabId, page) {
    const groups = document.querySelectorAll(`#${tabId} .group`);
    const pageSize = %d;
    const totalPages = Math.max(1, Math.ceil(groups.length / pageSize));

    groups.forEach((g, i) => {
        g.style.display =
            (i >= (page - 1) * pageSize && i < page * pageSize) ? "" : "none";
    });

    document.getElementById(tabId + "-page").innerText =
        "Page " + page + " of " + totalPages;

    document.getElementById(tabId + "-prev").disabled = (page <= 1);
    document.getElementById(tabId + "-next").disabled = (page >= totalPages);

    document.getElementById(tabId + "-prev").onclick =
        () => showPage(tabId, page - 1);

    document.getElementById(tabId + "-next").onclick =
        () => showPage(tabId, page + 1);
}
</script>

</head>
<body>

<h1>ETL Row & Cell Comparison Report</h1>
""".formatted(PAGE_SIZE);
    }




    private static String htmlFooter() {
        return "</body></html>";
    }

    // ======================================================
    // SUMMARY
    // ======================================================
    private static String summaryCards(
            int src, int tgt, int matched, int mismatched, int onlySrc, int onlyTgt
    ) {
        return """
<div class="cards">
  <div class="card"><h2>%d</h2>Total Source</div>
  <div class="card"><h2>%d</h2>Total Target</div>
  <div class="card"><h2>%d</h2>Matched</div>
  <div class="card"><h2>%d</h2>Mismatched</div>
  <div class="card"><h2>%d</h2>Only Source</div>
  <div class="card"><h2>%d</h2>Only Target</div>
</div>
""".formatted(src, tgt, matched, mismatched, onlySrc, onlyTgt);
    }

    private static String tabButtons() {
        return """
<div class="tabs">
  <button id="btn-compare" class="active" onclick="showTab('compare')">Row Comparison</button>
  <button id="btn-src" onclick="showTab('src')">Only In Source</button>
  <button id="btn-tgt" onclick="showTab('tgt')">Only In Target</button>
</div>
""";
    }

    // ======================================================
    // TABLES
    // ======================================================
    private static String compareTable(List<RowComparisonResult> results, List<String> columns) {
        StringBuilder sb = new StringBuilder();
        sb.append("<div id='compare' class='tab'>");
        sb.append(tableHeader(columns));

        for (RowComparisonResult r : results) {
            if (r.type != RowComparisonResult.Type.MATCHED) continue;

            boolean mismatch =
                    r.cellDiff != null &&
                            r.cellDiff.values().stream().anyMatch(Boolean.TRUE::equals);

            sb.append("<tbody class='group'>");
            sb.append(renderRow(r.rowKey, "SOURCE", mismatch ? "MISMATCHED" : "MATCHED",
                    "src", columns, r.sourceRow, r.cellDiff));
            sb.append(renderRow(r.rowKey, "TARGET", mismatch ? "MISMATCHED" : "MATCHED",
                    "tgt", columns, r.targetRow, r.cellDiff));
            sb.append("<tr class='spacer'><td colspan='").append(columns.size() + 3).append("'></td></tr>");
            sb.append("</tbody>");
        }

        sb.append("</table>").append(pagination("compare")).append("</div>");
        return sb.toString();
    }

    private static String onlyTable(
            List<RowComparisonResult> results,
            List<String> columns,
            RowComparisonResult.Type type
    ) {
        String id = type == RowComparisonResult.Type.ONLY_IN_SOURCE ? "src" : "tgt";
        String rowClass = type == RowComparisonResult.Type.ONLY_IN_SOURCE ? "only-src" : "only-tgt";
        String side = type == RowComparisonResult.Type.ONLY_IN_SOURCE ? "SOURCE" : "TARGET";

        StringBuilder sb = new StringBuilder();
        sb.append("<div id='").append(id).append("' class='tab hidden'>");
        sb.append(tableHeader(columns));

        for (RowComparisonResult r : results) {
            if (r.type != type) continue;
            sb.append("<tbody class='group'>");
            sb.append(renderRow(r.rowKey, side, type.name(),
                    rowClass, columns,
                    type == RowComparisonResult.Type.ONLY_IN_SOURCE ? r.sourceRow : r.targetRow,
                    null));
            sb.append("</tbody>");
        }

        sb.append("</table>").append(pagination(id)).append("</div>");
        return sb.toString();
    }

    private static String tableHeader(List<String> columns) {
        StringBuilder sb = new StringBuilder("<table><tr>");
        sb.append("<th>ROW_KEY</th><th>SIDE</th><th>STATUS</th>");
        for (String c : columns) sb.append("<th>").append(c).append("</th>");
        sb.append("</tr>");
        return sb.toString();
    }

    private static String pagination(String id) {
        return """
<div class="pagination">
  <span id="%s-page"></span>
  <button id="%s-prev">Prev</button>
  <button id="%s-next">Next</button>
</div>
<script>showPage('%s', 1);</script>
""".formatted(id, id, id, id);
    }

    // ======================================================
    // ROW
    // ======================================================
    private static String renderRow(
            String key,
            String side,
            String status,
            String rowClass,
            List<String> columns,
            Map<String, Object> data,
            Map<String, Boolean> diff
    ) {
        StringBuilder sb = new StringBuilder();
        sb.append("<tr class='").append(rowClass).append("'>");
        sb.append("<td>").append(key).append("</td>");
        sb.append("<td>").append(side).append("</td>");
        sb.append("<td>").append(status).append("</td>");

        for (String c : columns) {
            Object v = data != null ? data.get(c) : "";
            boolean mismatch = diff != null && Boolean.TRUE.equals(diff.get(c));
            sb.append("<td class='").append(mismatch ? "mismatch" : "").append("'>")
                    .append(v == null ? "" : v)
                    .append("</td>");
        }
        sb.append("</tr>");
        return sb.toString();
    }
}
