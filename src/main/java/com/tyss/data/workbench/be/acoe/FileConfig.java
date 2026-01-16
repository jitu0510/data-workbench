package com.tyss.data.workbench.be.acoe;

import lombok.Data;

@Data
public class FileConfig {

    private String filePath;
    private String fileType; // csv, excel, json
    private char delimiter;
    private boolean hasHeader;
}

