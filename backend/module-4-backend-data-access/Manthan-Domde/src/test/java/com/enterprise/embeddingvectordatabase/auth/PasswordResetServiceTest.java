package com.enterprise.embeddingvectordatabase.auth;

import com.enterprise.embeddingvectordatabase.repository.PasswordResetTokenRepository;
import com.enterprise.embeddingvectordatabase.repository.PasswordResetTokenRepository.ResetToken;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

    @Mock UserRepository userRepository;
    @Mock PasswordResetTokenRepository tokenRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock JavaMailSender mailSender;
    @Mock JdbcTemplate jdbcTemplate;

    private PasswordResetService service;

    private final AppUser activeUser = new AppUser(
            42L, "user@example.com", "old-hash",
            UserRole.USER, true, Instant.now()
    );

    @BeforeEach
    void setUp() {
        service = new PasswordResetService(
                userRepository, tokenRepository, passwordEncoder,
                mailSender, jdbcTemplate,
                "http://localhost:3000/", "noreply@example.com"
        );
    }

    @Test
    void shouldReturnGenericResponseForUnknownEmail() {
        when(userRepository.findByEmail("unknown@example.com"))
                .thenReturn(Optional.empty());

        PasswordResetResponse response =
                service.requestPasswordReset(" UNKNOWN@example.com ");

        assertTrue(response.success());
        verifyNoInteractions(mailSender);
        verify(tokenRepository, never()).create(anyLong(), anyString());
    }

    @Test
    void shouldInvalidateTokenGracefullyWhenOptionalMailSenderIsAbsent() {
        PasswordResetService serviceWithoutMail = new PasswordResetService(
                userRepository, tokenRepository, passwordEncoder,
                (JavaMailSender) null, jdbcTemplate,
                "http://localhost:3000/", ""
        );
        when(userRepository.findByEmail("user@example.com"))
                .thenReturn(Optional.of(activeUser));
        when(tokenRepository.hasRecentRequest(42L)).thenReturn(false);

        PasswordResetResponse response = serviceWithoutMail.requestPasswordReset("user@example.com");

        assertTrue(response.success());
        verify(tokenRepository, times(2)).invalidateOutstandingTokens(42L);
    }

    @Test
    void shouldNotSendResetEmailToDisabledUser() {
        AppUser disabled = new AppUser(
                43L, "disabled@example.com", "hash",
                UserRole.USER, false, Instant.now()
        );

        when(userRepository.findByEmail("disabled@example.com"))
                .thenReturn(Optional.of(disabled));

        assertTrue(service.requestPasswordReset(
                "disabled@example.com").success());

        verifyNoInteractions(mailSender);
        verify(tokenRepository, never()).create(anyLong(), anyString());
    }

    @Test
    void shouldSendResetEmailForActiveUser() {
        when(userRepository.findByEmail("user@example.com"))
                .thenReturn(Optional.of(activeUser));
        when(tokenRepository.hasRecentRequest(42L)).thenReturn(false);

        PasswordResetResponse response =
                service.requestPasswordReset(" USER@Example.com ");

        assertTrue(response.success());

        ArgumentCaptor<SimpleMailMessage> captor =
                ArgumentCaptor.forClass(SimpleMailMessage.class);

        verify(mailSender).send(captor.capture());

        SimpleMailMessage message = captor.getValue();
        assertArrayEquals(new String[]{"user@example.com"}, message.getTo());
        assertTrue(message.getText().contains(
                "http://localhost:3000/reset-password?token="));
        assertTrue(message.getText().contains("15 minutes"));

        verify(tokenRepository).invalidateOutstandingTokens(42L);
        verify(tokenRepository).create(eq(42L), anyString());
    }

    @Test
    void shouldThrottleRecentResetRequests() {
        when(userRepository.findByEmail("user@example.com"))
                .thenReturn(Optional.of(activeUser));
        when(tokenRepository.hasRecentRequest(42L)).thenReturn(true);

        assertTrue(service.requestPasswordReset(
                "user@example.com").success());

        verifyNoInteractions(mailSender);
        verify(tokenRepository, never()).create(anyLong(), anyString());
    }

    @Test
    void shouldInvalidateTokenWhenEmailDeliveryFails() {
        when(userRepository.findByEmail("user@example.com"))
                .thenReturn(Optional.of(activeUser));
        when(tokenRepository.hasRecentRequest(42L)).thenReturn(false);
        doThrow(new MailSendException("SMTP unavailable"))
                .when(mailSender).send(any(SimpleMailMessage.class));

        PasswordResetResponse response =
                service.requestPasswordReset("user@example.com");

        assertTrue(response.success());
        verify(tokenRepository, times(2)).invalidateOutstandingTokens(42L);
    }

    @Test
    void shouldResetPasswordWithValidToken() {
        when(tokenRepository.findValidForUpdate(anyString()))
                .thenReturn(Optional.of(new ResetToken(10L, 42L)));
        when(passwordEncoder.encode("NewSecurePassword123"))
                .thenReturn("new-password-hash");
        doReturn(1).when(jdbcTemplate).update(anyString(), any(Object[].class));

        PasswordResetResponse response = service.resetPassword(
                "valid-test-token", "NewSecurePassword123");

        assertTrue(response.success());
        assertTrue(response.message().contains("successfully"));

        verify(passwordEncoder).encode("NewSecurePassword123");
        verify(jdbcTemplate).update(
                anyString(), eq("new-password-hash"), eq(42L));
        verify(tokenRepository).markUsed(10L);
        verify(tokenRepository).invalidateOtherTokens(42L, 10L);
    }

    @Test
    void shouldRejectInvalidOrExpiredToken() {
        when(tokenRepository.findValidForUpdate(anyString()))
                .thenReturn(Optional.empty());

        assertThrows(ResponseStatusException.class,
                () -> service.resetPassword(
                        "invalid-token", "NewSecurePassword123"));

        verify(jdbcTemplate, never()).update(
                anyString(), any(), any());
    }

    @Test
    void shouldRejectBlankToken() {
        assertThrows(ResponseStatusException.class,
                () -> service.resetPassword(
                        " ", "NewSecurePassword123"));

        verifyNoInteractions(tokenRepository, jdbcTemplate);
    }

    @Test
    void shouldRejectPasswordShorterThanTwelveCharacters() {
        assertThrows(ResponseStatusException.class,
                () -> service.resetPassword("valid-token", "Short123"));

        verifyNoInteractions(tokenRepository, passwordEncoder, jdbcTemplate);
    }

    @Test
    void shouldRejectPasswordExceedingBcryptUtf8ByteLimit() {
        String oversizedPassword = "é".repeat(37);

        assertEquals(74, oversizedPassword.getBytes(
                java.nio.charset.StandardCharsets.UTF_8).length);

        assertThrows(ResponseStatusException.class,
                () -> service.resetPassword(
                        "valid-token", oversizedPassword));

        verifyNoInteractions(tokenRepository, passwordEncoder, jdbcTemplate);
    }

    @Test
    void shouldRejectMissingEmail() {
        assertThrows(ResponseStatusException.class,
                () -> service.requestPasswordReset(" "));

        verifyNoInteractions(userRepository, mailSender);
    }
}
