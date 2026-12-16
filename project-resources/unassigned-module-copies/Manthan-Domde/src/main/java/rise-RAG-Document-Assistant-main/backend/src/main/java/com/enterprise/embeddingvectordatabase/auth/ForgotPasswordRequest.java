package com.enterprise.embeddingvectordatabase.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ForgotPasswordRequest(
        @NotBlank(message = "Email is required.")
        @Email(message = "A valid email address is required.")
        @Size(max = 320)
        String email
) {}