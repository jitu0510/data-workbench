package com.tyss.data.workbench.be.controller;

import com.tyss.data.workbench.be.acoe.entity.TokenResponse;
import com.tyss.data.workbench.be.acoe.security.JwtUtil;
import com.tyss.data.workbench.be.dao.UserDao;
import com.tyss.data.workbench.be.data.model.dto.LoginDto;
import com.tyss.data.workbench.be.data.model.entities.User;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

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

    @Autowired
    private UserDao userDao;

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginDto request) {

        System.out.println("=== LOGIN REQUEST RECEIVED ===");
        System.out.println("PasswordEncoder class: " + passwordEncoder.getClass());
        System.out.println("Email from request  : " + request.getEmail());

        try {
            Authentication authentication = authManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            request.getEmail(),
                            request.getPassword()
                    )
            );

            System.out.println("Authentication SUCCESSFUL");

            UserDetails springUser = (UserDetails) authentication.getPrincipal();

            // Fetch full user object from DB
            User dbUser = userDao.findByEmail(request.getEmail());

            System.out.println("Loaded UserDetails:");
            System.out.println(" - Username: " + springUser.getUsername());
            System.out.println(" - Authorities: " + springUser.getAuthorities());

            Set<String> projectsAllocated = dbUser.getProjectsAllocated();
            List<String> userProjects = new ArrayList<>();
            for(String projectAllocated : projectsAllocated){
                userProjects.add(projectAllocated);
            }
            // Add user projects (example; replace with your logic)

            // Generate token with full user info
            String token = jwtUtil.generateToken(
                    dbUser,
                    springUser.getAuthorities(),
                    userProjects
            );
            System.out.println("JWT Token generated successfully.");
            System.out.println("=== LOGIN SUCCESS ===");

            return ResponseEntity.ok(new TokenResponse(token, dbUser.getEmail(), dbUser.getUserId() ,dbUser.getUsername()));

        } catch (Exception ex) {
            System.out.println("=== LOGIN FAILED ===");
            System.out.println("Exception type : " + ex.getClass().getName());
            System.out.println("Exception msg  : " + ex.getMessage());
            ex.printStackTrace();
            return ResponseEntity.status(403).body("Login failed: " + ex.getMessage());
        }
    }


}
