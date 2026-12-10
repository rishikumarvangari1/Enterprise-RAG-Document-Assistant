package com.enterprise.embeddingvectordatabase.auth;

public record AuthResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        UserInfo user
) {

    public record UserInfo(
            Long id,
            String email,
            String role
    ) {}
}