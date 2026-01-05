package com.tyss.data.workbench.be.data.model.entities;

import lombok.Data;

import java.util.List;
@Data
public class DataComparatorCheck {

    private List<Mapping> mappingList;
    private String sourceQuery;
    private String targetQuery;

}
