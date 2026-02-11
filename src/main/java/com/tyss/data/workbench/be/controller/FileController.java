package com.tyss.data.workbench.be.controller;


import com.amazonaws.services.s3.model.S3Object;
import com.tyss.data.workbench.be.acoe.entity.UploadedFile;
import com.tyss.data.workbench.be.acoe.security.JwtUtil;
import com.tyss.data.workbench.be.repository.UploadedFileRepository;
import com.tyss.data.workbench.be.service.AmazonClientService;
import com.tyss.data.workbench.be.service.FileService;
import com.tyss.data.workbench.be.service.impl.FileServiceImpl;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.apache.ivy.plugins.repository.file.FileRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/file")
public class FileController {

    @Autowired
    private AmazonClientService amazonClientService;

    @Autowired
    private UploadedFileRepository fileRepository;

    @Autowired
    private FileService fileService;

    @Autowired
    private JwtUtil jwtUtil;


    @PostMapping("/upload")
    public ResponseEntity<UploadedFile> upload(@RequestParam("file") MultipartFile file,@RequestParam("projectId") String projectId,
                                               @RequestParam("userId") String userId, @RequestParam("folderName") String folderName) {
        UploadedFile saved = fileService.uploadAndStore(file, projectId, userId, folderName);
        return ResponseEntity.ok(saved);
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


    @DeleteMapping("/delete/{id}")
    public ResponseEntity<String> deleteFile(@PathVariable String id) {
        fileService.deleteFile(id);
        return ResponseEntity.ok("File deleted successfully");
    }


    @GetMapping("/project/{projectId}")
    public ResponseEntity getFilesByProject(@PathVariable String projectId, HttpServletRequest request) {
//        String token = request.getHeader("Authorization").substring(7);
//        String userId = jwtUtil.extractUserId(token);
//
//        System.out.println("UserId = " + userId);

        return ResponseEntity.ok(fileService.findByProjectId(projectId));
    }

}
