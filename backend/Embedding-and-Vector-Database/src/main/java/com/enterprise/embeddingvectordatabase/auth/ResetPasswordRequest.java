package com.enterprise.embeddingvectordatabase.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(
        @NotBlank(message = "Reset token is required.")
        @Size(max = 256, message = "Invalid reset token.")
        String token,

        @NotBlank(message = "New password is required.")
        @Size(min = 12, max = 72,
                message = "Password must contain between 12 and 72 characters.")
        String newPassword
) {}