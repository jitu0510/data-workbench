package com.tyss.data.workbench.be.controller;

import com.tyss.data.workbench.be.acoe.entity.TokenResponse;
import com.tyss.data.workbench.be.acoe.security.JwtUtil;
import com.tyss.data.workbench.be.data.model.dto.LoginDto;
import org.springframework.beans.factory.annotation.Autowired;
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

@RestController
@RequestMapping("/auth")
public class AuthController {

    @Autowired
    private AuthenticationManager authManager;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private UserDetailsService userDetailsService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginDto request) {

        System.out.println("=== LOGIN REQUEST RECEIVED ===");
        System.out.println("PasswordEncoder class: " + passwordEncoder.getClass());

        System.out.println("Email from request  : " + request.getEmail());
        System.out.println("Password (raw)      : " + (request.getPassword() != null ? request.getPassword() : "[NULL]"));

        try {
            System.out.println("Calling AuthenticationManager.authenticate()...");

            Authentication authentication = authManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            request.getEmail(),
                            request.getPassword()
                    )
            );

            System.out.println("Authentication SUCCESSFUL");
            System.out.println("Principal class: " + authentication.getPrincipal().getClass().getName());

            UserDetails user = (UserDetails) authentication.getPrincipal();

            System.out.println("Loaded UserDetails:");
            System.out.println(" - Username: " + user.getUsername());
          //  System.out.println(" - Password starts with $2a$: " + user.getPassword().startsWith("$2a$"));
            System.out.println(" - Authorities: " + user.getAuthorities());

            String token = jwtUtil.generateToken(user);
            System.out.println("JWT Token generated successfully.");

            System.out.println("=== LOGIN SUCCESS ===");
            return ResponseEntity.ok(new TokenResponse(token));

        } catch (Exception ex) {
            System.out.println("=== LOGIN FAILED ===");
            System.out.println("Exception type : " + ex.getClass().getName());
            System.out.println("Exception msg  : " + ex.getMessage());
            ex.printStackTrace();
            return ResponseEntity.status(403).body("Login failed: " + ex.getMessage());
        }
    }

}

