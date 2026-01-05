package com.tyss.data.workbench.be.dao.impl;

import com.tyss.data.workbench.be.dao.TestCaseDao;
import com.tyss.data.workbench.be.data.model.entities.TestCase;
import com.tyss.data.workbench.be.repository.TestCaseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.NoSuchElementException;

@Repository
@RequiredArgsConstructor
public class TestCaseDaoImpl implements TestCaseDao {

    private final TestCaseRepository testCaseRepository;

    @Override
    public TestCase saveTestCase(TestCase testCase){
        return testCaseRepository.save(testCase);
    }

    @Override
    public TestCase findById(String testCaseId){
//        return testCaseRepository.findById(testCaseId).orElse(null);

        return testCaseRepository.findById(testCaseId).orElseThrow(() -> new NoSuchElementException("TestCase not found with id: " + testCaseId));
    }
}
