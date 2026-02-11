package com.tyss.data.workbench.be.acoe.entity;


import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Document(collection = "uploaded_files")
public class UploadedFile {

    @Id
    private String id;

    private String originalFileName;
    private String storedFileName;     // S3 Key
    private String contentType;
    private long size;

    private String bucketName;
    private String s3Path;              // Pre-signed or public URL

    @Indexed
    private String projectId;
    private String uploadedBy;         // Optional: user email or ID

    @CreatedDate
    private Instant uploadedAt;
}
