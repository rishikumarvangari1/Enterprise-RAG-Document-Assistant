package com.enterprise.embeddingvectordatabase.controller;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler exceptionHandler =
            new GlobalExceptionHandler();

    @Test
    void shouldHandleIllegalArgumentException() {

        // Arrange
        IllegalArgumentException exception =
                new IllegalArgumentException("Invalid input provided");

        // Act
        ResponseEntity<Map<String, Object>> response =
                exceptionHandler.handleIllegalArgumentException(exception);

        // Assert
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());

        assertNotNull(response.getBody());

        assertEquals(false, response.getBody().get("success"));

        assertEquals(
                "Invalid input provided",
                response.getBody().get("message")
        );
    }
}