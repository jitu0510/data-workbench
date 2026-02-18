package com.tyss.data.workbench.be.repository;


import com.tyss.data.workbench.be.acoe.entity.UploadedFile;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UploadedFileRepository extends MongoRepository<UploadedFile, String> {

    List<UploadedFile> findByProjectId(String projectId);
    List<UploadedFile> findByProjectIdAndFolderName(String projectId, String folderName);
    boolean existsByProjectIdAndGivenFileNameIgnoreCase(String projectId, String fileName);
    @Query(value = "{ '_id': ?0 }", fields = "{ 'headers': 1 }")
    Optional<UploadedFile> findFileHeadersByIdAndProjectId(String fileId, String projectId);


}
