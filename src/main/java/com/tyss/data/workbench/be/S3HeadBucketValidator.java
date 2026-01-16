package com.tyss.data.workbench.be;



import com.amazonaws.auth.AWSStaticCredentialsProvider;
import com.amazonaws.auth.BasicAWSCredentials;
import com.amazonaws.services.s3.AmazonS3;
import com.amazonaws.services.s3.AmazonS3ClientBuilder;
import com.amazonaws.services.s3.model.ListObjectsV2Request;
import com.amazonaws.services.s3.model.ListObjectsV2Result;

import java.io.File;


public class S3HeadBucketValidator {

    public static void main(String[] args) {

        String accessKey = "AKIARXE77VQCILAGJBCU";
        String secretKey = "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";
        String bucketName = "fireflink-demo";

        String s3Path = "data_workbench/files/CUSTOMERS_202601141138.csv"; // S3 key
        String localFilePath = "C:\\ETL-Reports\\CUSTOMERS_202601141138.csv";  // Local file

        AmazonS3 s3 = AmazonS3ClientBuilder.standard()
                .withRegion("ap-south-1")
                .withCredentials(
                        new AWSStaticCredentialsProvider(
                                new BasicAWSCredentials(accessKey, secretKey)
                        )
                )
                .build();

        File file = new File(localFilePath);

        if (!file.exists()) {
            throw new RuntimeException("Local file does not exist");
        }

        s3.putObject(bucketName, s3Path, file);


        System.out.println("✅ File uploaded successfully to S3");
    }
    }



