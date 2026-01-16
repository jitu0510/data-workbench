package com.tyss.data.workbench.be.acoe;


import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SqlTableExtractor {

    private static final Pattern FROM_PATTERN =
            Pattern.compile(
                    "\\bFROM\\s+([a-zA-Z0-9_\\.]+)",
                    Pattern.CASE_INSENSITIVE
            );

    private SqlTableExtractor() {}

    public static String extractTableName(String sql) {

        if (sql == null) return null;

        Matcher m = FROM_PATTERN.matcher(sql);
        if (m.find()) {
            return m.group(1);
        }
        return null;
    }
}

