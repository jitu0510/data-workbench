package com.tyss.data.workbench.be.service.impl;

import com.amazonaws.services.s3.model.S3Object;
import com.tyss.data.workbench.be.acoe.entity.UploadedFile;
import com.tyss.data.workbench.be.data.model.dto.ApiResponse;
import com.tyss.data.workbench.be.data.model.enums.FolderType;
import com.tyss.data.workbench.be.repository.UploadedFileRepository;
import com.tyss.data.workbench.be.service.AmazonClientService;
import com.tyss.data.workbench.be.service.FileService;
import com.tyss.data.workbench.be.utils.FileHeaderExtractor;
import org.apache.zookeeper.Op;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Optional;

@Service
public class FileServiceImpl implements FileService {

    @Autowired
    private AmazonClientService amazonClientService;

    @Autowired
    private UploadedFileRepository fileRepository;

    @Override
    public UploadedFile uploadAndStore(MultipartFile file, String givenFileName ,String projectId, String userId, String folderName) {
        List<String> headers = null;
        if(fileRepository.existsByProjectIdAndGivenFileNameIgnoreCase(projectId,givenFileName)){
            throw new RuntimeException("FileName: " +givenFileName +" Already Present");
        }
        if(folderName.equalsIgnoreCase(FolderType.CERTIFICATES.getValue())){
            folderName = FolderType.CERTIFICATES.getValue();
        }else if(folderName.equalsIgnoreCase(FolderType.MAPPING_FILES.getValue())){
            folderName = FolderType.MAPPING_FILES.getValue();
        }else if(folderName.equalsIgnoreCase(FolderType.DB_FILES.getValue())){
            folderName = FolderType.DB_FILES.getValue();
            try {
                headers = FileHeaderExtractor.extractHeaders(file);
                System.out.println("Headers: " + headers);
            }catch (Exception e){
                e.printStackTrace();
            }
        }
        else{
            throw new RuntimeException("Invalid Folder Name");
        }
       return amazonClientService.uploadAndStore(file,projectId,userId, folderName, givenFileName, headers);
    }

    public UploadedFile getFileMetadata(String id) {
        return fileRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("File metadata not found"));
    }

    @Override
    public ResponseEntity<ApiResponse> getFileMetadata(String projectId, String id) {
        Optional<UploadedFile> optionalFile = fileRepository.findById(id);
        if(optionalFile.isEmpty()){
            throw new RuntimeException("Invalid fileId: "+id);
        }
        UploadedFile uploadedFile = optionalFile.get();
        if(!uploadedFile.getProjectId().equals(projectId))
            throw new RuntimeException("Invalid projectId: "+projectId);
        return ResponseEntity.ok(new ApiResponse(HttpStatus.OK,200, uploadedFile));
    }

    public S3Object getS3Object(String path) {
        return amazonClientService.getS3Object(path);
    }

    public void deleteFile(String id) {

        UploadedFile file = fileRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("File metadata not found"));

        // Delete from S3
        amazonClientService.deleteFile(file.getS3Path());

        // Delete metadata from Mongo
        fileRepository.deleteById(id);
    }

    @Override
    public List<UploadedFile> findByProjectId(String projectId) {
        return fileRepository.findByProjectId(projectId);
    }

    @Override
    public List<UploadedFile> getFilesByProjectAndFolderName(String projectId, String folderName) {
        return fileRepository.findByProjectIdAndFolderName(projectId.trim(), folderName.trim().toUpperCase());
    }

    @Override
    public ResponseEntity findFileNameAvailability(String projectId, String fileName) {
        boolean exists = fileRepository.existsByProjectIdAndGivenFileNameIgnoreCase(projectId, fileName);
        if(exists){
            return new ResponseEntity("FileName Already Present", HttpStatus.BAD_REQUEST);
        }
        return ResponseEntity.ok("FileName Not Present");
    }
}
