package com.tyss.data.workbench.be.service.impl;

import com.amazonaws.auth.AWSCredentials;
import com.amazonaws.auth.BasicAWSCredentials;
import com.amazonaws.regions.Region;
import com.amazonaws.regions.Regions;
import com.amazonaws.services.s3.AmazonS3;
import com.amazonaws.services.s3.AmazonS3Client;
import com.amazonaws.services.s3.model.GetObjectRequest;
import com.amazonaws.services.s3.model.ObjectMetadata;
import com.amazonaws.services.s3.model.PutObjectRequest;
import com.amazonaws.services.s3.model.S3Object;
import com.tyss.data.workbench.be.service.AmazonClientService;
import jakarta.annotation.PostConstruct;
import org.apache.commons.io.IOUtils;
import org.apache.poi.ss.usermodel.Workbook;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.*;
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

    public File downloadS3FileToTemp(String s3Key) throws IOException {
        if (s3Key == null) return null;

        S3Object s3Object = s3client.getObject(new GetObjectRequest("fireflink-demo", s3Key));

        // Create system temp file
        File tempFile = File.createTempFile("mysql-ssl-", ".pem");
       // tempFile.deleteOnExit(); // auto-clean on JVM exit

        try (InputStream in = s3Object.getObjectContent();
             FileOutputStream out = new FileOutputStream(tempFile)) {

            com.amazonaws.util.IOUtils.copy(in, out);
        }
        System.out.println("Returning "+tempFile);

        return tempFile;
    }

}