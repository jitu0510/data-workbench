package com.tyss.data.workbench.be.acoe;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class Difference {

    private String columnName;
    private Object sourceValue;
    private Object targetValue;
}

