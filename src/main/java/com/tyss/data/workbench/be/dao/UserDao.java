package com.tyss.data.workbench.be.dao;

import com.tyss.data.workbench.be.data.model.entities.User;

import java.util.List;

public interface UserDao {
    User signUp(User user);
    User signIn(String email, String password);
    User updateUser(User user);
    User findByEmail(String userEmail);
    User findByEmailCheck(String userEmail);
    User findUserByUserId(String userId);

    List<User> findAllUserByRole(String role);

    void deleteUser(User user);

}
