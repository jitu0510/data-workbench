package com.tyss.data.workbench.be.acoe;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tyss.data.workbench.be.data.model.entities.Project;
import com.tyss.data.workbench.be.data.model.entities.Result;
import com.tyss.data.workbench.be.data.model.entities.User;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class ComparatorExecutionService {

    @Autowired
    private DataComparatorEngine comparatorEngine;

    private final ObjectMapper mapper = new ObjectMapper();

    public Result executeComparator(
            com.tyss.data.workbench.be.data.model.entities.TestCase testCase,
            Project project,
            User user
    ) throws Exception {

        // 🔥 Convert JSON → Typed Parameters
        ComparatorParameters params =
                mapper.convertValue(
                        testCase.getParameters(),
                        ComparatorParameters.class
                );

        // 🔥 Convert DataComparatorCheck → DataComparator
        DataComparator comparator =
                mapper.convertValue(
                        testCase.getDataComparator(),
                        DataComparator.class
                );

        ComparisonResult comparison =
                comparatorEngine.run(params, comparator);

        Result result = new Result();
        result.setTestCaseId(testCase.getId());
        result.setProjectId(project.getProjectId());
        result.setProjectName(project.getProjectName());
        result.setExecutionId(UUID.randomUUID().toString());
        result.setReportPath(comparison.getExcelPath());
        result.setSummary(comparison.getSummary());

        result.setCreateEntity(user.getUsername(), user.getEmail());
        result.setModifiedEntity(user.getUsername(), user.getEmail());

        return result;
    }
}

