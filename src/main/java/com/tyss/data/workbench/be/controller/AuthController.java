package com.tyss.data.workbench.be.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tyss.data.workbench.be.acoe.entity.TokenResponse;
import com.tyss.data.workbench.be.acoe.security.JwtUtil;
import com.tyss.data.workbench.be.dao.UserDao;
import com.tyss.data.workbench.be.data.model.dto.ApiResponse;
import com.tyss.data.workbench.be.data.model.dto.LoginDto;
import com.tyss.data.workbench.be.data.model.entities.User;
import com.tyss.data.workbench.be.utils.AESUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/user/api/auth")
public class AuthController {

    @Autowired
    private AuthenticationManager authManager;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private UserDetailsService userDetailsService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private UserDao userDao;

    @PostMapping("/login")
    public ResponseEntity<ApiResponse> login(@RequestBody Map<String, String> body) {

        System.out.println("=== LOGIN REQUEST RECEIVED ===");

        try {
            // 1️⃣ Get encrypted payload
            String encrypted = body.get("data");

            if (encrypted == null) {
                return new ResponseEntity<>(new ApiResponse(HttpStatus.BAD_REQUEST,400, "Missing encrypted data"), HttpStatus.BAD_REQUEST);
            }

            System.out.println("Encrypted payload received: " + encrypted);

            // 2️⃣ Decrypt AES → JSON string
            String decryptedJson = AESUtil.decrypt(encrypted);

            System.out.println("Decrypted JSON: " + decryptedJson);

            // 3️⃣ Convert JSON → LoginDto
            ObjectMapper mapper = new ObjectMapper();
            LoginDto request = mapper.readValue(decryptedJson, LoginDto.class);

            String email = request.getEmail();
            String rawPassword = request.getPassword();

            System.out.println("Email from decrypted JSON  : " + email);
            System.out.println("Password from decrypted JSON: " + rawPassword);

            // 4️⃣ Authenticate
            Authentication authentication = authManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            email,
                            rawPassword
                    )
            );

            System.out.println("Authentication SUCCESSFUL");

            UserDetails springUser = (UserDetails) authentication.getPrincipal();

            // 5️⃣ Load full user
            User dbUser = userDao.findByEmail(email);

            List<String> userProjects =
                    dbUser.getProjectsAllocated() != null
                            ? new ArrayList<>(dbUser.getProjectsAllocated())
                            : new ArrayList<>();

            // 6️⃣ Generate JWT
            String token = jwtUtil.generateToken(
                    dbUser,
                    springUser.getAuthorities(),
                    userProjects
            );

            System.out.println("JWT Token generated successfully.");
            System.out.println("=== LOGIN SUCCESS ===");

            return ResponseEntity.ok(new ApiResponse(HttpStatus.OK,200,
                    new TokenResponse(
                            token,
                            dbUser.getEmail(),
                            dbUser.getUserId(),
                            dbUser.getUsername(),
                            dbUser.getRole()
                    ))
            );

        } catch (Exception ex) {
            System.out.println("=== LOGIN FAILED ===");
            System.out.println("Exception type : " + ex.getClass().getName());
            System.out.println("Exception msg  : " + ex.getMessage());
            ex.printStackTrace();
            return new ResponseEntity(new ApiResponse(HttpStatus.OK,403,"Login failed: " + ex.getMessage()), HttpStatus.UNAUTHORIZED);
        }
    }


}
