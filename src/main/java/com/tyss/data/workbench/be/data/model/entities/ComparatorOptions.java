package com.tyss.data.workbench.be.data.model.entities;

import lombok.Data;

@Data
public class ComparatorOptions {

    private boolean trimAllStrings;
    private boolean ignoreNullVsEmpty;
    private String timezone; // UTC
}

