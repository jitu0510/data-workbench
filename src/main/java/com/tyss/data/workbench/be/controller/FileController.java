package com.tyss.data.workbench.be.controller;


import com.amazonaws.services.s3.model.S3Object;
import com.tyss.data.workbench.be.acoe.entity.UploadedFile;
import com.tyss.data.workbench.be.acoe.security.JwtUtil;
import com.tyss.data.workbench.be.data.model.dto.ApiResponse;
import com.tyss.data.workbench.be.data.model.entities.Result;
import com.tyss.data.workbench.be.repository.UploadedFileRepository;
import com.tyss.data.workbench.be.service.AmazonClientService;
import com.tyss.data.workbench.be.service.ExecutionResultService;
import com.tyss.data.workbench.be.service.FileService;
import com.tyss.data.workbench.be.service.impl.FileServiceImpl;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.apache.ivy.plugins.repository.file.FileRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Objects;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/file")
public class FileController {

    @Autowired
    private AmazonClientService amazonClientService;

    @Autowired
    private UploadedFileRepository fileRepository;

    @Autowired
    private ExecutionResultService executionResultService;

    @Autowired
    private FileService fileService;

    @Autowired
    private JwtUtil jwtUtil;

    @Value("${mappingfileS3Key}")
    private String mappingFileS3Key;


    @PostMapping("/upload")
    public ResponseEntity<ApiResponse> upload(@RequestParam("file") MultipartFile file, @RequestParam("projectId") String projectId,@RequestParam("fileName") String givenFileName,
                                              @RequestParam("userId") String userId, @RequestParam("folderName") String folderName) {
        UploadedFile saved = fileService.uploadAndStore(file, givenFileName ,projectId, userId, folderName);
        return ResponseEntity.ok(new ApiResponse(HttpStatus.OK, 200, saved));
    }

    @GetMapping("/download/{id}")
    public ResponseEntity<Resource> download(@PathVariable String id) {

        UploadedFile file = fileService.getFileMetadata(id);

        S3Object s3Object = fileService.getS3Object(file.getS3Path());
        InputStreamResource resource = new InputStreamResource(s3Object.getObjectContent());

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.getContentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + file.getOriginalFileName() + "\"")
                .contentLength(s3Object.getObjectMetadata().getContentLength())
                .body(resource);
    }

    @GetMapping("/download/report/{executionId}")
    public ResponseEntity<Resource> downloadReport(@PathVariable String executionId) {

        Result result = executionResultService.getExecutionResult(executionId);
        if(Objects.isNull(result.getReportPath()) || result.getReportPath().isEmpty()){
            throw new RuntimeException("Report Not Found");
        }

        S3Object s3Object = fileService.getS3Object(result.getReportPath());
        InputStreamResource resource = new InputStreamResource(s3Object.getObjectContent());

        String key = result.getReportPath();
        String fileName = key.substring(key.lastIndexOf("/") + 1);

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/zip"))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + fileName + "\"")
                .contentLength(s3Object.getObjectMetadata().getContentLength())
                .body(resource);
    }


    @DeleteMapping("/delete/{id}")
    public ResponseEntity<ApiResponse> deleteFile(@PathVariable String id) {
        fileService.deleteFile(id);
        return ResponseEntity.ok(new ApiResponse(HttpStatus.OK, 200,"File deleted successfully"));
    }


    @GetMapping("/project/{projectId}")
    public ResponseEntity getFilesByProject(@PathVariable String projectId, HttpServletRequest request) {
//        String token = request.getHeader("Authorization").substring(7);
//        String userId = jwtUtil.extractUserId(token);
//
//        System.out.println("UserId = " + userId);

        return ResponseEntity.ok(fileService.findByProjectId(projectId));
    }

    @GetMapping("/project/{projectId}/{folderName}")
    public ResponseEntity getFilesByProjectAndFolderName(@PathVariable String projectId, @PathVariable String folderName){
        return ResponseEntity.ok(fileService.getFilesByProjectAndFolderName(projectId, folderName));
    }

    @GetMapping("/project/check-filename-availability")
    public ResponseEntity findFileNameAvailability(@RequestParam String projectId, @RequestParam String fileName){
        return fileService.findFileNameAvailability(projectId, fileName);
    }

    @GetMapping("/project/file-meta-data")
    public ResponseEntity<ApiResponse> getFileMetaData(@RequestParam("projectId") String projectId, @RequestParam("fileId") String fileId){
       return fileService.getFileMetadata(projectId,fileId);
    }

    @GetMapping("/download/sample-mapping-file")
    public ResponseEntity<Resource> downloadSampleMappingFile(@RequestParam String projectId) {

        S3Object s3Object = fileService.getS3Object(mappingFileS3Key);
        InputStreamResource resource = new InputStreamResource(s3Object.getObjectContent());

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + "sample_mapping_file.xlsx" + "\"")
                .contentLength(s3Object.getObjectMetadata().getContentLength())
                .body(resource);
    }

}
