package com.tyss.data.workbench.be.service.impl;

import com.mongodb.client.result.DeleteResult;
import com.tyss.data.workbench.be.acoe.ComparatorExecutionService;
import com.tyss.data.workbench.be.dao.ProjectDao;
import com.tyss.data.workbench.be.dao.ResultDao;
import com.tyss.data.workbench.be.dao.TestCaseDao;
import com.tyss.data.workbench.be.dao.UserDao;
import com.tyss.data.workbench.be.data.model.dto.ApiResponse;
import com.tyss.data.workbench.be.data.model.dto.TestCaseDto;
import com.tyss.data.workbench.be.data.model.entities.Project;
import com.tyss.data.workbench.be.data.model.entities.Result;
import com.tyss.data.workbench.be.data.model.entities.TestCase;
import com.tyss.data.workbench.be.data.model.entities.User;
import com.tyss.data.workbench.be.service.AmazonClientService;
import com.tyss.data.workbench.be.service.TestCaseService;
import com.tyss.data.workbench.be.utils.Constants;
import com.tyss.data.workbench.be.utils.ResponseUtil;
import com.tyss.data.workbench.be.utils.SequenceUtil;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.InputStreamResource;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.io.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;

@Service
@RequiredArgsConstructor
public class TestCaseServiceImpl implements TestCaseService {

    private final TestCaseDao testCaseDao;
    private final DataComparatorService dataComparatorService;
    private final DataQualityService dataQualityService;
    private final UserDao userDao;
    private final ResultDao resultDao;
    private final AmazonClientService amazonClient;
    private final MongoTemplate mongoTemplate;
    private final ProjectDao projectDao;
    private final SequenceUtil sequenceUtil;
    private final ModelMapper modelMapper;

    @Autowired
    private ComparatorExecutionService comparatorExecutionService;

    @Override
    public ResponseEntity<ApiResponse> exectueTestCase(TestCaseDto testCaseDto) throws Exception {

        String projectId = testCaseDto.getProjectId();
        String userId = testCaseDto.getUserId();
        Project project = mongoTemplate.findById(projectId, Project.class);
        User user = userDao.findUserByUserId(userId);
        if (Objects.nonNull(project) && Objects.nonNull(user)) {

            if (user.getRole().equalsIgnoreCase(Constants.ADMIN) || user.getProjectsAllocated().contains(projectId)) {
                Query isDuplicateQuery = Query.query(Criteria.where("projectId").is(projectId).and("name").regex("^" + testCaseDto.getName().trim() + "$", "i"));
                boolean isDuplicate = mongoTemplate.exists(isDuplicateQuery, TestCase.class);
//                boolean isDuplicate = mongoTemplate.exists(new Query(Criteria.where("projectId").is(projectId)
//                        .and("name").is(testCaseDto.getName().toLowerCase())), TestCase.class);

                if (isDuplicate)
                    return ResponseUtil.getBadRequestResponse("Testcase with the given name already exists");
                TestCase testCase = new TestCase();
                testCase.setDataComparator(testCaseDto.getDataComparator());
                testCase.setType(testCaseDto.getType());
                testCase.setParameters(testCaseDto.getParameters());
                testCase.setDataQuality(testCaseDto.getDataQuality());
                Result result = null;
                if (testCase.getType().equalsIgnoreCase("comparator") && Objects.nonNull(testCase.getDataComparator())) {
                    result = dataComparatorService.dataReconcile(testCase.getParameters(), testCase.getDataComparator());
                } else if (testCase.getType().equalsIgnoreCase("quality") && Objects.nonNull(testCase.getDataQuality())) {
                    result = dataQualityService.checkQualityOfData(testCase.getParameters(), testCase.getDataQuality(),"", null, null);
                } else {
                    return ResponseUtil.getBadRequestResponse("Type of the TestCase doesn't match!");
                }
                testCase.setUserId(userId);
                testCase.setProjectId(projectId);
                testCase.setName(testCaseDto.getName());
                testCase.setDescription(testCaseDto.getDescription());
                testCase.setId(UUID.randomUUID().toString());
                testCase.setCreateEntity(user.getUsername(), user.getEmail());
                testCase.setModifiedEntity(user.getUsername(), user.getEmail());
                testCase = testCaseDao.saveTestCase(testCase);

                if (Objects.nonNull(testCase)) {
                    result.setExecutionId(UUID.randomUUID().toString());
                    result.setTestCaseId(testCase.getId());
                    result.setProjectName(project.getProjectName());
                    result.setProjectId(projectId);
                    result.setCreateEntity(user.getUsername(), user.getEmail());
                    result.setModifiedEntity(user.getUsername(), user.getEmail());
                  //  result.setExecutionId(sequenceUtil.generateSequence());
                    result = resultDao.saveResult(result);
                    return ResponseUtil.getOkResponse(result);
                }
                return ResponseUtil.getBadRequestResponse("TestCase couldn't be created!");
            }
            return ResponseUtil.getBadRequestResponse("User doesn't have access to the Project!");
        }
        return ResponseUtil.getBadRequestResponse("Project or User doesn't exist!");
    }

//    @Override
//    public ResponseEntity<InputStreamResource> downloadFile(String fileName) throws IOException {
//        byte[] fileBytes = amazonClient.downloadWorkbookAsBytesFromS3(fileName);
//        ByteArrayInputStream byteArrayInputStream = new ByteArrayInputStream(fileBytes);
//
//        return ResponseEntity.ok()
//                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment;filename=" + fileName)
//                .contentType(MediaType.APPLICATION_OCTET_STREAM)
//                .contentLength(fileBytes.length)
//                .body(new InputStreamResource(byteArrayInputStream));
//    }

