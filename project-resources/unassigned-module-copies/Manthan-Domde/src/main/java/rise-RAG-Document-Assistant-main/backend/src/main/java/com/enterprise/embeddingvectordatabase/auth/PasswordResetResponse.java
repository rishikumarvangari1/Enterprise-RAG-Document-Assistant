package com.enterprise.embeddingvectordatabase.auth;

public record PasswordResetResponse(
        boolean success,
        String message
) {}