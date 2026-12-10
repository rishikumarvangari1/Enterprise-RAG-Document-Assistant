package com.enterprise.embeddingvectordatabase.auth;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtEncoder jwtEncoder;

    @Mock
    private Jwt jwt;

    private AuthService authService;

    private static final String VALID_PASSWORD = "SecurePassword123";

    @BeforeEach
    void setUp() {
        authService = new AuthService(
                userRepository,
                passwordEncoder,
                jwtEncoder,
                3600
        );

        lenient().when(jwtEncoder.encode(any(JwtEncoderParameters.class)))
                .thenReturn(jwt);

        lenient().when(jwt.getTokenValue()).thenReturn("test.jwt.token");
    }

    @Test
    void shouldRegisterUserSuccessfully() {
        AppUser user = user(1L, "user@example.com", "hashed-password",
                UserRole.USER, true);

        when(userRepository.existsByEmail("user@example.com")).thenReturn(false);
        when(passwordEncoder.encode(VALID_PASSWORD)).thenReturn("hashed-password");
        when(userRepository.insert(
                "user@example.com", "hashed-password", UserRole.USER
        )).thenReturn(user);

        AuthResponse response = authService.register(
                new RegisterRequest("user@example.com", VALID_PASSWORD)
        );

        assertNotNull(response);
        assertEquals("test.jwt.token", response.accessToken());
        assertEquals("Bearer", response.tokenType());
        assertEquals(3600, response.expiresIn());
        assertEquals("user@example.com", response.user().email());
        assertEquals("USER", response.user().role());

        verify(userRepository).insert(
                "user@example.com", "hashed-password", UserRole.USER
        );
    }

    @Test
    void shouldNormalizeEmailDuringRegistration() {
        AppUser user = user(2L, "user@example.com", "hashed-password",
                UserRole.USER, true);

        when(userRepository.existsByEmail("user@example.com")).thenReturn(false);
        when(passwordEncoder.encode(VALID_PASSWORD)).thenReturn("hashed-password");
        when(userRepository.insert(
                "user@example.com", "hashed-password", UserRole.USER
        )).thenReturn(user);

        authService.register(
                new RegisterRequest("  USER@Example.COM  ", VALID_PASSWORD)
        );

        verify(userRepository).existsByEmail("user@example.com");
        verify(userRepository).insert(
                "user@example.com", "hashed-password", UserRole.USER
        );
    }

    @Test
    void shouldRejectDuplicateEmailRegistration() {
        when(userRepository.existsByEmail("user@example.com")).thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> authService.register(
                        new RegisterRequest("user@example.com", VALID_PASSWORD)
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(userRepository, never()).insert(anyString(), anyString(), any());
        verify(passwordEncoder, never()).encode(anyString());
    }

    @Test
    void shouldRejectConcurrentDuplicateRegistration() {
        when(userRepository.existsByEmail("user@example.com")).thenReturn(false);
        when(passwordEncoder.encode(VALID_PASSWORD)).thenReturn("hashed-password");
        when(userRepository.insert(
                "user@example.com", "hashed-password", UserRole.USER
        )).thenThrow(new DuplicateKeyException("duplicate email"));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> authService.register(
                        new RegisterRequest("user@example.com", VALID_PASSWORD)
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
    }

    @Test
    void shouldAlwaysAssignUserRoleDuringPublicRegistration() {
        AppUser user = user(3L, "user@example.com", "hashed-password",
                UserRole.USER, true);

        when(userRepository.existsByEmail(anyString())).thenReturn(false);
        when(passwordEncoder.encode(VALID_PASSWORD)).thenReturn("hashed-password");
        when(userRepository.insert(anyString(), anyString(), eq(UserRole.USER)))
                .thenReturn(user);

        authService.register(
                new RegisterRequest("user@example.com", VALID_PASSWORD)
        );

        verify(userRepository).insert(
                "user@example.com", "hashed-password", UserRole.USER
        );
    }

    @Test
    void shouldRejectPasswordShorterThanTwelveCharacters() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> authService.register(
                        new RegisterRequest("user@example.com", "Short12345")
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verifyNoInteractions(passwordEncoder);
        verify(userRepository, never()).insert(anyString(), anyString(), any());
    }

    @Test
    void shouldRejectPasswordExceedingSeventyTwoUtf8Bytes() {
        String oversizedPassword = "é".repeat(37);

        assertEquals(74, oversizedPassword.getBytes(
                java.nio.charset.StandardCharsets.UTF_8
        ).length);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> authService.register(
                        new RegisterRequest("user@example.com", oversizedPassword)
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void shouldReturnJwtContainingExpectedClaims() {
        AppUser user = user(4L, "user@example.com", "hashed-password",
                UserRole.USER, true);

        when(userRepository.existsByEmail(anyString())).thenReturn(false);
        when(passwordEncoder.encode(VALID_PASSWORD)).thenReturn("hashed-password");
        when(userRepository.insert(anyString(), anyString(), any()))
                .thenReturn(user);

        authService.register(
                new RegisterRequest("user@example.com", VALID_PASSWORD)
        );

        ArgumentCaptor<JwtEncoderParameters> captor =
                ArgumentCaptor.forClass(JwtEncoderParameters.class);

        verify(jwtEncoder).encode(captor.capture());

        JwtEncoderParameters parameters = captor.getValue();

        assertEquals(
                "enterprise-rag-document-assistant",
                parameters.getClaims().getClaim("iss")
        );
        assertEquals(
                "user@example.com",
                parameters.getClaims().getSubject()
        );
        assertEquals(
                List.of("USER"),
                parameters.getClaims().getClaim("roles")
        );
        assertNotNull(parameters.getClaims().getIssuedAt());
        assertNotNull(parameters.getClaims().getExpiresAt());
        assertTrue(parameters.getClaims().getExpiresAt().isAfter(
                parameters.getClaims().getIssuedAt()
        ));
    }

    @Test
    void shouldLoginSuccessfullyWithValidCredentials() {
        AppUser user = user(5L, "user@example.com", "hashed-password",
                UserRole.USER, true);

        when(userRepository.findByEmail("user@example.com"))
                .thenReturn(Optional.of(user));
        when(passwordEncoder.matches(VALID_PASSWORD, "hashed-password"))
                .thenReturn(true);

        AuthResponse response = authService.login(
                new LoginRequest("user@example.com", VALID_PASSWORD)
        );

        assertNotNull(response);
        assertEquals("test.jwt.token", response.accessToken());
        assertEquals("user@example.com", response.user().email());
        assertEquals("USER", response.user().role());

        verify(passwordEncoder).matches(VALID_PASSWORD, "hashed-password");
    }

    @Test
    void shouldNormalizeEmailDuringLogin() {
        AppUser user = user(6L, "user@example.com", "hashed-password",
                UserRole.USER, true);

        when(userRepository.findByEmail("user@example.com"))
                .thenReturn(Optional.of(user));
        when(passwordEncoder.matches(VALID_PASSWORD, "hashed-password"))
                .thenReturn(true);

        authService.login(
                new LoginRequest(" USER@Example.COM ", VALID_PASSWORD)
        );

        verify(userRepository).findByEmail("user@example.com");
    }

    @Test
    void shouldRejectUnknownEmailDuringLogin() {
        when(userRepository.findByEmail("unknown@example.com"))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> authService.login(
                        new LoginRequest("unknown@example.com", VALID_PASSWORD)
                )
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
        verify(passwordEncoder, never()).matches(anyString(), anyString());
    }

    @Test
    void shouldRejectIncorrectPassword() {
        AppUser user = user(7L, "user@example.com", "hashed-password",
                UserRole.USER, true);

        when(userRepository.findByEmail("user@example.com"))
                .thenReturn(Optional.of(user));
        when(passwordEncoder.matches("IncorrectPassword123", "hashed-password"))
                .thenReturn(false);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> authService.login(
                        new LoginRequest(
                                "user@example.com",
                                "IncorrectPassword123"
                        )
                )
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
    }

    @Test
    void shouldRejectDisabledUser() {
        AppUser user = user(8L, "user@example.com", "hashed-password",
                UserRole.USER, false);

        when(userRepository.findByEmail("user@example.com"))
                .thenReturn(Optional.of(user));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> authService.login(
                        new LoginRequest("user@example.com", VALID_PASSWORD)
                )
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
        verify(passwordEncoder, never()).matches(anyString(), anyString());
    }

    @Test
    void shouldRejectLoginPasswordExceedingBcryptByteLimit() {
        String oversizedPassword = "é".repeat(37);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> authService.login(
                        new LoginRequest("user@example.com", oversizedPassword)
                )
        );

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
        verifyNoInteractions(userRepository);
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void shouldRejectNonPositiveJwtExpiration() {
        assertThrows(
                IllegalStateException.class,
                () -> new AuthService(
                        userRepository,
                        passwordEncoder,
                        jwtEncoder,
                        0
                )
        );

        assertThrows(
                IllegalStateException.class,
                () -> new AuthService(
                        userRepository,
                        passwordEncoder,
                        jwtEncoder,
                        -1
                )
        );
    }

    private AppUser user(
            Long id,
            String email,
            String passwordHash,
            UserRole role,
            boolean enabled
    ) {
        return new AppUser(
                id,
                email,
                passwordHash,
                role,
                enabled,
                Instant.now()
        );
    }
}