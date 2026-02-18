package com.tyss.data.workbench.be.service;

import com.amazonaws.services.s3.model.S3Object;
import com.tyss.data.workbench.be.acoe.entity.UploadedFile;
import org.apache.poi.ss.usermodel.Workbook;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

public interface AmazonClientService {
    String uploadWorkbookToS3(Workbook workbook) throws IOException;

    byte[] downloadWorkbookAsBytesFromS3(String fileName) throws IOException;

    String uploadFileFromLocalPath(String localFilePath);

    UploadedFile uploadAndStore(MultipartFile file, String projectId, String userId, String folderName, String fileName, List<String> headers);

    UploadedFile getFileMetadata(String id);

    byte[] getFile(String s3Path);

    void deleteFile(UploadedFile file);

    S3Object getS3Object(String path);

    String uploadZipToS3(Path zipPath, String projectId,String executionId ,String reportName);

}
