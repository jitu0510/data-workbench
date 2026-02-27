package com.tyss.data.workbench.be.service.impl;

import com.amazonaws.auth.AWSCredentials;
import com.amazonaws.auth.BasicAWSCredentials;
import com.amazonaws.regions.Region;
import com.amazonaws.regions.Regions;
import com.amazonaws.services.s3.AmazonS3;
import com.amazonaws.services.s3.AmazonS3Client;
import com.amazonaws.services.s3.model.*;
import com.tyss.data.workbench.be.acoe.entity.UploadedFile;
import com.tyss.data.workbench.be.dao.UserDao;
import com.tyss.data.workbench.be.data.model.entities.User;
import com.tyss.data.workbench.be.data.model.enums.FolderType;
import com.tyss.data.workbench.be.repository.UploadedFileRepository;
import com.tyss.data.workbench.be.service.AmazonClientService;
import jakarta.annotation.PostConstruct;
import org.apache.commons.io.IOUtils;
import org.apache.poi.ss.usermodel.Workbook;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class AmazonClientServiceImpl implements AmazonClientService {

    private AmazonS3 s3client;
    //    @Value("${amazonProperties.endpointUrl}")
//    private String endpointUrl;
    @Value("${amazonProperties.bucketName}")
    private String bucketName;
    @Value("${amazonProperties.accessKey}")
    private String accessKey;
    @Value("${amazonProperties.secretKey}")
    private String secretKey;
    @Value("${amazonProperties.region}")
    private String region;


    @Autowired
    private UploadedFileRepository fileRepository;

    @Autowired
    private UserDao userDao;

    @PostConstruct
    private void initializeAmazon() {
        AWSCredentials credentials = new BasicAWSCredentials(this.accessKey, this.secretKey);
        this.s3client = new AmazonS3Client(credentials);
        this.s3client.setRegion(Region.getRegion(Regions.fromName(region)));
    }

    @Override
    public String uploadWorkbookToS3(Workbook workbook) {
        String uniqueFileName = "data_reconciliation_report_" + UUID.randomUUID() + ".xlsx";

        try (ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            workbook.write(outputStream);
            byte[] bytes = outputStream.toByteArray();

            ByteArrayInputStream byteArrayInputStream = new ByteArrayInputStream(bytes);
            ObjectMetadata metadata = new ObjectMetadata();
            metadata.setContentLength(bytes.length);

            PutObjectRequest putObjectRequest = new PutObjectRequest(bucketName, uniqueFileName, byteArrayInputStream, metadata);
            s3client.putObject(putObjectRequest);
            return uniqueFileName;
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    @Override
    public byte[] downloadWorkbookAsBytesFromS3(String fileName) throws IOException {
        System.out.println("FileName"+fileName);
        S3Object s3Object = s3client.getObject(new GetObjectRequest(bucketName, fileName));
        try (InputStream inputStream = s3Object.getObjectContent();
             ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            IOUtils.copy(inputStream, outputStream);
            return outputStream.toByteArray();
        }
    }

    @Override
    public String uploadFileFromLocalPath(String localFilePath) {
        File file = new File(localFilePath);

        if (!file.exists()) {
            throw new RuntimeException("File not found at path: " + localFilePath);
        }

        String s3FileName = file.getName();
        try {
            PutObjectRequest putObjectRequest =
                    new PutObjectRequest(bucketName, s3FileName, file);

            s3client.putObject(putObjectRequest);
            return s3FileName;
        } catch (Exception e) {
            throw new RuntimeException("Failed to upload file to S3", e);
        }
    }

    public UploadedFile uploadAndStore(MultipartFile file, String projectId, String userId, String folderName, String givenFileName, List<String> headers) {
        try {
             User user = userDao.findUserByUserId(userId);
            // Generate S3 Key
            // Extract extension
            String originalName = file.getOriginalFilename();
            String extension = "";

            if (originalName != null && originalName.contains(".")) {
                extension = originalName.substring(originalName.lastIndexOf("."));
            }

            // Build S3 path: projectId/files/filename.ext
            String key =  "data_workbench/project/"+ projectId + "/files/" + folderName + "/" + givenFileName;

            // Prepare metadata
            ObjectMetadata metadata = new ObjectMetadata();
            metadata.setContentLength(file.getSize());
            metadata.setContentType(file.getContentType());

            // Upload to S3
            s3client.putObject(
                    new PutObjectRequest(bucketName, key, file.getInputStream(), metadata)
                            .withCannedAcl(CannedAccessControlList.Private)
            );

            // S3 URL
           // String fileUrl = s3client.getUrl(bucketName, key).toString();

            // Save metadata in MongoDB
            UploadedFile uploaded = UploadedFile.builder()
                    .originalFileName(file.getOriginalFilename())
                    .givenFileName(givenFileName)
                    .contentType(file.getContentType())
                    .size(file.getSize())
                    .folderName(folderName)
                    .bucketName(bucketName)
                    .s3Path(key)
                    .uploadedBy(user.getUsername())    // Replace with logged-in user if needed
                    .projectId(projectId)
                    .uploadedAt(Instant.now())
                    .build();
            if(folderName.equalsIgnoreCase(FolderType.DB_FILES.getValue()))
                uploaded.setFileHeaders(headers);
            return fileRepository.save(uploaded);

        } catch (IOException e) {
            throw new RuntimeException("Failed to upload file", e);
        }
    }

    public UploadedFile getFileMetadata(String id) {
        return fileRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("File metadata not found"));
    }

    /**
     * Fetch file content from S3
     */
    public byte[] getFile(String s3Path) {
        try (S3Object s3Object = s3client.getObject(bucketName, s3Path);
             S3ObjectInputStream inputStream = s3Object.getObjectContent()) {

            return inputStream.readAllBytes();

        } catch (Exception ex) {
            throw new RuntimeException("File not found on S3: " + s3Path, ex);
        }
    }

    /**
     * Delete file from S3 + MongoDB
     */
    public void deleteFile(UploadedFile file) {

        // Delete from S3
        if (s3client.doesObjectExist(bucketName, file.getS3Path())) {
            s3client.deleteObject(bucketName, file.getS3Path());
        }

        // Delete metadata from Mongo

    }

    public S3Object getS3Object(String path) {
        return s3client.getObject(bucketName, path);
    }

    @Override
    public String uploadZipToS3(Path zipPath, String projectId, String executionId ,String reportName) {

        String key =  "data_workbench/project/"+ projectId +"/execution/"+ executionId+ "/reports/" + reportName + ".zip";

        ObjectMetadata metadata = new ObjectMetadata();
        metadata.setContentType("application/zip");
        metadata.setContentLength(zipPath.toFile().length());

        try (InputStream is = Files.newInputStream(zipPath)) {

            s3client.putObject(
                    new PutObjectRequest(bucketName, key, is, metadata)
                            .withCannedAcl(CannedAccessControlList.Private)
            );
        } catch (Exception e) {
            throw new RuntimeException("Failed to upload report ZIP", e);
        }

        return key;
    }




}