    @Override
    public ResponseEntity<InputStreamResource> downloadFile(String fileName) throws IOException {
        String filePath = "C:/Data_workbench_results/" + fileName;
        File file = new File(filePath);
        if(!file.exists())
            return ResponseEntity.notFound().build();
        InputStreamResource inputStreamResource = new InputStreamResource(new FileInputStream(file));
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment;filename=" + fileName)
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .contentLength(file.length())
                .body(inputStreamResource);
    }

    @Override
    public ResponseEntity<ApiResponse> saveTestCase(TestCaseDto testCaseDto) {
        String projectId = testCaseDto.getProjectId();
        String userId = testCaseDto.getUserId();
        Project project = projectDao.getProject(projectId);
        User user = userDao.findUserByUserId(userId);

        Query isDuplicateQuery = Query.query(Criteria.where("projectId").is(projectId).and("name").regex("^" + testCaseDto.getName().trim() + "$", "i"));
        boolean isDuplicate = mongoTemplate.exists(isDuplicateQuery, TestCase.class);
//        boolean isDuplicate = mongoTemplate.exists(new Query(Criteria.where("projectId").is(projectId)
//                .and("name").is(testCaseDto.getName().toLowerCase())), TestCase.class);
        if (isDuplicate)
            return ResponseUtil.getBadRequestResponse("Testcase with the given name already exists");
        if (Objects.nonNull(project) && Objects.nonNull(user)) {
            if (user.getRole().equalsIgnoreCase(Constants.ADMIN) || user.getProjectsAllocated().contains(projectId)) {
                TestCase testCase = new TestCase();
                testCase.setId(UUID.randomUUID().toString());
                testCase.setDataComparator(testCaseDto.getDataComparator());
                testCase.setType(testCaseDto.getType());
                testCase.setParameters(testCaseDto.getParameters());
                testCase.setDataQuality(testCaseDto.getDataQuality());
                testCase.setUserId(userId);
                testCase.setProjectId(projectId);
                testCase.setName(testCaseDto.getName());
                testCase.setDescription(testCaseDto.getDescription());
                testCase.setCreateEntity(user.getUsername(),user.getEmail());
                testCase.setModifiedEntity(user.getUsername(), user.getEmail());
                testCase = testCaseDao.saveTestCase(testCase);

                if (Objects.nonNull(testCase)) {
                    return ResponseUtil.getOkResponse(testCase);
                }
                return ResponseUtil.getBadRequestResponse("TestCase couldn't be created!");
            }
            return ResponseUtil.getBadRequestResponse("User doesn't have access to the Project!");
        }
        return ResponseUtil.getBadRequestResponse("Project or User doesn't exist!");
    }

