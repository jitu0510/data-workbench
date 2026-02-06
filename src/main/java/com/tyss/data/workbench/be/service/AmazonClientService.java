package com.tyss.data.workbench.be.service;

import org.apache.poi.ss.usermodel.Workbook;

import java.io.File;
import java.io.IOException;

public interface AmazonClientService {
    String uploadWorkbookToS3(Workbook workbook) throws IOException;
    byte[] downloadWorkbookAsBytesFromS3(String fileName) throws IOException;
    String uploadFileFromLocalPath(String localFilePath);
    File downloadS3FileToTemp(String s3Key) throws IOException;
}
