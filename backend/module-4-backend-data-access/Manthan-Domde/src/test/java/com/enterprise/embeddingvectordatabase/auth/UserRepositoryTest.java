package com.enterprise.embeddingvectordatabase.auth;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserRepositoryTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Mock
    private java.sql.ResultSet resultSet;

    private UserRepository repository;

    @BeforeEach
    void setUp() {
        repository = new UserRepository(jdbcTemplate);
    }

    @Test
    void shouldNormalizeEmailWhenFindingByEmail() {
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), eq("user@example.com")))
                .thenReturn(List.of());

        assertTrue(repository.findByEmail("  USER@EXAMPLE.COM  ").isEmpty());
    }

    @Test
    void shouldRejectNullAndBlankEmailWhenFindingByEmail() {
        assertThrows(IllegalArgumentException.class, () -> repository.findByEmail(null));
        assertThrows(IllegalArgumentException.class, () -> repository.findByEmail("  "));
    }

    @Test
    void shouldReturnEmptyForInvalidIds() {
        assertTrue(repository.findById(null).isEmpty());
        assertTrue(repository.findById(0L).isEmpty());
        assertTrue(repository.findById(-1L).isEmpty());
        verifyNoInteractions(jdbcTemplate);
    }

    @Test
    void shouldReturnEmptyWhenUserIdDoesNotExist() {
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), eq(42L)))
                .thenReturn(List.of());

        assertTrue(repository.findById(42L).isEmpty());
    }

    @Test
    void shouldCheckEmailExistence() {
        when(jdbcTemplate.queryForObject(anyString(), eq(Boolean.class), eq("user@example.com")))
                .thenReturn(true);

        assertTrue(repository.existsByEmail("USER@EXAMPLE.COM"));
    }

    @Test
    void shouldReturnFalseWhenEmailDoesNotExist() {
        when(jdbcTemplate.queryForObject(anyString(), eq(Boolean.class), eq("user@example.com")))
                .thenReturn(false);

        assertFalse(repository.existsByEmail("user@example.com"));
    }

    @Test
    void shouldReturnFalseWhenExistenceResultIsNull() {
        when(jdbcTemplate.queryForObject(anyString(), eq(Boolean.class), eq("user@example.com")))
                .thenReturn(null);

        assertFalse(repository.existsByEmail("user@example.com"));
    }

    @Test
    void shouldRejectInvalidInsertArguments() {
        assertThrows(IllegalArgumentException.class,
                () -> repository.insert("user@example.com", null, UserRole.USER));

        assertThrows(IllegalArgumentException.class,
                () -> repository.insert("user@example.com", "   ", UserRole.USER));

        assertThrows(IllegalArgumentException.class,
                () -> repository.insert("user@example.com", "hash", null));
    }

    @Test
    void shouldRejectInvalidEmailDuringInsert() {
        assertThrows(IllegalArgumentException.class,
                () -> repository.insert(null, "hash", UserRole.USER));

        assertThrows(IllegalArgumentException.class,
                () -> repository.insert(" ", "hash", UserRole.USER));
    }

    @Test
    void shouldMapUserDatabaseColumnsWithTimestamp() throws Exception {
        Instant createdAt = Instant.parse("2026-01-01T10:00:00Z");

        when(resultSet.getTimestamp("created_at"))
                .thenReturn(Timestamp.from(createdAt));
        when(resultSet.getLong("id")).thenReturn(42L);
        when(resultSet.getString("email")).thenReturn("user@example.com");
        when(resultSet.getString("password_hash")).thenReturn("hash");
        when(resultSet.getString("role")).thenReturn("ADMIN");
        when(resultSet.getBoolean("enabled")).thenReturn(true);

        when(jdbcTemplate.query(anyString(), any(RowMapper.class), eq(42L)))
                .thenAnswer(invocation -> {
                    RowMapper<AppUser> mapper = invocation.getArgument(1);
                    return List.of(mapper.mapRow(resultSet, 0));
                });

        AppUser user = repository.findById(42L).orElseThrow();

        assertEquals(42L, user.id());
        assertEquals("user@example.com", user.email());
        assertEquals("hash", user.passwordHash());
        assertEquals(UserRole.ADMIN, user.role());
        assertTrue(user.enabled());
        assertEquals(createdAt, user.createdAt());
    }

    @Test
    void shouldMapUserWithNullCreationTimestamp() throws Exception {
        when(resultSet.getTimestamp("created_at")).thenReturn(null);
        when(resultSet.getLong("id")).thenReturn(7L);
        when(resultSet.getString("email")).thenReturn("user@example.com");
        when(resultSet.getString("password_hash")).thenReturn("hash");
        when(resultSet.getString("role")).thenReturn("USER");
        when(resultSet.getBoolean("enabled")).thenReturn(false);

        when(jdbcTemplate.query(anyString(), any(RowMapper.class), eq(7L)))
                .thenAnswer(invocation -> {
                    RowMapper<AppUser> mapper = invocation.getArgument(1);
                    return List.of(mapper.mapRow(resultSet, 0));
                });

        AppUser user = repository.findById(7L).orElseThrow();

        assertNull(user.createdAt());
        assertEquals(UserRole.USER, user.role());
        assertFalse(user.enabled());
    }

    @Test
    void shouldRejectInvalidRoleFromDatabase() throws Exception {
        when(resultSet.getTimestamp("created_at")).thenReturn(null);
        when(resultSet.getLong("id")).thenReturn(7L);
        when(resultSet.getString("email")).thenReturn("user@example.com");
        when(resultSet.getString("password_hash")).thenReturn("hash");
        when(resultSet.getString("role")).thenReturn("INVALID");
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), eq(7L)))
                .thenAnswer(invocation -> {
                    RowMapper<AppUser> mapper = invocation.getArgument(1);
                    return List.of(mapper.mapRow(resultSet, 0));
                });

        assertThrows(IllegalArgumentException.class, () -> repository.findById(7L));
    }
}