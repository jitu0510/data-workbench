package com.tyss.data.workbench.be.acoe.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class TokenResponse {

    private String token;
    private String email;
    private String userId;
    private String username;
    private String role;
}
