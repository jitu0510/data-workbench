package com.tyss.data.workbench.be.service.impl;

import com.amazonaws.services.s3.model.S3Object;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mongodb.client.result.DeleteResult;
import com.tyss.data.workbench.be.acoe.ComparatorExecutionService;
import com.tyss.data.workbench.be.acoe.ConnectionConfig;
import com.tyss.data.workbench.be.acoe.entity.UploadedFile;
import com.tyss.data.workbench.be.acoe.entity.enums.CompareType;
import com.tyss.data.workbench.be.acoe.entity.enums.Transformation;
import com.tyss.data.workbench.be.dao.ProjectDao;
import com.tyss.data.workbench.be.dao.ResultDao;
import com.tyss.data.workbench.be.dao.TestCaseDao;
import com.tyss.data.workbench.be.dao.UserDao;
import com.tyss.data.workbench.be.data.model.dto.ApiResponse;
import com.tyss.data.workbench.be.data.model.dto.TestCaseDto;
import com.tyss.data.workbench.be.data.model.entities.*;
import com.tyss.data.workbench.be.repository.UploadedFileRepository;
import com.tyss.data.workbench.be.service.AmazonClientService;
import com.tyss.data.workbench.be.service.JDBCService;
import com.tyss.data.workbench.be.service.ProjectService;
import com.tyss.data.workbench.be.service.TestCaseService;
import com.tyss.data.workbench.be.utils.*;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.InputStreamResource;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.io.*;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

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
    private final ObjectMapper objectMapper;

    @Autowired
    private ComparatorExecutionService comparatorExecutionService;

    @Autowired
    private AmazonClientService s3Client;

    @Autowired
    private ProjectService projectService;

    @Autowired
    private UploadedFileRepository fileRepository;

    @Autowired
    private JDBCService jdbcService;

    @Autowired
    @Qualifier("taskExecutor")
    Executor asyncExecutor;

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
                    result.setTestCaseName(testCase.getName());
                    result.setTestCaseName(testCase.getName());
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
                if (testCaseDto.getType().equals(Constants.QUALITY)) {

                    Map<String, Object> params = testCaseDto.getParameters();

                    // sourceConnection is already a LinkedHashMap
                    Map<String, Object> sourceConnMap = (Map<String, Object>) params.get("sourceConnection");

                    String dbType = (String) sourceConnMap.get("sourceType");
                    if(dbType.equals("mysql")) {
                        String url = (String) sourceConnMap.get("url");
                        String schema = (String) params.get("sourceSchema");


                        int lastSlash = url.lastIndexOf('/');
                        String updatedUrl = url.substring(0, lastSlash + 1) + schema;

                        // update directly on the map
                        sourceConnMap.put("url", updatedUrl);
                        sourceConnMap.put("databaseName", schema);
                        System.out.println("Updated Url: "+updatedUrl);
                        // store back (optional because map is mutated)
                        params.put("sourceConnection", sourceConnMap);
                    }
                }
                testCase.setParameters(testCaseDto.getParameters());
                testCase.setDataQuality(testCaseDto.getDataQuality());
                testCase.setUserId(userId);
                testCase.setProjectId(projectId);
                testCase.setName(testCaseDto.getName());
                testCase.setDescription(testCaseDto.getDescription());
                testCase.setCreateEntity(user.getUsername(),user.getEmail());
                testCase.setModifiedEntity(user.getUsername(), user.getEmail());
//                testCase.setCreatedOn();
//                testCase.setLastUpdatedOn();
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
                result.setTestCaseName(testCase.getName());
                result.setCreateEntity(user.getUsername(), user.getEmail());
                result.setModifiedEntity(user.getUsername(), user.getEmail());
                result.setProjectName(project.getProjectName());
                String sequence = sequenceUtil.generateSequence();
                String executionId = UUID.randomUUID().toString();
                if(testCase.getType().equalsIgnoreCase(Constants.COMPARATOR))
                    executionId = "EXECC"+sequence;
                else if(testCase.getType().equalsIgnoreCase(Constants.QUALITY))
                    executionId = "EXECQ"+sequence;
                String executionIdFinal = executionId;
                if(testCase.getType().equalsIgnoreCase(Constants.COMPARATOR)){
                    result.setType(Constants.COMPARATOR);
                }else if(testCase.getType().equalsIgnoreCase(Constants.QUALITY)){
                    result.setType(Constants.QUALITY);
                }else{
                    throw new RuntimeException("Invalid type: "+testCase.getType());
                }
