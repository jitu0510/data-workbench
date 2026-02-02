package com.tyss.data.workbench.be.acoe;

import com.tyss.data.workbench.be.acoe.entity.ColumnQualityRule;
import com.tyss.data.workbench.be.acoe.entity.RuleValidationResult;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Pattern;

@Service
public class DataQualityRuleValidator {

    public RuleValidationResult validate(String columnName, Object value, ColumnQualityRule rule) {
        List<String> errors = new ArrayList<>();

        // -----------------------------
        // 1. Nullability check
        // -----------------------------
        String strValue = value!=null ? value.toString().trim() : null;
        if (value == null) {
            if (Boolean.FALSE.equals(rule.getAllowNull())) {
                errors.add("Null value not allowed");
            }
            return buildResult(columnName, errors, strValue);
        }



        // -----------------------------
        // 2. Min Length check
        // -----------------------------
        if (rule.getMinLength() != null && strValue.length() < rule.getMinLength()) {
            errors.add("Length is less than minimum allowed: " + rule.getMinLength());
        }

        // -----------------------------
        // 3. Max Length check
        // -----------------------------
        if (rule.getMaxLength() != null && strValue.length() > rule.getMaxLength()) {
            errors.add("Length exceeds maximum allowed: " + rule.getMaxLength());
        }

        // -----------------------------
        // 4. Regex Pattern check
        // -----------------------------
        if (rule.getRegexPattern() != null) {
            if (!Pattern.matches(rule.getRegexPattern(), strValue)) {
                errors.add("Value does not match required pattern: " + rule.getRegexPattern());
            }
        }

        // -----------------------------
        // 5. Expected Values check
        // -----------------------------
        if (rule.getExpectedValues() != null && !rule.getExpectedValues().isEmpty()) {
            if (!rule.getExpectedValues().contains(strValue)) {
                errors.add("Value not in expected values: " + rule.getExpectedValues());
            }
        }

        // -----------------------------
        // 6. Numeric Checks (minValue / maxValue)
        // -----------------------------
        if (rule.getMinValue() != null || rule.getMaxValue() != null) {
            try {
                double numeric = Double.parseDouble(strValue);

                if (rule.getMinValue() != null && numeric < rule.getMinValue()) {
                    errors.add("Value is less than minimum allowed: " + rule.getMinValue());
                }
                if (rule.getMaxValue() != null && numeric > rule.getMaxValue()) {
                    errors.add("Value exceeds maximum allowed: " + rule.getMaxValue());
                }

            } catch (NumberFormatException ex) {
                errors.add("Value is not numeric but numeric validation is configured");
            }
        }

        return buildResult(columnName, errors, strValue);
    }

    // Helper method
    private RuleValidationResult buildResult(String columnName, List<String> errors, String value) {
        return RuleValidationResult.builder()
                .columnName(columnName)
                .valid(errors.isEmpty())
                .errors(errors)
                .value(value)
                .build();
    }
}
