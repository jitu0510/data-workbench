package com.tyss.data.workbench.be.data.model.dto;

import com.tyss.data.workbench.be.data.model.entities.Mapping;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.apache.spark.sql.Dataset;
import org.apache.spark.sql.Row;

import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResultDto {

    Map<String, Object> parameters;
    Dataset<Row> sourceData;
    Dataset<Row> targetData;
    Dataset<Row> sourceDataAligned;
    Dataset<Row> missingInTarget;
    Dataset<Row> extraInTarget;
    Dataset<Row> mismatchedData;
    List<Mapping> mappings;
    Long sourceDuplicateCount;
    Long targetDuplicateCount;
}