//                result.setExecutionId(executionId);
                result.setExecutionId(executionId);
                result.setExecutionStatus("Running");
                result.setStatus("Running");
                Map map = new LinkedHashMap<String, Object>();
//                map.put("datasetARecordCount", 0);
//                map.put("datasetBRecordCount", 0);
//                map.put("matchingRecordDatasetA", 0);
//                map.put("matchingRecordDatasetB", 0);
//                map.put("missingInTarget", new ArrayList<>());
//                map.put("extraInTarget", new ArrayList<>());
//                map.put("mismatchedData", new ArrayList<>());
                result.setResults(map);
                result = resultDao.saveResult(result);

                if (testCase.getType().equalsIgnoreCase("comparator") && Objects.nonNull(testCase.getDataComparator())) {
                     CompletableFuture.runAsync(() -> {
                        try {
                            comparatorExecutionService.executeComparator(
                                    testCase, project, user, executionIdFinal
                            );
                        } catch (Exception e) {
                            e.printStackTrace();
                            if (Objects.nonNull(executionIdFinal)) {
                                Result dbResult = resultDao.findExecutionResultById(executionIdFinal);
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

                        }
                    }, asyncExecutor);

                } else if (testCase.getType().equalsIgnoreCase("quality") && Objects.nonNull(testCase.getDataQuality())) {
                    CompletableFuture.runAsync(() -> {
                        try {
                            dataQualityService.checkQualityOfData(
                                    testCase.getParameters(),
                                    testCase.getDataQuality(),
                                    executionIdFinal,
                                    project,
                                    user
                            );
                        } catch (Exception e) {
                            e.printStackTrace();
                            if (Objects.nonNull(executionIdFinal)) {
                                Result dbResult = resultDao.findExecutionResultById(executionIdFinal);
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

                        }
                    }, asyncExecutor);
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
                result.setStatus("Running");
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

        List<TestCase> testCaseList = mongoTemplate.find(
                new Query(Criteria.where("projectId").is(projectId)
                        .andOperator(Criteria.where("type").is(testCaseType))),
                TestCase.class);

        if (!testCaseList.isEmpty()) {
            Collections.reverse(testCaseList);
            return ResponseUtil.getOkResponse(testCaseList);
        }

        return ResponseUtil.getBadRequestResponse("TestCases not found!");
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

    @Override
    public ResponseEntity saveMappingTestCase(Map<String, Object> testCaseDtoMap, String projectId, String fileId) {
        try {

            System.out.println(testCaseDtoMap);
            boolean isSourceFile = false;
            boolean isTargetFile = false;
            TestCaseDto testCaseDto = objectMapper.convertValue(testCaseDtoMap, TestCaseDto.class);
            Object compareTypeData = testCaseDto.getParameters().get("compareType");
            Optional optionalFile = fileRepository.findById(fileId);
            String filePath = "";
            if (optionalFile.isPresent()) {
                UploadedFile uploadedFile = (UploadedFile) optionalFile.get();
                if (uploadedFile.getProjectId().equals(projectId)) {
                    filePath = uploadedFile.getS3Path();
                } else {
                    throw new RuntimeException("Invalid fileId: " + fileId);
                }
            } else {
                throw new RuntimeException("Invalid fileId: " + fileId);
            }

            S3Object s3Object = s3Client.getS3Object(filePath);
            List<Map<String, String>> mappingData = MappingFileUtil.readExcel(s3Object);
            System.out.println(mappingData);
            String source_dataset = mappingData.get(0).get("Source_Dataset").trim();
            String target_dataset = mappingData.get(0).get("Target_Dataset").trim();
            String source_schema = mappingData.get(0).get("Source_Schema").trim();
            String target_schema = mappingData.get(0).get("Target_Schema").trim();
            String source_table = mappingData.get(0).get("Source_Table").trim();
            String target_table = mappingData.get(0).get("Target_Table").trim();
            Project project = projectDao.getProject(projectId);
            DataConnection sourceDataConnection = getDataConnectionObject(project, source_dataset);
            DataConnection targetDataConnection = getDataConnectionObject(project, target_dataset);
            System.out.println(source_dataset);
            Map<String, Object> parametersTemp = (Map<String, Object>) testCaseDtoMap.get("parameters");

            Map<String, Object> sourceConn = (Map<String, Object>) parametersTemp.get("sourceConnection");
            Map<String, Object> targetConn = (Map<String, Object>) parametersTemp.get("targetConnection");

            String sourceType = sourceConn != null ? (String) sourceConn.getOrDefault("sourceType", null) : null;
            String targetType = targetConn != null ? (String) targetConn.getOrDefault("sourceType", null) : null;

            System.out.println("Source Type = " + sourceType);
            System.out.println("Target Type = " + targetType);

            //checking if source, target is file
            if(Objects.nonNull(sourceType) && sourceType.equals("file")){
                isSourceFile = true;
            }
            if(Objects.nonNull(targetType) && targetType.equals("file")){
                isTargetFile = true;
            }

            if (Objects.isNull(sourceDataConnection) && !isSourceFile) {
                throw new RuntimeException("Invalid Source_Dataset: " + source_dataset);
            }
            if (Objects.isNull(targetDataConnection) && !isTargetFile) {
                throw new RuntimeException("Invalid Target_Dataset: " + target_dataset);
            }
           // System.out.println("ConnectionId: " + sourceDataConnection.getConnectionId());
            if(!isSourceFile) {
                jdbcService.connectDatabase(sourceDataConnection);
                ResponseEntity<ApiResponse> sourceSchemaResponse = projectService.getSchemas(sourceDataConnection.getCreatedByEmail(), projectId, sourceDataConnection.getConnectionId());

                if (sourceSchemaResponse.getStatusCode().is2xxSuccessful()
                        && sourceSchemaResponse.hasBody()) {
                    boolean isFound = false;
                    ApiResponse responseBody = sourceSchemaResponse.getBody();

                    List<String> schemas = (List<String>) responseBody.getResponse();
                    for (String scm : schemas) {
                        if (scm.equalsIgnoreCase(source_schema)) {
                            source_schema = scm;
                            isFound = true;
                            break;
                        }
                    }
                    if (isFound == false)
                        throw new RuntimeException("Invalid Source_Schema: " + source_schema);
                }
                ResponseEntity<ApiResponse> sourceTablesResponse = projectService.getTables(sourceDataConnection.getCreatedByEmail(), projectId, sourceDataConnection.getConnectionId(), source_schema, sourceDataConnection.getDatabaseName());
                if (sourceTablesResponse.getStatusCode().is2xxSuccessful()
                        && sourceTablesResponse.hasBody()) {

                    boolean isFound = false;
                    ApiResponse responseBody = sourceTablesResponse.getBody();

                    List<String> tables = (List<String>) responseBody.getResponse();
                    for (String tb : tables) {

                        if (tb.equalsIgnoreCase(source_table)) {
                            source_table = tb;
                            isFound = true;
                            break;
                        }
                    }

                    if (isFound == false)
                        throw new RuntimeException("Invalid Source_Table: " + source_table);
                }

                ResponseEntity<ApiResponse> sourceColumnsResponse = projectService.getColumns(sourceDataConnection.getCreatedByEmail(), projectId, sourceDataConnection.getConnectionId(), source_schema, source_table);
                if (sourceColumnsResponse.getStatusCode().is2xxSuccessful()
                        && sourceColumnsResponse.hasBody()) {


                    ApiResponse responseBody = sourceColumnsResponse.getBody();

                    List<Map<String, Object>> columns = (List<Map<String, Object>>) responseBody.getResponse();
                    List<String> fileColumns = getAllSourceColumnNames(mappingData);
                    List<String> dbColumns = getAllColumnNames(columns);
                    String sourceColumnName = "";
                    for (String cl : dbColumns) {
                        boolean isFound = false;
                        for (String cl1 : fileColumns) {
                            if (cl.equalsIgnoreCase(cl1)) {
                                isFound = true;
                                break;
                            }
                            sourceColumnName = cl1;
                        }
                        if (isFound == false)
                            throw new RuntimeException("Invalid Source_Column: " + sourceColumnName);
                    }

                }

                //
            }
            if(!isTargetFile) {
                jdbcService.connectDatabase(targetDataConnection);
                ResponseEntity<ApiResponse> targetSchemaResponse = projectService.getSchemas(targetDataConnection.getCreatedByEmail(), projectId, targetDataConnection.getConnectionId());

                if (targetSchemaResponse.getStatusCode().is2xxSuccessful()
                        && targetSchemaResponse.hasBody()) {

                    boolean isFound = false;
                    ApiResponse responseBody = targetSchemaResponse.getBody();

                    List<String> schemas = (List<String>) responseBody.getResponse();
                    System.out.println("AllTargetSchemas: " + schemas);
                    System.out.println("TargetSchema: " + target_schema);
                    System.out.println(sourceDataConnection.getConnectionId());
                    System.out.println(targetDataConnection.getConnectionId());

                    for (String scm : schemas) {
                        if (scm.equalsIgnoreCase(target_schema)) {
                            target_schema = scm;
                            isFound = true;
                            break;
                        }
                    }
                    if (isFound == false)
                        throw new RuntimeException("Invalid Target_Schema: " + target_schema);
                }
                ResponseEntity<ApiResponse> targetTablesResponse = projectService.getTables(targetDataConnection.getCreatedByEmail(), projectId, targetDataConnection.getConnectionId(), target_schema, targetDataConnection.getDatabaseName());
                if (targetTablesResponse.getStatusCode().is2xxSuccessful()
                        && targetTablesResponse.hasBody()) {

                    boolean isFound = false;
                    ApiResponse responseBody = targetTablesResponse.getBody();

                    List<String> tables = (List<String>) responseBody.getResponse();
                    for (String tb : tables) {

                        if (tb.equalsIgnoreCase(target_table)) {
                            target_table = tb;
                            isFound = true;
                            break;
                        }
                    }
                    if (isFound == false)
                        throw new RuntimeException("Invalid Target_Table: " + target_table);
                }

                ResponseEntity<ApiResponse> targetColumnsResponse = projectService.getColumns(targetDataConnection.getCreatedByEmail(), projectId, targetDataConnection.getConnectionId(), target_schema, target_table);
                if (targetColumnsResponse.getStatusCode().is2xxSuccessful()
                        && targetColumnsResponse.hasBody()) {


                    ApiResponse responseBody = targetColumnsResponse.getBody();

                    List<Map<String, Object>> columns = (List<Map<String, Object>>) responseBody.getResponse();
                    List<String> fileColumns = getAllTargetColumnNames(mappingData);
                    List<String> dbColumns = getAllColumnNames(columns);
                    String targetColumnName = "";
                    for (String cl : dbColumns) {
                        boolean isFound = false;
                        for (String cl1 : fileColumns) {
                            if (cl.equalsIgnoreCase(cl1)) {
                                isFound = true;
                                break;
                            }
                            targetColumnName = cl1;
                        }
                        if (isFound == false)
                            throw new RuntimeException("Invalid Target_Column: " + targetColumnName);
                    }

                }

                //
            }

            Map<String, Object> parameters = new HashMap<>();

            if(!isSourceFile) {
                parameters.put("sourceConnection", sourceDataConnection);
                parameters.put("sourceDataSet", source_dataset);
                parameters.put("sourceTable", source_table);
                parameters.put("sourceSchema", source_schema);
                parameters.put("sourceTable", source_table);
            }else{
                parameters.put("sourceConnection",sourceConn);
            }

            if(!isTargetFile) {
                parameters.put("targetConnection", targetDataConnection);
                parameters.put("targetDataSet", target_dataset);
                parameters.put("targetTable", target_table);
                parameters.put("targetSchema", target_schema);
                parameters.put("targetTable", target_table);
            }else {
                parameters.put("targetConnection",targetConn);
            }


            parameters.put("compareType", compareTypeData);





            MappingValidationUtil.validateMapping(mappingData);

            List<Mapping> mappingList = new ArrayList<>();
            String sourcePrimaryKeyColumnName = null;
            String targetPrimaryKeyColumnName = null;
            for (Map<String, String> map : mappingData) {

                String sourceColumn = trimToNull(map.get("Source_Column"));
                String targetColumn = trimToNull(map.get("Target_Column"));
                String isPrimaryKey = trimToNull(map.get("Is_Primary_Key"));
                String compareFlag = trimToNull(map.get("Compare_Flag"));
                String compareMethodStr = trimToNull(map.get("Compare_Method"));
                String toleranceStr = trimToNull(map.get("Tolerance"));
                String transformationStr = trimToNull(map.get("Transformation"));
                String nullEqualsBlank = trimToNull(map.get("Null_Equals_Blank"));

                Double tolerance = parseDoubleOrNull(toleranceStr);

                Mapping columnMapping = new Mapping();

                columnMapping.setSourceColumnName(sourceColumn);
                columnMapping.setTargetColumnName(targetColumn);
                CompareType compareMethod = parseCompareMethod(compareMethodStr);
                columnMapping.setCompareType(compareMethod);

                if (compareMethod == CompareType.NUMERIC_TOLERANCE && tolerance == null) {
                    throw new IllegalArgumentException(
                            "Tolerance is required when Compare_Method is NUMERIC_TOLERANCE"
                    );
                }

                if (compareMethod != CompareType.NUMERIC_TOLERANCE && tolerance != null) {
                    throw new IllegalArgumentException(
                            "Tolerance should only be provided when Compare_Method is NUMERIC_TOLERANCE"
                    );
                }

                if( isPrimaryKey.equalsIgnoreCase("Y") && sourcePrimaryKeyColumnName == null){
                    sourcePrimaryKeyColumnName = sourceColumn;
                    targetPrimaryKeyColumnName = targetColumn;

                }
                columnMapping.setTolerance(tolerance);

                Transformation transformation = parseTransformation(transformationStr);
                columnMapping.setTransformation(transformation);

                // Example: handle blank as default
                columnMapping.setPrimaryKey(
                        "Y".equalsIgnoreCase(isPrimaryKey)
                );

                columnMapping.setCompareFlag("Y".equalsIgnoreCase(compareFlag));

                columnMapping.setNullEqualsBlank(
                        "Y".equalsIgnoreCase(nullEqualsBlank)
                );
                mappingList.add(columnMapping);
            }
            parameters.put("sourcePrimaryKey", sourcePrimaryKeyColumnName);
            parameters.put("targetPrimaryKey", targetPrimaryKeyColumnName);
            testCaseDto.setParameters(parameters);
            DataComparatorCheck dataComparatorCheck = new DataComparatorCheck();
            dataComparatorCheck.setMappingList(mappingList);
            dataComparatorCheck.setSourceQuery("Select * from " + source_schema + "." + source_table);
            dataComparatorCheck.setTargetQuery("Select * from " + target_schema + "." + target_table);
            testCaseDto.setDataComparator(dataComparatorCheck);
            return saveTestCase(testCaseDto);
        }catch (Exception e){
            e.printStackTrace();
            throw new RuntimeException(e.getMessage());
        }
    }

    public DataConnection getDataConnectionObject(Project project, String dataSetName){

        for(DataConnection dataConnection: project.getDataConnections()){
            if(dataConnection.getConnectionName().equalsIgnoreCase(dataSetName)){
                return dataConnection;
            }
        }
        return null;
    }

    private static String trimToNull(String value) {
        if (value == null) return null;

        value = value.trim();
        return value.isEmpty() ? null : value;
    }

    private static Double parseDoubleOrNull(String value) {

        value = trimToNull(value);

        if (value == null) {
            return null;
        }

        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid tolerance value: " + value);
        }
    }

    private static CompareType parseCompareMethod(String value) {

        if (value == null || value.trim().isEmpty()) {
            return null;   // allow blank (if optional)
        }

        return CompareType.fromValue(value);
    }
    private static Transformation parseTransformation(String value) {

        if (value == null || value.trim().isEmpty()) {
            return null;   // allow blank (if optional)
        }

        return Transformation.fromValue(value);
    }

    @Override
    public ResponseEntity<ApiResponse> scheduleExecution(
            String testCaseId,
            String userId,
            String scheduledAt,
            String timezone) {
        try {
            // Convert String → Instant
            // Parse IST local datetime

            System.out.println("ScheduledAt: "+scheduledAt);
            if (!ZoneId.getAvailableZoneIds().contains(timezone)) {
                return ResponseEntity.badRequest()
                        .body(new ApiResponse(HttpStatus.BAD_REQUEST, 400,
                                "Invalid timezone. Use valid IANA zone like Asia/Kolkata, Europe/London, UTC"));
            }
            // Convert String + timezone → Instant
            LocalDateTime localDateTime = LocalDateTime.parse(scheduledAt);
            ZoneId zoneId = ZoneId.of(timezone);
            ZonedDateTime zonedDateTime = localDateTime.atZone(zoneId);
            Instant scheduleTime = zonedDateTime.toInstant();
            // Convert to local datetime string (no timezone)
            LocalDateTime scheduledAtLocal = zonedDateTime.toLocalDateTime();

           // System.out.println(scheduledAtLocal);
            if (scheduleTime.isBefore(Instant.now())) {
                return ResponseEntity.badRequest()
                        .body(new ApiResponse(HttpStatus.BAD_REQUEST, 400, "Scheduled time must be in the future"));
            }

            User user = userDao.findUserByUserId(userId);
            TestCase testCase = testCaseDao.findById(testCaseId);
            if (Objects.isNull(testCase)) {
                return ResponseUtil.getBadRequestResponse("TestCase with given Id is not present");
            }
            Project project = projectDao.getProject(testCase.getProjectId());

            Result result = new Result();
            String sequence = sequenceUtil.generateSequence();
            String executionId = UUID.randomUUID().toString();
            if(testCase.getType().equalsIgnoreCase(Constants.COMPARATOR))
                executionId = "EXECC"+sequence;
            else if(testCase.getType().equalsIgnoreCase(Constants.QUALITY))
                executionId = "EXECQ"+sequence;
            String executionIdFinal = executionId;
            result.setExecutionId(executionIdFinal);
            result.setTestCaseId(testCaseId);
            result.setTestCaseName(testCase.getName());
            result.setCreatedByEmail(user.getCreatedByEmail());
            result.setIsScheduled(true);  // or setIsScheduled(true)
            result.setScheduledAt(scheduleTime);
            result.setScheduledAtLocal(scheduledAtLocal.toString());
            result.setTimezone(timezone);
            result.setType(testCase.getType());
            result.setExecutionStatus("Pending");
            result.setStatus("Pending");
            result.setProjectName(project.getProjectName());
            result.setProjectId(testCase.getProjectId());
            result.setCreateEntity(user.getUsername(), user.getEmail());
            result.setModifiedEntity(user.getUsername(), user.getEmail());
            resultDao.saveResult(result);

            return ResponseEntity.ok(
                    new ApiResponse(HttpStatus.OK, 200, result)
            );

        } catch (Exception e) {
            return ResponseEntity.internalServerError()
                    .body(new ApiResponse(HttpStatus.BAD_REQUEST, 400 , "Invalid date format. Use ISO format."));
        }
    }

    public List<String> getAllSourceColumnNames(List<Map<String, String>> mappingData){
        List<String> columns = new ArrayList<>();
        for (Map<String, String> map : mappingData) {
            String sourceColumn = trimToNull(map.get("Source_Column"));
            columns.add(sourceColumn);
        }
        return columns;
    }

    public List<String> getAllTargetColumnNames(List<Map<String, String>> mappingData){
        List<String> columns = new ArrayList<>();
        for (Map<String, String> map : mappingData) {
            String sourceColumn = trimToNull(map.get("Target_Column"));
            columns.add(sourceColumn);
        }
        return columns;
    }

    public List<String> getAllColumnNames(List<Map<String, Object>> columnMap){
        List<String> columns = new ArrayList<>();
        for(Map<String, Object> map : columnMap){
            columns.add((String)map.get("name"));
        }
        return columns;
    }


}
