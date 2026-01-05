package com.tyss.data.workbench.be.dao;

import com.tyss.data.workbench.be.data.model.entities.TestCase;

public interface TestCaseDao {
    TestCase saveTestCase(TestCase testCase);
    public TestCase findById(String testCaseId);
}
