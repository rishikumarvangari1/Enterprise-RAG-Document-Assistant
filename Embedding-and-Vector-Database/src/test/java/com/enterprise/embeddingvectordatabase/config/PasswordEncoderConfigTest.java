package com.enterprise.embeddingvectordatabase.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;

class PasswordEncoderConfigTest {

    private final PasswordEncoderConfig configuration = new PasswordEncoderConfig();

    @Test
    void shouldConfigureBCryptWithStrengthTwelve() {
        PasswordEncoder encoder = configuration.passwordEncoder();

        assertNotNull(encoder);
        assertInstanceOf(BCryptPasswordEncoder.class, encoder);

        BCryptPasswordEncoder bcrypt = (BCryptPasswordEncoder) encoder;
        String hash = bcrypt.encode("StrengthVerification123");

        assertNotNull(hash);
        assertTrue(hash.matches("^\\$2[aby]\\$12\\$.*"),
                "BCrypt hash must use strength 12");
    }

    @Test
    void shouldHashAndVerifyPasswordsSecurely() {
        PasswordEncoder encoder = configuration.passwordEncoder();
        String rawPassword = "SecurePassword123";

        String encodedPassword = encoder.encode(rawPassword);

        assertNotNull(encodedPassword);
        assertNotEquals(rawPassword, encodedPassword);
        assertTrue(encodedPassword.startsWith("$2a$12$") ||
                   encodedPassword.startsWith("$2b$12$") ||
                   encodedPassword.startsWith("$2y$12$"));

        assertTrue(encoder.matches(rawPassword, encodedPassword));
        assertFalse(encoder.matches("WrongPassword123", encodedPassword));
    }
}