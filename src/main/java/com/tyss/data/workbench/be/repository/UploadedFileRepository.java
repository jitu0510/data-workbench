package com.tyss.data.workbench.be.repository;


import com.tyss.data.workbench.be.acoe.entity.UploadedFile;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface UploadedFileRepository extends MongoRepository<UploadedFile, String> {

    List<UploadedFile> findByProjectId(String projectId);

}