    @Override
    public ResponseEntity<ApiResponse> execute(String testCaseId, String userId) throws Exception {
        TestCase testCase = testCaseDao.findById(testCaseId);
        if (Objects.isNull(testCase)) {
            return ResponseUtil.getBadRequestResponse("TestCase with given Id is not present");
        }
        String projectId = testCase.getProjectId();
        Project project = projectDao.getProject(projectId);
        User user = userDao.findUserByUserId(userId);
        Result result = null;
        if (Objects.nonNull(user) && Objects.nonNull(project)) {
            if (user.getRole().equalsIgnoreCase(Constants.ADMIN) || user.getProjectsAllocated().contains(projectId)) {

                if (testCase.getType().equalsIgnoreCase("comparator") && Objects.nonNull(testCase.getDataComparator())) {
                    result = dataComparatorService.dataReconcile(testCase.getParameters(), testCase.getDataComparator());
                } else if (testCase.getType().equalsIgnoreCase("quality") && Objects.nonNull(testCase.getDataQuality())) {
                    result = dataQualityService.checkQualityOfData(testCase.getParameters(), testCase.getDataQuality(), "",null, null);
                } else {
                    return ResponseUtil.getBadRequestResponse("Type of the TestCase doesn't match!");
                }

                if (Objects.nonNull(result)) {
                    result.setTestCaseId(testCase.getId());
                    result.setProjectName(project.getProjectName());
                    result.setProjectId(projectId);
                    result.setCreateEntity(user.getUsername(), user.getEmail());
                    result.setModifiedEntity(user.getUsername(), user.getEmail());
                    result.setProjectName(project.getProjectName());
                 //   result.setExecutionId(sequenceUtil.generateSequence());
                    result.setExecutionId(UUID.randomUUID().toString());
                    result = resultDao.saveResult(result);
                    return ResponseUtil.getOkResponse(result);
                }
                return ResponseUtil.getBadRequestResponse("Result is not generated");
            }
            return ResponseUtil.getBadRequestResponse("User doesn't have access to the Project!");
        }
        return ResponseUtil.getBadRequestResponse("Project or User doesn't exist!");
    }

    @Override
    public ResponseEntity<ApiResponse> executeSynchronously(String testCaseId, String userId) {
        long st = System.currentTimeMillis();
        TestCase testCase = testCaseDao.findById(testCaseId);
        String projectId = testCase.getProjectId();

        if (testCase == null) {
            return ResponseUtil.getBadRequestResponse("TestCase not found");
        }

        Project project = projectDao.getProject(testCase.getProjectId());
        User user = userDao.findUserByUserId(userId);

        if (user == null || project == null) {
            return ResponseUtil.getBadRequestResponse("Invalid user or project");
        }

        if (!user.getRole().equalsIgnoreCase(Constants.ADMIN)
                && !user.getProjectsAllocated().contains(project.getProjectId())) {
            return ResponseUtil.getBadRequestResponse("Access denied");
        }

        try {
            Result result;
            String executionId = UUID.randomUUID().toString();

            if ("comparator".equalsIgnoreCase(testCase.getType())) {

                // THIS is the new call
                result = comparatorExecutionService.executeComparator(
                        testCase, project, user, executionId
                );

            } else if ("quality".equalsIgnoreCase(testCase.getType())) {


                result = dataQualityService.checkQualityOfData(
                        testCase.getParameters(),
                        testCase.getDataQuality(),
                        executionId,
                        project,
                        user
                );

            } else {
                return ResponseUtil.getBadRequestResponse("Invalid test case type");
            }
            long et = System.currentTimeMillis();
            System.out.println("Total time taken in ms: "+(et-st));
            result.setExecutionDuration((et-st));
            if (Objects.nonNull(result)) {
                result.setTestCaseId(testCase.getId());
                result.setProjectName(project.getProjectName());
                result.setProjectId(projectId);
                result.setCreateEntity(user.getUsername(), user.getEmail());
                result.setModifiedEntity(user.getUsername(), user.getEmail());
                result.setProjectName(project.getProjectName());
//                result.setExecutionId(sequenceUtil.generateSequence());
                result.setExecutionId(UUID.randomUUID().toString());
                result = resultDao.saveResult(result);
                return ResponseUtil.getOkResponse(result);
            }
            return ResponseUtil.getOkResponse(result);


        } catch (Exception e) {
            e.printStackTrace();
            return ResponseUtil.getBadRequestResponse(
                    "Execution failed: " + e.getMessage()
            );
        }
    }

