package com.tyss.data.workbench.be.dao.impl;

import com.tyss.data.workbench.be.dao.UserDao;
import com.tyss.data.workbench.be.data.model.entities.User;
import com.tyss.data.workbench.be.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.NoSuchElementException;

@Repository
@RequiredArgsConstructor
public class UserDaoImpl implements UserDao {

    private final UserRepository userRepository;

    @Override
    public User signUp(User user){
        return userRepository.save(user);
    }

    @Override
    public User signIn(String email, String password){
        return userRepository.findByEmailAndPassword(email, password).orElseThrow(() -> new NoSuchElementException("Email or password incorrect"));
    }

    @Override
    public User updateUser(User user){
        return userRepository.save(user);
    }

    @Override
    public User findByEmail(String userEmail){
        return userRepository.findByEmail(userEmail).orElseThrow(() -> new NoSuchElementException("User with email not found " + userEmail));
    }

    @Override
    public User findByEmailCheck(String userEmail){
        return userRepository.findByEmail(userEmail).orElse(null);
    }

    @Override
    public User findUserByUserId(String userId){
        return userRepository.findById(userId).orElseThrow(() -> new NoSuchElementException("User with id not found" + userId));
    }

    @Override
    public List<User> findAllUserByRole(String role) {
        return userRepository.findByRole(role);
    }

    @Override
    public void deleteUser(User user){
        userRepository.delete(user);
    }
}
