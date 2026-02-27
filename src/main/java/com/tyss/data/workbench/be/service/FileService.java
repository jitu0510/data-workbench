package com.tyss.data.workbench.be.service;

import com.amazonaws.services.s3.model.S3Object;
import com.tyss.data.workbench.be.acoe.entity.UploadedFile;
import com.tyss.data.workbench.be.data.model.dto.ApiResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface FileService {

    UploadedFile uploadAndStore(MultipartFile file, String givenFileName ,String projectId, String userId, String folderName);
    UploadedFile getFileMetadata(String id);
    ResponseEntity<ApiResponse> getFileMetadata(String projectId, String id);
    S3Object getS3Object(String path);
    void deleteFile(String id);
    List<UploadedFile> findByProjectId(String projectId);
    List<UploadedFile> getFilesByProjectAndFolderName(String projectId, String folderName);

    ResponseEntity findFileNameAvailability(String projectId, String fileName);
}