    @Override
    public ResponseEntity<ApiResponse> executeAsynchronously(String testCaseId, String userId) {
        TestCase testCase = testCaseDao.findById(testCaseId);
        if (Objects.isNull(testCase)) {
            return ResponseUtil.getBadRequestResponse("TestCase with given Id is not present");
        }
        String projectId = testCase.getProjectId();
        Project project = projectDao.getProject(projectId);
        User user = userDao.findUserByUserId(userId);

        if (Objects.nonNull(user) && Objects.nonNull(project)) {
            if (user.getRole().equalsIgnoreCase(Constants.ADMIN) || user.getProjectsAllocated().contains(projectId)) {

                Result result = new Result();
                result.setTestCaseId(testCase.getId());
                result.setProjectName(project.getProjectName());
                result.setProjectId(projectId);
                result.setCreateEntity(user.getUsername(), user.getEmail());
                result.setModifiedEntity(user.getUsername(), user.getEmail());
                result.setProjectName(project.getProjectName());
               // String executionId = sequenceUtil.generateSequence();
                String executionId = UUID.randomUUID().toString();
//                result.setExecutionId(executionId);
                result.setExecutionId(executionId);
                result.setExecutionStatus("Running");
                result.setStatus("NA");
                Map map = new LinkedHashMap<String, Object>();
                map.put("datasetARecordCount", 0);
                map.put("datasetBRecordCount", 0);
                map.put("matchingRecordDatasetA", 0);
                map.put("matchingRecordDatasetB", 0);
                map.put("missingInTarget", new ArrayList<>());
                map.put("extraInTarget", new ArrayList<>());
                map.put("mismatchedData", new ArrayList<>());
                result.setResults(map);
                result = resultDao.saveResult(result);

                if (testCase.getType().equalsIgnoreCase("comparator") && Objects.nonNull(testCase.getDataComparator())) {
                     CompletableFuture.runAsync(() -> {
                        try {
                            comparatorExecutionService.executeComparator(
                                    testCase, project, user, executionId
                            );
                        } catch (Exception e) {
                            e.printStackTrace();

                        }
                    });

                } else if (testCase.getType().equalsIgnoreCase("quality") && Objects.nonNull(testCase.getDataQuality())) {
                    CompletableFuture.runAsync(() -> {
                        try {
                            dataQualityService.checkQualityOfData(
                                    testCase.getParameters(),
                                    testCase.getDataQuality(),
                                    executionId,
                                    project,
                                    user
                            );
                        } catch (Exception e) {
                            e.printStackTrace();
                        }
                    });
                } else {
                    return ResponseUtil.getBadRequestResponse("Type of the TestCase doesn't match!");
                }
                return ResponseUtil.getOkResponse(result);
            }
            return ResponseUtil.getBadRequestResponse("User doesn't have access to the Project!");
        }
        return ResponseUtil.getBadRequestResponse("Project or User doesn't exist!");
    }
    @Override
    public ResponseEntity<ApiResponse> executeAsync(String testCaseId, String userId) {
        TestCase testCase = testCaseDao.findById(testCaseId);
        if (Objects.isNull(testCase)) {
            return ResponseUtil.getBadRequestResponse("TestCase with given Id is not present");
        }
        String projectId = testCase.getProjectId();
        Project project = projectDao.getProject(projectId);
        User user = userDao.findUserByUserId(userId);

        if (Objects.nonNull(user) && Objects.nonNull(project)) {
            if (user.getRole().equalsIgnoreCase(Constants.ADMIN) || user.getProjectsAllocated().contains(projectId)) {

                Result result = new Result();
                result.setTestCaseId(testCase.getId());
                result.setProjectName(project.getProjectName());
                result.setProjectId(projectId);
                result.setCreateEntity(user.getUsername(), user.getEmail());
                result.setModifiedEntity(user.getUsername(), user.getEmail());
                result.setProjectName(project.getProjectName());
//                result.setExecutionId(sequenceUtil.generateSequence());
                result.setExecutionId(UUID.randomUUID().toString());
                result.setExecutionStatus("Running");
                result.setStatus("NA");
                result = resultDao.saveResult(result);
                Result finalResult = result;
                if (testCase.getType().equalsIgnoreCase("comparator") && Objects.nonNull(testCase.getDataComparator())) {
                    CompletableFuture.runAsync(() -> dataComparatorService.dataReconcile(testCase.getParameters(), testCase.getDataComparator(), finalResult));
                } else if (testCase.getType().equalsIgnoreCase("quality") && Objects.nonNull(testCase.getDataQuality())) {
                    CompletableFuture.runAsync(() -> dataQualityService.checkQualityOfData(testCase.getParameters(), testCase.getDataQuality(), finalResult));
                } else {
                    return ResponseUtil.getBadRequestResponse("Type of the TestCase doesn't match!");
                }
                return ResponseUtil.getOkResponse(result);
            }
            return ResponseUtil.getBadRequestResponse("User doesn't have access to the Project!");
        }
        return ResponseUtil.getBadRequestResponse("Project or User doesn't exist!");
    }

