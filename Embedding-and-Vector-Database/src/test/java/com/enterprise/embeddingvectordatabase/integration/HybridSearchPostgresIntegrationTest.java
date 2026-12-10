package com.enterprise.embeddingvectordatabase.integration;

import com.enterprise.embeddingvectordatabase.service.HybridSearchService;
import com.enterprise.embeddingvectordatabase.service.VectorStoreService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@Testcontainers
class HybridSearchPostgresIntegrationTest {

    @Container
    static final PostgreSQLContainer postgres =
            new PostgreSQLContainer("pgvector/pgvector:pg17")
                    .withDatabaseName("hybrid_search_test")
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

        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS public.vector_store (
                    id UUID PRIMARY KEY,
                    content TEXT NOT NULL,
                    metadata JSON NOT NULL
                )
                """);

        jdbcTemplate.execute("DELETE FROM public.vector_store");

        vectorStoreService = mock(VectorStoreService.class);

        hybridSearchService = new HybridSearchService(
                jdbcTemplate,
                vectorStoreService
        );
    }

    @Test
    void shouldExecuteRealPostgresFullTextKeywordSearch() {

        String matchingText =
                "Quartz protocol supports distributed document retrieval";

        insertDocument(
                UUID.randomUUID(),
                matchingText,
                "{\"source\":\"postgres-integration\",\"page\":1}"
        );

        insertDocument(
                UUID.randomUUID(),
                "Unrelated content about cooking and gardening",
                "{\"source\":\"unrelated\"}"
        );

        when(vectorStoreService.searchSimilarText(
                "quartz protocol", 10, 0.0))
                .thenReturn(List.of());

        List<Document> results = hybridSearchService.search(
                "quartz protocol",
                5,
                null,
                0.0
        );

        assertFalse(results.isEmpty());

        assertEquals(matchingText, results.get(0).getText());

        assertEquals(
                "postgres-integration",
                results.get(0).getMetadata().get("source")
        );

        assertEquals(
                1,
                results.get(0).getMetadata().get("page")
        );

        assertTrue(
                results.get(0).getMetadata().containsKey("hybridScore")
        );
    }

    @Test
    void shouldIsolatePostgresKeywordResultsByCollection() {

        String alphaText =
                "Quartz protocol alpha collection document";

        String betaText =
                "Quartz protocol beta collection document";

        insertDocument(
                UUID.randomUUID(),
                alphaText,
                "{\"source\":\"alpha\",\"collection_id\":101}"
        );

        insertDocument(
                UUID.randomUUID(),
                betaText,
                "{\"source\":\"beta\",\"collection_id\":202}"
        );

        when(vectorStoreService.searchSimilarText(
                "quartz protocol", 10, 101L, 0.0))
                .thenReturn(List.of());

        List<Document> results = hybridSearchService.search(
                "quartz protocol",
                5,
                101L,
                0.0
        );

        assertFalse(results.isEmpty());

        assertTrue(
                results.stream().anyMatch(
                        document -> alphaText.equals(document.getText())
                )
        );

        assertFalse(
                results.stream().anyMatch(
                        document -> betaText.equals(document.getText())
                ),
                "Collection 101 must not return Collection 202 documents"
        );

        assertTrue(
                results.stream().allMatch(
                        document -> "alpha".equals(
                                document.getMetadata().get("source")
                        )
                )
        );
    }

    private void insertDocument(
            UUID id,
            String content,
            String metadataJson) {

        jdbcTemplate.update(
                """
                INSERT INTO public.vector_store (id, content, metadata)
                VALUES (?::uuid, ?, ?::json)
                """,
                id.toString(),
                content,
                metadataJson
        );
    }
}