package com.enterprise.embeddingvectordatabase.controller;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.server.ResponseStatusException;

import static org.mockito.Mockito.mock;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler =
            new GlobalExceptionHandler();

    @Test
    void shouldNotExposeInternalIllegalStateExceptionMessage() {
        String internalMessage =
                "Database password or JDBC connection details must remain private";

        ResponseEntity<Map<String, Object>> response =
                handler.handleIllegalStateException(
                        new IllegalStateException(internalMessage));

        assertEquals(HttpStatus.BAD_GATEWAY, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(false, response.getBody().get("success"));
        assertEquals(
                "A service operation failed. Please try again later.",
                response.getBody().get("message"));
        assertFalse(response.getBody().toString().contains(internalMessage));
        assertFalse(response.getBody().toString().contains("JDBC"));
    }

    @Test
    void shouldReturnGenericMessageWhenIllegalStateExceptionHasNoMessage() {
        ResponseEntity<Map<String, Object>> response =
                handler.handleIllegalStateException(
                        new IllegalStateException());

        assertEquals(HttpStatus.BAD_GATEWAY, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(
                "A service operation failed. Please try again later.",
                response.getBody().get("message"));
    }

    @Test
    void shouldReturnBadRequestForInvalidAuthenticationInput() {
        MethodArgumentNotValidException exception =
                mock(MethodArgumentNotValidException.class);

        ResponseEntity<Map<String, Object>> response =
                handler.handleMethodArgumentNotValidException(exception);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(false, response.getBody().get("success"));
        assertEquals(
                "Invalid request. Please check the submitted fields.",
                response.getBody().get("message"));
    }

    @Test
    void shouldPreserveConflictStatusForDuplicateRegistration() {
        ResponseStatusException exception =
                new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "An account with this email already exists.");

        ResponseEntity<Map<String, Object>> response =
                handler.handleResponseStatusException(exception);

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(
                "An account with this email already exists.",
                response.getBody().get("message"));
    }

    @Test
    void shouldPreserveUnauthorizedStatusForInvalidCredentials() {
        ResponseStatusException exception =
                new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Invalid email or password.");

        ResponseEntity<Map<String, Object>> response =
                handler.handleResponseStatusException(exception);

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(
                "Invalid email or password.",
                response.getBody().get("message"));
    }

    @Test
    void shouldReturnGenericMessageWhenResponseStatusHasNoReason() {
        ResponseStatusException exception =
                new ResponseStatusException(HttpStatus.BAD_REQUEST);

        ResponseEntity<Map<String, Object>> response =
                handler.handleResponseStatusException(exception);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                response.getBody().get("message"));
    }}