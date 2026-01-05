package com.tyss.data.workbench.be.repository;

import com.tyss.data.workbench.be.data.model.entities.Project;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ProjectRepository extends MongoRepository<Project, String> {

}
