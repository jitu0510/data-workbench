package com.tyss.data.workbench.be.service.impl;

import com.tyss.data.workbench.be.dao.UserDao;
import com.tyss.data.workbench.be.data.model.dto.ApiResponse;
import com.tyss.data.workbench.be.data.model.dto.SignUpDto;
import com.tyss.data.workbench.be.data.model.dto.UpdateUserDto;
import com.tyss.data.workbench.be.data.model.entities.User;
import com.tyss.data.workbench.be.service.ProjectService;
import com.tyss.data.workbench.be.service.UserService;
import com.tyss.data.workbench.be.utils.AESUtil;
import com.tyss.data.workbench.be.utils.ResponseUtil;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserDao userDao;

    private final ProjectService projectService;

    private final ModelMapper modelMapper;

    @Override
    public ResponseEntity<ApiResponse> signUp(String adminEmail, SignUpDto signUpDto) throws Exception {
        User existingUser = userDao.findByEmailCheck(signUpDto.getEmail());
        if(Objects.isNull(existingUser)){
            User admin = userDao.findByEmail(adminEmail);
            if(admin.getRole().equals("ADMIN")){
                String encryptedPassword = signUpDto.getPassword();
                String password = AESUtil.decrypt(encryptedPassword);
                validatePassword(password);
                BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

                User user = User.builder()
                        .userId(UUID.randomUUID().toString())
                        .email(signUpDto.getEmail())
                        .password(encoder.encode(password))
                        .role(signUpDto.getRole())
                        .phoneNumber(signUpDto.getPhoneNumber())
                        .username(signUpDto.getUsername())
                        .build();
                user.setCreateEntity(admin.getUsername(), admin.getEmail());
                user.setModifiedEntity(admin.getUsername(), admin.getEmail());
                User savedUser = userDao.signUp(user);
                savedUser.setPassword("<Encrypted>");
                return ResponseUtil.getCreatedResponse(savedUser);
            }
            return ResponseUtil.getBadRequestResponse("You're not an authorized person to create an user");
        }
        return ResponseUtil.getBadRequestResponse("Email ID is already registered with another user");
    }

    private void validatePassword(String password) {
        String pattern = "^(?=.*[A-Z])(?=.*[a-z])(?=.*\\d)(?=.*[@$]).{9,16}$";

        if (password == null || !password.matches(pattern)) {
            throw new IllegalArgumentException(
                    "Password must be 9–16 chars long and include uppercase, lowercase, digit, and @ or $"
            );
        }
    }

    @Override
    public ResponseEntity<ApiResponse> signIn(String email, String password){
        return ResponseUtil.getOkResponse(userDao.signIn(email, password));
    }

    @Override
    public ResponseEntity<ApiResponse> getAllUsers(String adminEmail) {
        User admin = userDao.findByEmail(adminEmail);
        if(admin.getRole().equals("ADMIN"))
            return ResponseUtil.getOkResponse(userDao.findAllUserByRole("USER"));
        return ResponseUtil.getBadRequestResponse("You're not an authorized person to see the users");
    }

    @Override
    public ResponseEntity<ApiResponse> deleteUser(String adminEmail, String userEmail) {
        User admin = userDao.findByEmail(adminEmail);
        if (!admin.getRole().equals("ADMIN"))
            return ResponseUtil.getBadRequestResponse("You're not an authorized person");
        User user = userDao.findByEmail(userEmail);
        if (Objects.nonNull(user.getProjectsAllocated())) {
            user.getProjectsAllocated().stream()
                    .forEach(project -> {
                        projectService.removeProjectFromUser(adminEmail, project, userEmail);
                        projectService.updateProject(project);
                    });
        }
        userDao.deleteUser(user);
        return ResponseUtil.getOkResponse("User deleted successfully");
    }

    @Override
    public ResponseEntity<ApiResponse> updateUser(String adminEmail, String userId, UpdateUserDto updateUserDto) {
        User admin = userDao.findByEmail(adminEmail);
        User existingUser = userDao.findByEmailCheck(updateUserDto.getEmail());
//        if(Objects.nonNull(existingUser)){
//            return ResponseUtil.getBadRequestResponse("Email ID is already registered with another user");
//        }
        if (!admin.getRole().equals("ADMIN"))
            return ResponseUtil.getBadRequestResponse("You're not an authorized person");
        User user = userDao.findUserByUserId(userId);
        modelMapper.map(updateUserDto, user);
        user.setModifiedEntity(admin.getUsername(), admin.getEmail());
        return ResponseUtil.getOkResponse(userDao.updateUser(user));
    }

}