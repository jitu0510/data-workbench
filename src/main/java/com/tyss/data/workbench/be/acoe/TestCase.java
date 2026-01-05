package com.tyss.data.workbench.be.acoe;

import lombok.Data;

@Data
public class TestCase {

    private ComparatorParameters parameters;
    private DataComparator dataComparator;

    private String id;
    private String projectId;
    private String type;
}