    @Override
    public ResponseEntity<ApiResponse> getTestCaseResult(String testCaseId) {
        List<Result> testCaseResults = mongoTemplate.find(new Query(Criteria.where("testCaseId").is(testCaseId)), Result.class);
        if (!testCaseResults.isEmpty()) {
            return ResponseUtil.getOkResponse(testCaseResults);
        }
        return ResponseUtil.getBadRequestResponse("No execution results found for given testcase id");
    }

    @Override
    public ResponseEntity<ApiResponse> getAllTestCases(String testCaseType, String projectId) {
        List<TestCase> testCaseList =  mongoTemplate.find(
                new Query(Criteria.where("projectId").is(projectId)
                        .andOperator(Criteria.where("type").is(testCaseType))),
                TestCase.class);
        return !testCaseList.isEmpty() ? ResponseUtil.getOkResponse(testCaseList) : ResponseUtil.getBadRequestResponse("TestCases not found!");
    }

    @Override
    public ResponseEntity<ApiResponse> getTestCase(String testCaseId) {
        TestCase testCase = testCaseDao.findById(testCaseId);
        return Objects.nonNull(testCase) ? ResponseUtil.getOkResponse(testCase) : ResponseUtil.getBadRequestResponse("TestCase not found!");
    }

    @Override
    public ResponseEntity<ApiResponse> deleteTestCase(String testCaseId) {
        DeleteResult deleteResult = mongoTemplate.remove(new Query(Criteria.where("id").is(testCaseId)), TestCase.class);
        mongoTemplate.remove(new Query(Criteria.where("testCaseId").is(testCaseId)), Result.class);
        return deleteResult.getDeletedCount()>=1 ? ResponseUtil.getOkResponse("TestCase deleted successfully!") : ResponseUtil.getBadRequestResponse("TestCase not found!");
    }

    @Override
    public ResponseEntity<ApiResponse> getExecutionStatus(List<String> executionIds) {

        Map<String, String> executionStatus = new HashMap<>();
        mongoTemplate.find(new Query(Criteria.where("executionId").in(executionIds)), Result.class).forEach(result -> executionStatus.put(result.getExecutionId(), result.getExecutionStatus()));
        return ResponseUtil.getOkResponse(executionStatus);
    }

    @Override
    public ResponseEntity<ApiResponse> getExecutionResult(String executionId) {
        Result result = resultDao.findExecutionResultById(executionId);
        return Objects.nonNull(result) ? ResponseUtil.getOkResponse(result) : ResponseUtil.getBadRequestResponse("No execution result found for given execution id");
    }

    @Override
    public ResponseEntity<InputStreamResource> downloadResultFile(String executionId) throws IOException {

        Result result = resultDao.findExecutionResultById(executionId);
        if (Objects.nonNull(result)) {
            String filePath = result.getResultFileName();
            String fileName = filePath.substring(filePath.lastIndexOf('/') + 1);
            File file = new File(filePath);
            if (!file.exists())
                return ResponseEntity.notFound().build();
            InputStreamResource inputStreamResource = new InputStreamResource(new FileInputStream(file));
            return ResponseEntity.ok()
                    .header("Content-Disposition", new String[] { "attachment;filename=" + fileName }).contentType(MediaType.APPLICATION_OCTET_STREAM)
                    .contentLength(file.length())
                    .body(inputStreamResource);

//            byte[] fileBytes = amazonClient.downloadWorkbookAsBytesFromS3(fileName);
//            ByteArrayInputStream byteArrayInputStream = new ByteArrayInputStream(fileBytes);
//
//            return ResponseEntity.ok()
//                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment;filename=" + fileName)
//                    .contentType(MediaType.APPLICATION_OCTET_STREAM)
//                    .contentLength(fileBytes.length)
//                    .body(new InputStreamResource(byteArrayInputStream));
        } else {
            throw new FileNotFoundException("No execution result found for given execution id");
        }
    }
}
