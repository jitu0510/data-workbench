package com.tyss.data.workbench.be.repository;

import com.tyss.data.workbench.be.data.model.entities.Result;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface ResultRepository extends MongoRepository<Result, String> {

    List<Result> findByIsScheduledTrueAndScheduledAtBeforeAndExecutionStatus(
            Instant scheduledAt,
            String executionStatus
    );

}
