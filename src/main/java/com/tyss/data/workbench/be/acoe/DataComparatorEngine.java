package com.tyss.data.workbench.be.acoe;

import org.springframework.stereotype.Service;

import java.sql.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class DataComparatorEngine {

    public ComparisonResult run(
            ComparatorParameters params,
            DataComparator comparator
    ) throws Exception {

        List<Map<String, Object>> source =
                fetchData(params.getSourceConnection(),
                        comparator.getSourceQuery());

        List<Map<String, Object>> target =
                fetchData(params.getTargetConnection(),
                        comparator.getTargetQuery());

        System.out.println("SOURCE ROW COUNT = " + source.size());
        System.out.println("TARGET ROW COUNT = " + target.size());

        Map<String, FlatRecord> srcMap =
                flatten(source, params.getSourcePrimaryKey());

        Map<String, FlatRecord> tgtMap =
                flatten(target, params.getTargetPrimaryKey());

        ComparisonOutput output =
                compare(srcMap, tgtMap, comparator.getMappingList());

        String excelPath =
                ExcelReportWriter.write(output);

        return ComparisonResult.success(output, excelPath);
    }

    private List<Map<String, Object>> fetchData(
            ConnectionConfig cfg,
            String query
    ) throws Exception {

        Class.forName(cfg.getDriverClassName());

        try (Connection con = DriverManager.getConnection(
                cfg.getUrl(), cfg.getUsername(), cfg.getPassword());
             Statement st = con.createStatement();
             ResultSet rs = st.executeQuery(query)) {

            List<Map<String, Object>> rows = new ArrayList<>();
            ResultSetMetaData md = rs.getMetaData();

            while (rs.next()) {
                Map<String, Object> row = new LinkedHashMap<>();
                for (int i = 1; i <= md.getColumnCount(); i++) {
                    row.put(md.getColumnLabel(i).toLowerCase(), rs.getObject(i));
                }
                rows.add(row);
            }
            return rows;
        }
    }

    private Map<String, FlatRecord> flatten(
            List<Map<String, Object>> rows,
            String primaryKey
    ) {
        System.out.println(rows.size());
        System.out.println("PK: "+primaryKey);
        Map<String, FlatRecord> map = new LinkedHashMap<>();

        for (Map<String, Object> row : rows) {

            Object pkVal = row.get(primaryKey.toLowerCase());

            if (pkVal == null) {
                continue;
            }

            String pk = String.valueOf(pkVal);

            FlatRecord record =
                    map.computeIfAbsent(pk, k -> new FlatRecord(pk));

            record.merge(row);
        }

        return map;
    }


    public static ComparisonOutput compare(
            Map<String, FlatRecord> source,
            Map<String, FlatRecord> target,
            List<ColumnMapping> mappings
    ) {

        ComparisonOutput output = new ComparisonOutput();

        // A → B comparison
        for (Map.Entry<String, FlatRecord> e : source.entrySet()) {
            String pk = e.getKey();
            FlatRecord srcRecord = e.getValue();

            if (!target.containsKey(pk)) {
                output.onlyInSource(pk, srcRecord);
                continue;
            }

            FlatRecord tgtRecord = target.get(pk);

            List<Difference> diffs =
                    RecordComparator.compare(
                            srcRecord,
                            tgtRecord,
                            mappings
                    );

            if (!diffs.isEmpty()) {
                output.addDifference(pk, diffs);
            }
        }

        // B → A comparison
        for (Map.Entry<String, FlatRecord> e : target.entrySet()) {
            String pk = e.getKey();
            if (!source.containsKey(pk)) {
                output.onlyInTarget(pk, e.getValue());
            }
        }

        return output;
    }


}


