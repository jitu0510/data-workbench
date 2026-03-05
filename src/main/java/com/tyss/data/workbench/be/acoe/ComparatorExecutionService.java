package com.tyss.data.workbench.be.acoe;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tyss.data.workbench.be.dao.ResultDao;
import com.tyss.data.workbench.be.data.model.entities.Project;
import com.tyss.data.workbench.be.data.model.entities.Result;
import com.tyss.data.workbench.be.data.model.entities.TestCase;
import com.tyss.data.workbench.be.data.model.entities.User;
import com.tyss.data.workbench.be.utils.Constants;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.*;

@Service
public class ComparatorExecutionService {

    private final DataComparatorEngine dataComparatorEngine;
    private final ResultDao resultDao;
    public ComparatorExecutionService(DataComparatorEngine engine, ResultDao resultDao) {
        this.dataComparatorEngine = engine;
        this.resultDao = resultDao;
    }

    @Autowired
    private DataComparatorEngineForMapping dataComparatorEngineForMapping;

    @Autowired
    private CsvReportWriter csvReportWriter;

    public Result executeComparator(
            TestCase testCase,
            Project project,
            User user,
            String executionId
    ) {

        try {
            long st = System.currentTimeMillis();
            // ------------------------------------
            // 1️⃣ Deserialize configs safely
            // ------------------------------------
            ObjectMapper mapper = new ObjectMapper()
                    .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

            ComparatorParameters params =
                    mapper.convertValue(
                            testCase.getParameters(),
                            ComparatorParameters.class
                    );

            DataComparator comparator =
                    mapper.convertValue(
                            testCase.getDataComparator(),
                            DataComparator.class
                    );

            // ------------------------------------
            //  Run comparison (engine handles everything)
            // ------------------------------------
            List<RowComparisonResult> comparisonResults =
                    //  dataComparatorEngineForMapping.run(params, comparator, testCase.getDataComparator().getMappingList());
                    dataComparatorEngine.run(params, comparator);

            System.out.println("RowComparisonResult: "+comparisonResults);

            // ------------------------------------
            //  Generate Excel report
            // ------------------------------------

//         ExcelReportWriter.writeJoinKeyDiffReport(
//                        comparisonResults
//                );

            // String reportPath = CsvReportWriterForMapping.writeJoinKeyDiffCsvReport(comparisonResults, testCase.getDataComparator().getMappingList());
            //System.out.println(comparisonResults);

            //String reportPath = CsvReportWriter.writeJoinKeyDiffCsvReport(comparisonResults, comparator.getMappingList());
            String returnedValue = csvReportWriter.writeJoinKeyDiffCsvReport(comparisonResults, comparator.getMappingList(), params.getCompareType(), project.getProjectId(), executionId);
            System.out.println(returnedValue);
            String reportPath = returnedValue.split("~acoe~")[0];
            System.out.println(returnedValue);
            String isPassed = returnedValue.split("~acoe~")[1];

            // HtmlReportWriter.writeJoinKeyDiffHtmlReport(comparisonResults);

            // ------------------------------------
            // Build Result entity
            // ------------------------------------
            Result result = new Result();
            result.setTestCaseId(testCase.getId());
            result.setProjectId(project.getProjectId());
            result.setProjectName(project.getProjectName());
            result.setExecutionId(executionId);
            result.setTestCaseName(testCase.getName());
            result.setReportPath(reportPath);
            result.setResultFileName(reportPath);
            result.setCreateEntity(user.getUsername(), user.getEmail());
            result.setModifiedEntity(user.getUsername(), user.getEmail());
            Map map = new LinkedHashMap<String, Object>();
            map.put("datasetARecordCount", 0);
            map.put("datasetBRecordCount", 0);
            map.put("matchingRecordDatasetA", 0);
            map.put("matchingRecordDatasetB", 0);
            map.put("missingInTarget", new ArrayList<>());
            map.put("extraInTarget", new ArrayList<>());
            map.put("mismatchedData", new ArrayList<>());

            result.setResults(map);

            if (Objects.nonNull(executionId)) {
                Result dbResult = resultDao.findExecutionResultById(executionId);
                dbResult.setProjectName(project.getProjectName());
                dbResult.setReportPath(reportPath);
                dbResult.setResultFileName(reportPath);
                dbResult.setExecutionStatus("Completed");
                if(isPassed.equals("true"))
                    dbResult.setStatus(Constants.PASSED);
                else
                    dbResult.setStatus(Constants.FAILED);
                long et = System.currentTimeMillis();
                dbResult.setExecutionDuration((et - st));
                dbResult.setResults(map);
                resultDao.saveResult(dbResult);
                System.out.println("Result Saved");
                return dbResult;
            }
            return result;
        }catch (Exception e){
            if (Objects.nonNull(executionId)) {
                Result dbResult = resultDao.findExecutionResultById(executionId);
                dbResult.setStatus(Constants.ERROR);
                dbResult.setExecutionStatus(Constants.ERROR);
                //storing Exception Stack Trace
                StringWriter sw = new StringWriter();
                PrintWriter pw = new PrintWriter(sw);
                e.printStackTrace(pw);
                String fullStackTrace = sw.toString();
                dbResult.setError(fullStackTrace);

                resultDao.saveResult(dbResult);
            }
            e.printStackTrace();

            return null;
        }

    }


}