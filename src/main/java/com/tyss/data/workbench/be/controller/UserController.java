package com.tyss.data.workbench.be.controller;

import com.tyss.data.workbench.be.data.model.dto.ApiResponse;
import com.tyss.data.workbench.be.data.model.dto.LoginDto;
import com.tyss.data.workbench.be.data.model.dto.SignUpDto;
import com.tyss.data.workbench.be.data.model.dto.UpdateUserDto;
import com.tyss.data.workbench.be.service.UserService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/user/api")
@RequiredArgsConstructor
@Validated
public class UserController {

    private final UserService userService;

    @PostMapping("/signup")
    public ResponseEntity<ApiResponse> signup(
            @NotNull(message = "Admin email cannot be null") @NotBlank(message = "Admin email cannot be blank") @Email @RequestParam String adminEmail,
            @Valid @RequestBody SignUpDto signUpDto) throws Exception {
        return userService.signUp(adminEmail, signUpDto);
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse> login(@NotNull(message = "Login details cannot be null") @Valid @RequestBody LoginDto loginDto) {
        return userService.signIn(loginDto.getEmail(), loginDto.getPassword());
    }

    @GetMapping("/getAllUsers")
    public ResponseEntity<ApiResponse> getAllUsers(
            @NotNull(message = "Admin email cannot be null") @NotBlank(message = "Admin email cannot be blank") @Email @RequestParam String adminEmail) {
        return userService.getAllUsers(adminEmail);
    }

    @PutMapping("/updateUser")
    public ResponseEntity<ApiResponse> updateUser(
            @NotNull(message = "Admin email cannot be null") @NotBlank(message = "Admin email cannot be blank") @Email @RequestParam String adminEmail,
            @NotBlank(message = "User id cannot be blank") @NotNull(message = "User id cannot be null") @RequestParam String userId,
            @Valid @RequestBody UpdateUserDto updateUserDto) {
        return userService.updateUser(adminEmail, userId, updateUserDto);
    }

    @DeleteMapping("/delete")
    public ResponseEntity<ApiResponse> deleteUser(
            @NotNull(message = "Admin email cannot be null") @NotBlank(message = "Admin email cannot be blank") @Email @RequestParam String adminEmail,
            @NotNull(message = "User email cannot be null") @NotBlank(message = "User email cannot be blank") @Email @RequestParam String userEmail) {
        return userService.deleteUser(adminEmail, userEmail);
    }

}