
package com.enterprise.embeddingvectordatabase.integration;

import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Testcontainers
class PgVectorContainerTest {

    @Container
    static final PostgreSQLContainer postgres =
            new PostgreSQLContainer("pgvector/pgvector:pg17")
                    .withDatabaseName("vector_test")
                    .withUsername("test_user")
                    .withPassword("test_password");

    @Test
    void shouldStoreAndRetrieveSimilarVectors() throws Exception {

        try (Connection connection = DriverManager.getConnection(
                postgres.getJdbcUrl(),
                postgres.getUsername(),
                postgres.getPassword())) {

            try (Statement statement = connection.createStatement()) {

                statement.execute("CREATE EXTENSION IF NOT EXISTS vector");

                statement.execute("""
                    CREATE TABLE test_vectors (
                        id SERIAL PRIMARY KEY,
                        content TEXT,
                        embedding vector(3)
                    )
                    """);
            }

            try (PreparedStatement insert = connection.prepareStatement(
                    "INSERT INTO test_vectors (content, embedding) VALUES (?, ?::vector)")) {

                insert.setString(1, "Java programming");
                insert.setString(2, "[1,0,0]");
                insert.executeUpdate();

                insert.setString(1, "Python programming");
                insert.setString(2, "[0,1,0]");
                insert.executeUpdate();
            }

            try (PreparedStatement search = connection.prepareStatement("""
                    SELECT content
                    FROM test_vectors
                    ORDER BY embedding <=> ?::vector
                    LIMIT 1
                    """)) {

                search.setString(1, "[0.9,0.1,0]");

                try (ResultSet result = search.executeQuery()) {
                    assertTrue(result.next());
                    assertEquals("Java programming", result.getString("content"));
                }
            }
        }
    }
}
