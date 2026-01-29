package com.tyss.data.workbench.be.data.model.entities;

import com.tyss.data.workbench.be.acoe.ColumnMapping;
import lombok.Data;

import java.util.List;
@Data
public class DataComparatorCheck {

    private List<Mapping> mappingList;
    private Object sourceQuery;   // String OR List<Map<String,Object>>
    private Object targetQuery;   // String OR List<Map<String,Object>>

}
