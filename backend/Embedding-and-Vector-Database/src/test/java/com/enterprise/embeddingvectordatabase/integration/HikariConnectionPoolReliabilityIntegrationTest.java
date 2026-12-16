package com.enterprise.embeddingvectordatabase.integration;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLTransientConnectionException;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Testcontainers
class HikariConnectionPoolReliabilityIntegrationTest {

    @Container
    static final PostgreSQLContainer postgres =
            new PostgreSQLContainer("pgvector/pgvector:pg17")
                    .withDatabaseName("hikari_reliability_test")
                    .withUsername("hikari_test_user")
                    .withPassword("hikari_test_password");

    @Test
    void shouldTimeoutWhenPoolIsExhaustedAndRecoverAfterConnectionRelease()
            throws Exception {

        HikariConfig config = new HikariConfig();
        config.setPoolName("HikariReliabilityTestPool");
        config.setJdbcUrl(postgres.getJdbcUrl());
        config.setUsername(postgres.getUsername());
        config.setPassword(postgres.getPassword());
        config.setDriverClassName("org.postgresql.Driver");
        config.setMaximumPoolSize(1);
        config.setMinimumIdle(1);
        config.setConnectionTimeout(500);
        config.setValidationTimeout(250);
        config.setInitializationFailTimeout(5000);

        try (HikariDataSource dataSource = new HikariDataSource(config)) {

            try (Connection heldConnection = dataSource.getConnection()) {

                SQLException exception = assertThrows(
                        SQLException.class,
                        () -> dataSource.getConnection(),
                        "A second connection must not bypass the one-connection pool limit."
                );

                assertInstanceOf(
                        SQLTransientConnectionException.class,
                        exception,
                        "Pool exhaustion should produce a transient connection exception."
                );
            }

            try (Connection recoveredConnection = dataSource.getConnection();
                 Statement statement = recoveredConnection.createStatement();
                 ResultSet result = statement.executeQuery("SELECT 1")) {

                result.next();
                assertEquals(1, result.getInt(1));
            }
        }
    }

    @Test
    void shouldRecoverAfterPostgresBackendIsTerminated() throws Exception {

        HikariConfig config = new HikariConfig();
        config.setPoolName("HikariPostgresRecoveryTestPool");
        config.setJdbcUrl(postgres.getJdbcUrl());
        config.setUsername(postgres.getUsername());
        config.setPassword(postgres.getPassword());
        config.setDriverClassName("org.postgresql.Driver");
        config.setMaximumPoolSize(1);
        config.setMinimumIdle(0);
        config.setConnectionTimeout(5000);
        config.setValidationTimeout(1000);
        config.setInitializationFailTimeout(5000);

        try (HikariDataSource dataSource = new HikariDataSource(config)) {

            int backendPid;

            try (Connection pooledConnection = dataSource.getConnection();
                 Statement statement = pooledConnection.createStatement();
                 ResultSet result = statement.executeQuery("SELECT pg_backend_pid()")) {

                result.next();
                backendPid = result.getInt(1);

                try (Connection adminConnection = java.sql.DriverManager.getConnection(
                        postgres.getJdbcUrl(),
                        postgres.getUsername(),
                        postgres.getPassword());
                     java.sql.PreparedStatement terminate =
                             adminConnection.prepareStatement(
                                     "SELECT pg_terminate_backend(?)")) {

                    terminate.setInt(1, backendPid);

                    try (ResultSet terminated = terminate.executeQuery()) {
                        terminated.next();
                        assertEquals(true, terminated.getBoolean(1),
                                "PostgreSQL should terminate the pooled backend.");
                    }
                }

                assertThrows(SQLException.class, () -> {
                    try (Statement brokenStatement =
                                 pooledConnection.createStatement()) {
                        brokenStatement.executeQuery("SELECT 1");
                    }
                }, "A query on the terminated backend should fail.");
            }

            try (Connection recoveredConnection = dataSource.getConnection();
                 Statement statement = recoveredConnection.createStatement();
                 ResultSet result = statement.executeQuery("SELECT 1")) {

                result.next();
                assertEquals(1, result.getInt(1),
                        "HikariCP should establish a replacement PostgreSQL connection.");
            }
        }
    }}
