package com.enterprise.embeddingvectordatabase.auth;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Repository
public class UserRepository {

    private static final String SELECT_COLUMNS = """
            id, email, password_hash, role, enabled, created_at
            """;

    private final JdbcTemplate jdbcTemplate;

    private final RowMapper<AppUser> rowMapper = (rs, rowNum) -> {
        Timestamp timestamp = rs.getTimestamp("created_at");

        return new AppUser(
                rs.getLong("id"),
                rs.getString("email"),
                rs.getString("password_hash"),
                UserRole.valueOf(rs.getString("role")),
                rs.getBoolean("enabled"),
                timestamp != null ? timestamp.toInstant() : null
        );
    };

    public UserRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<AppUser> findByEmail(String email) {
        String normalizedEmail = normalizeEmail(email);

        List<AppUser> results = jdbcTemplate.query(
                """
                SELECT %s
                FROM app_users
                WHERE email = ?
                """.formatted(SELECT_COLUMNS),
                rowMapper,
                normalizedEmail
        );

        return results.stream().findFirst();
    }

    public Optional<AppUser> findById(Long id) {
        if (id == null || id <= 0) {
            return Optional.empty();
        }

        List<AppUser> results = jdbcTemplate.query(
                """
                SELECT %s
                FROM app_users
                WHERE id = ?
                """.formatted(SELECT_COLUMNS),
                rowMapper,
                id
        );

        return results.stream().findFirst();
    }

    public boolean existsByEmail(String email) {
        String normalizedEmail = normalizeEmail(email);

        Boolean exists = jdbcTemplate.queryForObject(
                """
                SELECT EXISTS (
                    SELECT 1
                    FROM app_users
                    WHERE email = ?
                )
                """,
                Boolean.class,
                normalizedEmail
        );

        return Boolean.TRUE.equals(exists);
    }

    public AppUser insert(
            String email,
            String passwordHash,
            UserRole role
    ) {
        String normalizedEmail = normalizeEmail(email);

        if (passwordHash == null || passwordHash.isBlank()) {
            throw new IllegalArgumentException("Password hash is required.");
        }

        if (role == null) {
            throw new IllegalArgumentException("User role is required.");
        }

        return jdbcTemplate.queryForObject(
                """
                INSERT INTO app_users (
                    email,
                    password_hash,
                    role,
                    enabled
                )
                VALUES (?, ?, ?, TRUE)
                RETURNING id, email, password_hash, role, enabled, created_at
                """,
                rowMapper,
                normalizedEmail,
                passwordHash,
                role.name()
        );
    }

    private String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Email is required.");
        }

        return email.trim().toLowerCase(Locale.ROOT);
    }
}