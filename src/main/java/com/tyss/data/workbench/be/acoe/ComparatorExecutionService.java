package com.tyss.data.workbench.be.acoe;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tyss.data.workbench.be.data.model.entities.Project;
import com.tyss.data.workbench.be.data.model.entities.Result;
import com.tyss.data.workbench.be.data.model.entities.TestCase;
import com.tyss.data.workbench.be.data.model.entities.User;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class ComparatorExecutionService {

    private final DataComparatorEngine dataComparatorEngine;

    public ComparatorExecutionService(DataComparatorEngine engine) {
        this.dataComparatorEngine = engine;
    }

    public Result executeComparator(
            TestCase testCase,
            Project project,
            User user
    ) throws Exception {

        // ------------------------------------
        // 1️⃣ Deserialize configs safely
        // ------------------------------------
        ObjectMapper mapper = new ObjectMapper()
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

        ComparatorParameters params =
                mapper.convertValue(testCase.getParameters(), ComparatorParameters.class);

        DataComparator comparator =
                mapper.convertValue(testCase.getDataComparator(), DataComparator.class);

        // ------------------------------------
        // 2️⃣ Fetch source & target rows
        // ------------------------------------
        List<Map<String, Object>> sourceRows =
                dataComparatorEngine.fetchData(
                        params.getSourceConnection(),
                        comparator.getSourceQuery()
                );

        List<Map<String, Object>> targetRows =
                dataComparatorEngine.fetchData(
                        params.getTargetConnection(),
                        comparator.getTargetQuery()
                );

        // ------------------------------------
        // 3️⃣ Extract JOIN keys from SQL
        // ------------------------------------
        List<String> joinKeys =
                SqlJoinKeyExtractor.extractJoinKeys(
                        comparator.getSourceQuery()
                );

        if (joinKeys.isEmpty()) {
            throw new IllegalStateException(
                    "Unable to extract JOIN keys from SQL. Cannot perform row comparison."
            );
        }

        // ------------------------------------
        // 4️⃣ Compare rows using JOIN keys
        // ------------------------------------
        List<RowComparisonResult> comparisonResults =
                JoinKeyRowComparator.compare(
                        sourceRows,
                        targetRows,
                        joinKeys
                );

        // ------------------------------------
        // 5️⃣ Generate Excel report
        // ------------------------------------
        String reportPath =
                ExcelReportWriter.writeJoinKeyDiffReport(
                        comparisonResults
                );

        // ------------------------------------
        // 6️⃣ Build Result entity
        // ------------------------------------
        Result result = new Result();
        result.setTestCaseId(testCase.getId());
        result.setProjectId(project.getProjectId());
        result.setProjectName(project.getProjectName());
        result.setExecutionId(UUID.randomUUID().toString());
        result.setReportPath(reportPath);

        result.setCreateEntity(user.getUsername(), user.getEmail());
        result.setModifiedEntity(user.getUsername(), user.getEmail());

        return result;
    }
}
