package com.enterprise.embeddingvectordatabase.auth;

import com.enterprise.embeddingvectordatabase.controller.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PasswordResetControllerTest {

    @Test
    void shouldHandleForgotPasswordRequest() throws Exception {
        PasswordResetService service = mock(PasswordResetService.class);
        when(service.requestPasswordReset("user@example.com"))
                .thenReturn(new PasswordResetResponse(true, "If an account exists, a reset link has been sent."));

        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new PasswordResetController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"user@example.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(service).requestPasswordReset("user@example.com");
    }

    @Test
    void shouldHandleResetPasswordRequest() throws Exception {
        PasswordResetService service = mock(PasswordResetService.class);
        when(service.resetPassword("raw-token-123", "NewStrongPass!123"))
                .thenReturn(new PasswordResetResponse(true, "Password reset successful."));

        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new PasswordResetController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"raw-token-123\",\"newPassword\":\"NewStrongPass!123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(service).resetPassword("raw-token-123", "NewStrongPass!123");
    }

    @Test
    void shouldRejectBlankEmailInForgotPassword() throws Exception {
        PasswordResetService service = mock(PasswordResetService.class);
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new PasswordResetController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"\"}"))
                .andExpect(status().isBadRequest());
    }
}
