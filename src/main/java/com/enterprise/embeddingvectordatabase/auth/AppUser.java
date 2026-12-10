package com.enterprise.embeddingvectordatabase.auth;

import java.time.Instant;

public record AppUser(
        Long id,
        String email,
        String passwordHash,
        UserRole role,
        boolean enabled,
        Instant createdAt
) {
}