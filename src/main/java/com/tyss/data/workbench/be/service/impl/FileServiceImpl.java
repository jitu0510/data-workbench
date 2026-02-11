package com.tyss.data.workbench.be.service.impl;

import com.amazonaws.services.s3.model.S3Object;
import com.tyss.data.workbench.be.acoe.entity.UploadedFile;
import com.tyss.data.workbench.be.data.model.enums.FolderNames;
import com.tyss.data.workbench.be.repository.UploadedFileRepository;
import com.tyss.data.workbench.be.service.AmazonClientService;
import com.tyss.data.workbench.be.service.FileService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Service
public class FileServiceImpl implements FileService {

    @Autowired
    private AmazonClientService amazonClientService;

    @Autowired
    private UploadedFileRepository fileRepository;

    @Override
    public UploadedFile uploadAndStore(MultipartFile file, String projectId, String userId, String folderName) {
        if(folderName.equalsIgnoreCase("certificates")){
            folderName = "CERTIFICATES";
        }else if(folderName.equalsIgnoreCase("mapping")){
            folderName = "MAPPING_FILES";
        }else if(folderName.equalsIgnoreCase("db")){
            folderName = "DB_FILES";
        }
        else{
            throw new RuntimeException("Invalid Folder Name");
        }
       return amazonClientService.uploadAndStore(file,projectId,userId, folderName);
    }

    public UploadedFile getFileMetadata(String id) {
        return fileRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("File metadata not found"));
    }

    public S3Object getS3Object(String path) {
        return amazonClientService.getS3Object(path);
    }

    public void deleteFile(String id) {

        UploadedFile file = fileRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("File metadata not found"));

        // Delete from S3
        amazonClientService.deleteFile(file);

        // Delete metadata from Mongo
        fileRepository.deleteById(id);
    }

    @Override
    public List<UploadedFile> findByProjectId(String projectId) {
        return fileRepository.findByProjectId(projectId);
    }
}
