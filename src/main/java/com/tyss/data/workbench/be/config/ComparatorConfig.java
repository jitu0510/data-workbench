package com.tyss.data.workbench.be.config;

import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * Centralized mapping of DB types -> Spark types and normalization helpers.
 * Extend this mapping for more DBs / types.
 */
@Component
public class ComparatorConfig {
    private final long broadcastThreshold = 10_000L; // rows threshold to broadcast

    // Example normalization table (expand as needed)
    private final Map<String, String> normalizedTypeToSpark = new HashMap<>();

    public ComparatorConfig() {
        normalizedTypeToSpark.put("string", "string");
        normalizedTypeToSpark.put("varchar", "string");
        normalizedTypeToSpark.put("text", "string");
        normalizedTypeToSpark.put("int", "long");
        normalizedTypeToSpark.put("integer", "long");
        normalizedTypeToSpark.put("bigint", "long");
        normalizedTypeToSpark.put("number", "decimal"); // oracle NUMBER -> decimal (adjust scale/precision if needed)
        normalizedTypeToSpark.put("decimal", "decimal");
        normalizedTypeToSpark.put("timestamp", "timestamp");
        normalizedTypeToSpark.put("date", "timestamp");
        normalizedTypeToSpark.put("double", "double");
        normalizedTypeToSpark.put("float", "double");
    }

    public String normalizeJdbcType(String rawType, String driverClassName) {
        if (rawType == null) return "string";
        rawType = rawType.toLowerCase();
        // quick contains checks
        if (rawType.contains("varchar") || rawType.contains("char") || rawType.contains("text")) return "string";
        if (rawType.contains("int") || rawType.contains("serial")) return "int";
        if (rawType.contains("bigint")) return "bigint";
        if (rawType.contains("number") || rawType.contains("numeric") || rawType.contains("decimal")) return "number";
        if (rawType.contains("timestamp") || rawType.contains("datetime")) return "timestamp";
        if (rawType.contains("date")) return "date";
        if (rawType.contains("float") || rawType.contains("double")) return "double";
        return "string";
    }

    public String getSparkTypeForNormalized(String normalized) {
        if (normalized == null) return "string";
        return normalizedTypeToSpark.getOrDefault(normalized.toLowerCase(), "string");
    }

    public long getBroadcastThreshold() { return broadcastThreshold; }
}

