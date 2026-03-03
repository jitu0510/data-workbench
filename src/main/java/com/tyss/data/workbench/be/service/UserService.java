package com.tyss.data.workbench.be.service;

import com.tyss.data.workbench.be.data.model.dto.ApiResponse;
import com.tyss.data.workbench.be.data.model.dto.SignUpDto;
import com.tyss.data.workbench.be.data.model.dto.UpdateUserDto;
import org.springframework.http.ResponseEntity;

public interface UserService {
    ResponseEntity<ApiResponse> signUp(String adminId, SignUpDto signUpDto) throws Exception;
    ResponseEntity<ApiResponse> signIn(String email, String password);
    ResponseEntity<ApiResponse> getAllUsers(String adminEmail);
    ResponseEntity<ApiResponse> deleteUser(String adminEmail, String userEmail);

    ResponseEntity<ApiResponse> updateUser(String adminEmail, String userId, UpdateUserDto updateUserDto);
}
