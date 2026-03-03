package com.tyss.data.workbench.be.data.model.entities;

import lombok.Data;

@Data
public class SslConfiguration {

    // Enable SSL
    private Boolean sslEnabled;

    // Server Only / Mutual SSL
    private AuthenticationType authenticationType;

    // MySQL / PostgreSQL sslMode
    private String sslMode;

    // Optional protocol (TLSv1.2, TLSv1.3)
    private String sslProtocol;

    // ---- Certificate Based SSL ----

    // CA / Root certificate (MySQL & PostgreSQL)
    private String trustStoreFileId;  //CA Certificate
    private String trustStoreFileName;


    // Client certificate (Mutual SSL)
    private String clientCertificateFileId;
    private String clientCertificateFileName;

    // Client private key (Mutual SSL)
    private String clientPrivateKeyFileId;
    private String clientPrivateKeyFileName;

    // TrustStore password (if JKS)
    private String trustStorePassword;

    // KeyStore password (if applicable)
    private String keyStorePassword;

    // ---- Oracle Wallet ----

    private String walletFileId;
    private String walletFileName;
    private String walletPassword;
}
