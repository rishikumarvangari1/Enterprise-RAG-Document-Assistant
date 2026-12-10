package com.enterprise.embeddingvectordatabase.integration;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Testcontainers
class AppUsersFlywayMigrationTest {

    @Container
    static final PostgreSQLContainer postgres =
            new PostgreSQLContainer("postgres:17")
                    .withDatabaseName("auth_migration_test")
                    .withUsername("test_user")
                    .withPassword("test_password");

    @Test
    void shouldCreateAppUsersTableUsingFlyway() throws Exception {

        Flyway flyway = Flyway.configure()
                .dataSource(
                        postgres.getJdbcUrl(),
                        postgres.getUsername(),
                        postgres.getPassword()
                )
                .locations("filesystem:src/main/resources/db/migration")
                .load();

        flyway.migrate();

        assertEquals(
                2,
                flyway.info().applied().length,
                "Both V1 and V2 migrations should be applied"
        );

        try (Connection connection = DriverManager.getConnection(
                postgres.getJdbcUrl(),
                postgres.getUsername(),
                postgres.getPassword()
        )) {
            try (Statement statement = connection.createStatement()) {

                try (ResultSet result = statement.executeQuery("""
                        SELECT COUNT(*)
                        FROM information_schema.tables
                        WHERE table_schema = 'public'
                          AND table_name = 'app_users'
                        """)) {

                    assertTrue(result.next());
                    assertEquals(1, result.getInt(1));
                }

                try (ResultSet result = statement.executeQuery("""
                        SELECT COUNT(*)
                        FROM information_schema.tables
                        WHERE table_schema = 'public'
                          AND table_name = 'password_reset_tokens'
                        """)) {

                    assertTrue(result.next());
                    assertEquals(1, result.getInt(1));
                }

                statement.executeUpdate("""
                        INSERT INTO public.app_users
                            (email, password_hash)
                        VALUES
                            ('migration-test@example.com', 'test-hash')
                        """);

                try (ResultSet result = statement.executeQuery("""
                        SELECT role, enabled
                        FROM public.app_users
                        WHERE email = 'migration-test@example.com'
                        """)) {

                    assertTrue(result.next());
                    assertEquals("USER", result.getString("role"));
                    assertTrue(result.getBoolean("enabled"));
                }

                try (ResultSet result = statement.executeQuery("""
                        SELECT COUNT(*)
                        FROM information_schema.columns
                        WHERE table_schema = 'public'
                          AND table_name = 'app_users'
                        """)) {

                    assertTrue(result.next());
                    assertEquals(6, result.getInt(1));
                }
            }
        }
    }
}