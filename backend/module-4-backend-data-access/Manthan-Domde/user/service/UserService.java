
package com.enterprise.embeddingvectordatabase.user.service;

import com.enterprise.embeddingvectordatabase.user.dto.RegisterRequest;
import com.enterprise.embeddingvectordatabase.user.dto.UserResponse;
import com.enterprise.embeddingvectordatabase.user.entity.User;
import com.enterprise.embeddingvectordatabase.user.repository.UserRepository;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public UserResponse register(RegisterRequest request) {

        if (userRepository.existsByEmail(request.getEmail())) {
            throw new IllegalArgumentException(
                    "Email is already registered");
        }

        User user = new User();
        user.setName(request.getName());
        user.setEmail(request.getEmail());
        user.setPassword(
                passwordEncoder.encode(request.getPassword()));
        user.setRole("USER");

        return UserResponse.from(userRepository.save(user));
    }
}
