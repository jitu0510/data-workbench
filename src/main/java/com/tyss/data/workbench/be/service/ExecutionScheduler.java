package com.tyss.data.workbench.be.service;

import com.tyss.data.workbench.be.acoe.ComparatorExecutionService;
import com.tyss.data.workbench.be.data.model.entities.*;
import com.tyss.data.workbench.be.repository.ProjectRepository;
import com.tyss.data.workbench.be.repository.ResultRepository;
import com.tyss.data.workbench.be.repository.TestCaseRepository;
import com.tyss.data.workbench.be.repository.UserRepository;
import com.tyss.data.workbench.be.service.impl.DataQualityService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

@Service
@Slf4j
public class ExecutionScheduler {

    @Autowired
    private ResultRepository resultRepository;

    @Autowired
    private TestCaseRepository testCaseRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private DataQualityService dataQualityService;

    @Autowired
    private ComparatorExecutionService comparatorExecutionService;

    @Scheduled(fixedRate = 60000)
    public void triggerScheduledRuns() {
        log.info("Scheduled Task Executer Triggered");
        Instant now = Instant.now();
        System.out.println("Now: "+now);
        List<Result> due = resultRepository
                .findByIsScheduledTrueAndScheduledAtBeforeAndExecutionStatus(now, "Pending");
        if(due.isEmpty()){
            log.info("No Scheduled Task Found");
        }
        for (Result r : due) {
            String testCaseId = r.getTestCaseId();
            String projectId = r.getProjectId();
            String userEmail = r.getCreatedByEmail();
            Optional optionalTestCase = testCaseRepository.findById(testCaseId);
            Optional optionalProject = projectRepository.findById(projectId);
            Optional optionalUser = userRepository.findByEmail(userEmail);


            if(optionalTestCase.isPresent() && optionalProject.isPresent() && optionalUser.isPresent()){
                TestCase testCase = (TestCase) optionalTestCase.get();
                String testCaseType = testCase.getType();
                if("comparator".equalsIgnoreCase(testCaseType)){
                    CompletableFuture.runAsync(() -> {
                        try {
                            comparatorExecutionService.executeComparator(
                                    testCase, (Project) optionalProject.get(), (User)optionalUser.get(), r.getExecutionId()
                            );
                        } catch (Exception e) {
                            log.error("Error: {}",e.getMessage());
                        }
                    });
                }else if("quality".equalsIgnoreCase(testCaseType)){
                    CompletableFuture.runAsync(() -> {
                        try {
                            dataQualityService.checkQualityOfData(
                                    testCase.getParameters(),
                                    testCase.getDataQuality(),
                                    r.getExecutionId(),
                                    (Project) optionalProject.get(),
                                    (User) optionalUser.get()
                            );
                        } catch (Exception e) {
                            log.error("Error: {}",e.getMessage());
                        }
                    });
                }else{
                    log.error("Invalid TestCaseType: {}"+testCaseType);
                }
            }else{
                if(optionalTestCase.isEmpty())
                    log.error("TestCase with id: {} not found",testCaseId);
                else if(optionalProject.isEmpty())
                    log.error("Project with id: {} not found",projectId);
                else
                    log.error("User with Email: {} not found",userEmail);


            }
        }
    }

}
