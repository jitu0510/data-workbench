package com.tyss.data.workbench.be.repository;

import com.tyss.data.workbench.be.data.model.entities.TestCase;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TestCaseRepository extends MongoRepository<TestCase, String> {

    List<TestCase> findByProjectId(String projectId);
}
