
package com.enterprise.embeddingvectordatabase.user.controller;

import com.enterprise.embeddingvectordatabase.user.dto.RegisterRequest;
import com.enterprise.embeddingvectordatabase.user.dto.UserResponse;
import com.enterprise.embeddingvectordatabase.user.service.UserService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/register") // path: /api/users/register
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(
            @Valid @RequestBody RegisterRequest request) {
        return userService.register(request);
    }
}
