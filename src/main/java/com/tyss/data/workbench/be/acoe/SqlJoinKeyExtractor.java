package com.tyss.data.workbench.be.acoe;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class SqlJoinKeyExtractor {

    public static List<String> extractJoinKeys(String sql) {

        sql = normalizeSql(sql);

        Set<String> keys = new LinkedHashSet<>();

        Matcher joinMatcher = JOIN_ON_PATTERN.matcher(sql);

        while (joinMatcher.find()) {

            String onClause = joinMatcher.group(1);

            Matcher eqMatcher = EQUALITY_PATTERN.matcher(onClause);

            while (eqMatcher.find()) {
                // left alias.column
                String leftCol = eqMatcher.group(2);

                // right alias.column (child side)
                String rightCol = eqMatcher.group(4);

                // Prefer child column (industry convention)
                keys.add(rightCol);
            }
        }

        return new ArrayList<>(keys);
    }

    // ---------------- helper ----------------

    private static String normalizeSql(String sql) {
        return sql.replaceAll("\\s+", " ")
                .toLowerCase(Locale.ROOT);
    }

    private static final Pattern JOIN_ON_PATTERN =
            Pattern.compile("join\\s+[^\\s]+\\s+\\w+\\s+on\\s+([^j]+)");

    private static final Pattern EQUALITY_PATTERN =
            Pattern.compile("(\\w+)\\.(\\w+)\\s*=\\s*(\\w+)\\.(\\w+)");
}
