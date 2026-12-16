package com.enterprise.embeddingvectordatabase.integration;

import com.enterprise.embeddingvectordatabase.service.VectorStoreService;
import io.micrometer.observation.ObservationRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.ollama.OllamaEmbeddingModel;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.ai.ollama.api.OllamaEmbeddingOptions;
import org.springframework.ai.ollama.management.ModelManagementOptions;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
class RealOllamaPgVectorIntegrationTest {

    private static final int DIMENSIONS = 768;
    private static final String MODEL = "nomic-embed-text:latest";

    @Container
    static final PostgreSQLContainer postgres =
            new PostgreSQLContainer("pgvector/pgvector:pg17")
                    .withDatabaseName("real_ollama_test")
                    .withUsername("test_user")
                    .withPassword("test_password");

    @Test
    void shouldGenerateRealOllamaEmbeddingsAndStoreAndRetrieveUsingPgVector() {

        // Connect only to the disposable PostgreSQL Testcontainer.
        DriverManagerDataSource dataSource = new DriverManagerDataSource();
        dataSource.setDriverClassName("org.postgresql.Driver");
        dataSource.setUrl(postgres.getJdbcUrl());
        dataSource.setUsername(postgres.getUsername());
        dataSource.setPassword(postgres.getPassword());

        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);

        // Connect directly to the user's local Ollama server.
        OllamaApi ollamaApi = OllamaApi.builder()
                .baseUrl("http://localhost:11434")
                .build();

        OllamaEmbeddingOptions options = OllamaEmbeddingOptions.builder()
                .model(MODEL)
                .dimensions(DIMENSIONS)
                .build();

        OllamaEmbeddingModel embeddingModel = OllamaEmbeddingModel.builder()
                .ollamaApi(ollamaApi)
                .options(options)
                .observationRegistry(ObservationRegistry.create())
                .modelManagementOptions(ModelManagementOptions.defaults())
                .build();

        // Verify that Spring AI can obtain a real embedding from Ollama.
        float[] embedding = embeddingModel.embed(
                "Enterprise RAG document assistant real embedding test"
        );

        assertNotNull(embedding, "Ollama embedding must not be null");
        assertEquals(DIMENSIONS, embedding.length);
        assertTrue(
                java.util.Arrays.stream(toDoubleArray(embedding))
                        .allMatch(Double::isFinite),
                "Embedding must contain only finite values"
        );

        double magnitude = 0.0;
        for (float value : embedding) {
            magnitude += value * value;
        }

        assertTrue(magnitude > 0.0, "Embedding must not be a zero vector");

        // Build the actual Spring AI PGVectorStore.
        PgVectorStore vectorStore = PgVectorStore.builder(
                        jdbcTemplate,
                        embeddingModel
                )
                .dimensions(DIMENSIONS)
                .distanceType(PgVectorStore.PgDistanceType.COSINE_DISTANCE)
                .indexType(PgVectorStore.PgIndexType.HNSW)
                .vectorTableName("test_real_ollama_vector_store")
                .initializeSchema(true)
                .build();

        vectorStore.afterPropertiesSet();

        VectorStoreService service = new VectorStoreService(vectorStore);

        String javaText =
                "Java is a programming language commonly used to build enterprise applications.";

        String pythonText =
                "Python is a programming language commonly used for data science and automation.";

        // Store documents. PGVectorStore obtains their embeddings from real Ollama.
        service.storeText(javaText, Map.of("source", "real-ollama-java"));
        service.storeText(pythonText, Map.of("source", "real-ollama-python"));

        // Search through PGVectorStore using a real Ollama query embedding.
        List<Document> results = service.searchSimilarText(
                "Java enterprise application development",
                2
        );

        assertFalse(results.isEmpty(), "PGVector should retrieve stored documents");

        assertTrue(
                results.stream().anyMatch(
                        document -> javaText.equals(document.getText())
                ),
                "The Java document should be present in the search results"
        );

        // Verify persisted vectors and their dimensions in PostgreSQL.
        Map<String, Object> integrity = jdbcTemplate.queryForMap(
                """
                SELECT
                    COUNT(*) AS total_vectors,
                    COUNT(*) FILTER (WHERE embedding IS NULL) AS null_embeddings,
                    COUNT(*) FILTER (
                        WHERE embedding IS NOT NULL
                        AND vector_dims(embedding) <> ?
                    ) AS dimension_mismatches,
                    COUNT(*) FILTER (
                        WHERE embedding IS NOT NULL
                        AND vector_norm(embedding) <= 1e-12
                    ) AS zero_magnitude_vectors
                FROM test_real_ollama_vector_store
                """,
                DIMENSIONS
        );

        assertEquals(2L, ((Number) integrity.get("total_vectors")).longValue());
        assertEquals(0L, ((Number) integrity.get("null_embeddings")).longValue());
        assertEquals(0L, ((Number) integrity.get("dimension_mismatches")).longValue());
        assertEquals(0L, ((Number) integrity.get("zero_magnitude_vectors")).longValue());
    }

    private static double[] toDoubleArray(float[] values) {
        double[] result = new double[values.length];

        for (int i = 0; i < values.length; i++) {
            result[i] = values[i];
        }

        return result;
    }
}
