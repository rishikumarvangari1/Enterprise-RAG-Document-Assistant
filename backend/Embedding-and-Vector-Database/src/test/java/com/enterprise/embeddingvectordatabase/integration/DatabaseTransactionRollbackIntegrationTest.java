package com.enterprise.embeddingvectordatabase.integration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Testcontainers
class DatabaseTransactionRollbackIntegrationTest {

    @Container
    static final PostgreSQLContainer postgres =
            new PostgreSQLContainer("pgvector/pgvector:pg17")
                    .withDatabaseName("transaction_rollback_test")
                    .withUsername("transaction_test_user")
                    .withPassword("transaction_test_password");

    private JdbcTemplate jdbcTemplate;
    private TransactionTemplate transactionTemplate;

    @BeforeEach
    void setUp() {
        DriverManagerDataSource dataSource = new DriverManagerDataSource();
        dataSource.setDriverClassName("org.postgresql.Driver");
        dataSource.setUrl(postgres.getJdbcUrl());
        dataSource.setUsername(postgres.getUsername());
        dataSource.setPassword(postgres.getPassword());

        jdbcTemplate = new JdbcTemplate(dataSource);

        transactionTemplate = new TransactionTemplate(
                new DataSourceTransactionManager(dataSource)
        );

        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS transaction_rollback_records (
                    id BIGSERIAL PRIMARY KEY,
                    record_key VARCHAR(120) NOT NULL UNIQUE
                )
                """);

        jdbcTemplate.update("DELETE FROM transaction_rollback_records");
    }

    @Test
    void shouldRollbackAllWritesWhenTransactionFails() {
        assertThrows(
                IllegalStateException.class,
                () -> transactionTemplate.executeWithoutResult(status -> {
                    jdbcTemplate.update(
                            "INSERT INTO transaction_rollback_records (record_key) VALUES (?)",
                            "first-record"
                    );

                    jdbcTemplate.update(
                            "INSERT INTO transaction_rollback_records (record_key) VALUES (?)",
                            "second-record"
                    );

                    throw new IllegalStateException(
                            "Deliberate failure to verify transaction rollback"
                    );
                })
        );

        Integer remainingRecords = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM transaction_rollback_records",
                Integer.class
        );

        assertEquals(
                0,
                remainingRecords,
                "All writes in the failed transaction must be rolled back"
        );
    }

    @Test
    void shouldCommitAllWritesWhenTransactionSucceeds() {
        transactionTemplate.executeWithoutResult(status -> {
            jdbcTemplate.update(
                    "INSERT INTO transaction_rollback_records (record_key) VALUES (?)",
                    "committed-first"
            );

            jdbcTemplate.update(
                    "INSERT INTO transaction_rollback_records (record_key) VALUES (?)",
                    "committed-second"
            );
        });

        Integer committedRecords = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM transaction_rollback_records",
                Integer.class
        );

        assertEquals(
                2,
                committedRecords,
                "All writes in a successful transaction must be committed"
        );
    }
}