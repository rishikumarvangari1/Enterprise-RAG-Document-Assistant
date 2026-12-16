package com.enterprise.embeddingvectordatabase.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class PasswordResetTokenRepository {

    private final JdbcTemplate jdbcTemplate;

    public PasswordResetTokenRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public boolean hasRecentRequest(Long userId) {
        Integer count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM password_reset_tokens
                WHERE user_id = ?
                  AND created_at > CURRENT_TIMESTAMP - INTERVAL '60 seconds'
                """,
                Integer.class,
                userId
        );

        return count != null && count > 0;
    }

    public void invalidateOutstandingTokens(Long userId) {
        jdbcTemplate.update(
                """
                UPDATE password_reset_tokens
                SET used_at = CURRENT_TIMESTAMP
                WHERE user_id = ? AND used_at IS NULL
                """,
                userId
        );
    }

    public void create(Long userId, String tokenHash) {
        jdbcTemplate.update(
                """
                INSERT INTO password_reset_tokens
                    (user_id, token_hash, expires_at)
                VALUES (?, ?, CURRENT_TIMESTAMP + INTERVAL '15 minutes')
                """,
                userId,
                tokenHash
        );
    }

    public Optional<ResetToken> findValidForUpdate(String tokenHash) {
        List<ResetToken> results = jdbcTemplate.query(
                """
                SELECT id, user_id
                FROM password_reset_tokens
                WHERE token_hash = ?
                  AND used_at IS NULL
                  AND expires_at > CURRENT_TIMESTAMP
                FOR UPDATE
                """,
                (rs, rowNum) -> new ResetToken(
                        rs.getLong("id"),
                        rs.getLong("user_id")
                ),
                tokenHash
        );

        return results.stream().findFirst();
    }

    public void markUsed(Long tokenId) {
        jdbcTemplate.update(
                """
                UPDATE password_reset_tokens
                SET used_at = CURRENT_TIMESTAMP
                WHERE id = ? AND used_at IS NULL
                """,
                tokenId
        );
    }

    public void invalidateOtherTokens(Long userId, Long currentTokenId) {
        jdbcTemplate.update(
                """
                UPDATE password_reset_tokens
                SET used_at = CURRENT_TIMESTAMP
                WHERE user_id = ?
                  AND id <> ?
                  AND used_at IS NULL
                """,
                userId,
                currentTokenId
        );
    }

    public record ResetToken(Long id, Long userId) {}
}