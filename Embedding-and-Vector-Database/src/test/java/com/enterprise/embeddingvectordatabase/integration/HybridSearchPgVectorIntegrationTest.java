package com.enterprise.embeddingvectordatabase.integration;

import com.enterprise.embeddingvectordatabase.service.HybridSearchService;
import com.enterprise.embeddingvectordatabase.service.VectorStoreService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Testcontainers
class HybridSearchPgVectorIntegrationTest {

    private static final int DIMENSIONS = 768;

    @Container
    static final PostgreSQLContainer postgres =
            new PostgreSQLContainer("pgvector/pgvector:pg17")
                    .withDatabaseName("hybrid_pgvector_test")
                    .withUsername("test_user")
                    .withPassword("test_password");

    private JdbcTemplate jdbcTemplate;
    private VectorStoreService vectorStoreService;
    private HybridSearchService hybridSearchService;

    @BeforeEach
    void setUp() {

        DriverManagerDataSource dataSource =
                new DriverManagerDataSource();

        dataSource.setDriverClassName("org.postgresql.Driver");
        dataSource.setUrl(postgres.getJdbcUrl());
        dataSource.setUsername(postgres.getUsername());
        dataSource.setPassword(postgres.getPassword());

        jdbcTemplate = new JdbcTemplate(dataSource);

        EmbeddingModel embeddingModel =
                new DeterministicEmbeddingModel();

        PgVectorStore vectorStore = PgVectorStore.builder(
                        jdbcTemplate,
                        embeddingModel
                )
                .dimensions(DIMENSIONS)
                .distanceType(PgVectorStore.PgDistanceType.COSINE_DISTANCE)
                .indexType(PgVectorStore.PgIndexType.HNSW)
                .vectorTableName("vector_store")
                .initializeSchema(true)
                .build();

        vectorStore.afterPropertiesSet();

        jdbcTemplate.execute("DELETE FROM public.vector_store");

        vectorStoreService = new VectorStoreService(vectorStore);

        hybridSearchService = new HybridSearchService(
                jdbcTemplate,
                vectorStoreService
        );
    }

    @Test
    void shouldCombineRealPgVectorAndPostgresKeywordResults() {

        String matchingText =
                "Quartz protocol supports distributed document retrieval";

        String unrelatedText =
                "Cooking gardening and ordinary household activities";

        vectorStoreService.storeText(
                matchingText,
                Map.of("source", "hybrid-integration")
        );

        vectorStoreService.storeText(
                unrelatedText,
                Map.of("source", "unrelated")
        );

        List<Document> results = hybridSearchService.search(
                "quartz protocol",
                5,
                null,
                0.0
        );

        assertFalse(results.isEmpty());

        Document matchingDocument = results.stream()
                .filter(document -> matchingText.equals(document.getText()))
                .findFirst()
                .orElseThrow(() -> new AssertionError(
                        "Hybrid search did not return the matching document"
                ));

        Number semanticRank = (Number) matchingDocument.getMetadata()
                .get("semanticRank");

        Number keywordRank = (Number) matchingDocument.getMetadata()
                .get("keywordRank");

        Number hybridScore = (Number) matchingDocument.getMetadata()
                .get("hybridScore");

        assertTrue(
                semanticRank.intValue() > 0,
                "The document must be found by real PGVector semantic search"
        );

        assertTrue(
                keywordRank.intValue() > 0,
                "The document must be found by real PostgreSQL keyword search"
        );

        assertTrue(
                hybridScore.doubleValue() > 0,
                "The combined hybrid score must be positive"
        );

        assertEquals(
                "hybrid-integration",
                matchingDocument.getMetadata().get("source")
        );
    }

    @Test
    void shouldCombineBothSearchLegsWhileIsolatingCollections() {

        String alphaText =
                "Quartz protocol alpha collection distributed retrieval";

        String betaText =
                "Quartz protocol beta collection distributed retrieval";

        vectorStoreService.storeText(
                alphaText,
                Map.of("source", "alpha"),
                101L
        );

        vectorStoreService.storeText(
                betaText,
                Map.of("source", "beta"),
                202L
        );

        List<Document> results = hybridSearchService.search(
                "quartz protocol",
                5,
                101L,
                0.0
        );

        assertFalse(results.isEmpty());

        Document alphaDocument = results.stream()
                .filter(document -> alphaText.equals(document.getText()))
                .findFirst()
                .orElseThrow(() -> new AssertionError(
                        "Collection 101 document was not returned"
                ));

        assertTrue(
                results.stream().noneMatch(
                        document -> betaText.equals(document.getText())
                ),
                "Collection 101 search must not return Collection 202 documents"
        );

        Number semanticRank = (Number) alphaDocument.getMetadata()
                .get("semanticRank");

        Number keywordRank = (Number) alphaDocument.getMetadata()
                .get("keywordRank");

        assertTrue(
                semanticRank.intValue() > 0,
                "Collection-filtered semantic retrieval must find Alpha"
        );

        assertTrue(
                keywordRank.intValue() > 0,
                "Collection-filtered keyword retrieval must find Alpha"
        );

        assertEquals(
                "alpha",
                alphaDocument.getMetadata().get("source")
        );
    }

    static class DeterministicEmbeddingModel implements EmbeddingModel {

        @Override
        public EmbeddingResponse call(EmbeddingRequest request) {

            List<Embedding> embeddings = new ArrayList<>();
            int index = 0;

            for (String text : request.getInstructions()) {
                embeddings.add(
                        new Embedding(generateVector(text), index++)
                );
            }

            return new EmbeddingResponse(embeddings);
        }

        @Override
        public float[] embed(Document document) {
            return generateVector(document.getText());
        }

        @Override
        public int dimensions() {
            return DIMENSIONS;
        }

        private float[] generateVector(String text) {

            float[] vector = new float[DIMENSIONS];

            String[] words = text
                    .toLowerCase()
                    .replaceAll("[^a-z0-9 ]", "")
                    .split("\\s+");

            for (String word : words) {
                if (!word.isBlank()) {
                    int position = Math.floorMod(
                            word.hashCode(),
                            DIMENSIONS
                    );

                    vector[position] += 1.0f;
                }
            }

            return vector;
        }
    }
}