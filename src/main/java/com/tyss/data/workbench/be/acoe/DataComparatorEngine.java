package com.tyss.data.workbench.be.acoe;

import org.springframework.stereotype.Service;

import java.sql.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class DataComparatorEngine {

    /**
     * Main entry used by ComparatorExecutionService
     */
    public List<RowComparisonResult> run(
            ComparatorParameters params,
            DataComparator comparator
    ) throws Exception {

        // ------------------------------------
        // 1️⃣ Fetch source & target data
        // ------------------------------------
        List<Map<String, Object>> source =
                fetchData(
                        params.getSourceConnection(),
                        comparator.getSourceQuery()
                );

        List<Map<String, Object>> target =
                fetchData(
                        params.getTargetConnection(),
                        comparator.getTargetQuery()
                );

        System.out.println("SOURCE ROW COUNT = " + source.size());
        System.out.println("TARGET ROW COUNT = " + target.size());

        // ------------------------------------
        // 2️⃣ Extract JOIN keys automatically
        // ------------------------------------
        List<String> joinKeys =
                SqlJoinKeyExtractor.extractJoinKeys(
                        comparator.getSourceQuery()
                );

        if (joinKeys.isEmpty()) {
            throw new IllegalStateException(
                    "Unable to extract JOIN keys from SQL. " +
                            "Cannot perform row-level comparison."
            );
        }

        System.out.println("JOIN KEYS = " + joinKeys);

        // ------------------------------------
        // 3️⃣ Compare rows using JOIN keys
        // ------------------------------------
        return JoinKeyRowComparator.compare(
                source,
                target,
                joinKeys
        );
    }

    /**
     * JDBC fetch (unchanged, but PUBLIC)
     */
    public List<Map<String, Object>> fetchData(
            ConnectionConfig cfg,
            String query
    ) throws Exception {

        Class.forName(cfg.getDriverClassName());

        try (Connection con = DriverManager.getConnection(
                cfg.getUrl(),
                cfg.getUsername(),
                cfg.getPassword());
             Statement st = con.createStatement();
             ResultSet rs = st.executeQuery(query)) {

            List<Map<String, Object>> rows = new ArrayList<>();
            ResultSetMetaData md = rs.getMetaData();

            while (rs.next()) {
                Map<String, Object> row = new LinkedHashMap<>();
                for (int i = 1; i <= md.getColumnCount(); i++) {
                    row.put(
                            md.getColumnLabel(i).toLowerCase(),
                            rs.getObject(i)
                    );
                }
                rows.add(row);
            }
            return rows;
        }
    }
}
