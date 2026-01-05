package com.tyss.data.workbench.be.acoe;


import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class RecordComparator {

    public static List<Difference> compare(
            FlatRecord src,
            FlatRecord tgt,
            List<ColumnMapping> mappings
    ) {

        List<Difference> diffs = new ArrayList<>();

        Map<String, Object> s =
                src.getRows().get(0);   // deterministic first row
        Map<String, Object> t =
                tgt.getRows().get(0);

        for (ColumnMapping m : mappings) {
            Object sv = s.get(m.getSourceColumnName());
            Object tv = t.get(m.getTargetColumnName());

            if (!Objects.equals(sv, tv)) {
                diffs.add(new Difference(
                        m.getSourceColumnName(),
                        sv,
                        tv
                ));
            }
        }
        return diffs;
    }
}

