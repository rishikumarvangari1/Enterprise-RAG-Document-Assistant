
package com.enterprise.embeddingvectordatabase.controller;

import java.io.IOException;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.*;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler exceptionHandler =
            new GlobalExceptionHandler();

    @Test
    void shouldHandleIllegalArgumentException() {

        IllegalArgumentException exception =
                new IllegalArgumentException("Invalid input provided");

        ResponseEntity<Map<String, Object>> response =
                exceptionHandler.handleIllegalArgumentException(exception);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(false, response.getBody().get("success"));
        assertEquals("Invalid input provided",
                response.getBody().get("message"));
    }

    @Test
    void shouldHandleIOException() {

        IOException exception = new IOException("File reading failed");

        ResponseEntity<Map<String, Object>> response =
                exceptionHandler.handleIOException(exception);

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR,
                response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(false, response.getBody().get("success"));
        assertEquals(
                "An error occurred while reading the uploaded file",
                response.getBody().get("message"));
    }

    @Test
    void shouldHandleUnexpectedException() {

        Exception exception = new Exception("Unexpected error");

        ResponseEntity<Map<String, Object>> response =
                exceptionHandler.handleGeneralException(exception);

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR,
                response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(false, response.getBody().get("success"));
        assertEquals("An unexpected error occurred",
                response.getBody().get("message"));
    }
}
