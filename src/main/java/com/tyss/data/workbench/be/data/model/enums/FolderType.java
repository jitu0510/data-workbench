package com.tyss.data.workbench.be.data.model.enums;

public enum FolderType {

    CERTIFICATES("CERTIFICATES"),
    MAPPING_FILES("MAPPING_FILES"),
    DB_FILES("DB_FILES");

    private final String value;

    FolderType(String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }

    public static FolderType fromValue(String value) {
        for (FolderType type : FolderType.values()) {
            if (type.value.equalsIgnoreCase(value)) {
                return type;
            }
        }
        throw new IllegalArgumentException("Invalid FolderType: " + value);
    }
}
