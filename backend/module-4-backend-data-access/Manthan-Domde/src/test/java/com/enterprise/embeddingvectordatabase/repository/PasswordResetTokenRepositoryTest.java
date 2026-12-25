package com.enterprise.embeddingvectordatabase.repository;

import com.enterprise.embeddingvectordatabase.repository.PasswordResetTokenRepository.ResetToken;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.sql.ResultSet;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PasswordResetTokenRepositoryTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Mock
    private ResultSet resultSet;

    private PasswordResetTokenRepository repository;

    @BeforeEach
    void setUp() {
        repository = new PasswordResetTokenRepository(jdbcTemplate);
    }

    @Test
    void shouldReturnTrueWhenRecentRequestExists() {
        when(jdbcTemplate.queryForObject(
                anyString(), eq(Integer.class), eq(42L)))
                .thenReturn(1);

        assertTrue(repository.hasRecentRequest(42L));
    }

    @Test
    void shouldReturnFalseWhenNoRecentRequestExists() {
        when(jdbcTemplate.queryForObject(
                anyString(), eq(Integer.class), eq(42L)))
                .thenReturn(0);

        assertFalse(repository.hasRecentRequest(42L));
    }

    @Test
    void shouldReturnFalseWhenRecentRequestCountIsNull() {
        when(jdbcTemplate.queryForObject(
                anyString(), eq(Integer.class), eq(42L)))
                .thenReturn(null);

        assertFalse(repository.hasRecentRequest(42L));
    }

    @Test
    void shouldInvalidateOutstandingTokens() {
        when(jdbcTemplate.update(anyString(), eq(42L))).thenReturn(2);

        repository.invalidateOutstandingTokens(42L);

        verify(jdbcTemplate).update(anyString(), eq(42L));
    }

    @Test
    void shouldCreatePasswordResetToken() {
        when(jdbcTemplate.update(
                anyString(), eq(42L), eq("hashed-token")))
                .thenReturn(1);

        repository.create(42L, "hashed-token");

        verify(jdbcTemplate).update(
                contains("INSERT INTO password_reset_tokens"),
                eq(42L),
                eq("hashed-token")
        );
    }

    @Test
    void shouldFindValidTokenAndMapDatabaseColumns() throws Exception {
        when(resultSet.getLong("id")).thenReturn(100L);
        when(resultSet.getLong("user_id")).thenReturn(42L);

        doAnswer(invocation -> {
            RowMapper<ResetToken> mapper = invocation.getArgument(1);
            return List.of(mapper.mapRow(resultSet, 0));
        }).when(jdbcTemplate).query(
                anyString(),
                ArgumentMatchers.<RowMapper<ResetToken>>any(),
                eq("valid-hash")
        );

        Optional<ResetToken> result =
                repository.findValidForUpdate("valid-hash");

        assertTrue(result.isPresent());
        assertEquals(100L, result.get().id());
        assertEquals(42L, result.get().userId());

        verify(resultSet).getLong("id");
        verify(resultSet).getLong("user_id");
    }

    @Test
    void shouldReturnEmptyWhenNoValidTokenExists() {
        when(jdbcTemplate.query(
                anyString(),
                ArgumentMatchers.<RowMapper<ResetToken>>any(),
                eq("missing-hash")
        )).thenReturn(List.of());

        assertTrue(repository.findValidForUpdate("missing-hash").isEmpty());
    }

    @Test
    void shouldMarkTokenAsUsed() {
        when(jdbcTemplate.update(anyString(), eq(100L))).thenReturn(1);

        repository.markUsed(100L);

        verify(jdbcTemplate).update(
                contains("WHERE id = ?"),
                eq(100L)
        );
    }

    @Test
    void shouldInvalidateOtherTokens() {
        when(jdbcTemplate.update(
                anyString(), eq(42L), eq(100L)))
                .thenReturn(3);

        repository.invalidateOtherTokens(42L, 100L);

        verify(jdbcTemplate).update(
                contains("id <> ?"),
                eq(42L),
                eq(100L)
        );
    }

    @Test
    void shouldCreateResetTokenRecord() {
        ResetToken token = new ResetToken(100L, 42L);

        assertEquals(100L, token.id());
        assertEquals(42L, token.userId());
    }
}