package com.enterprise.embeddingvectordatabase.integration;

import com.enterprise.embeddingvectordatabase.monitoring.VectorIndexPerformanceResponse;
import com.enterprise.embeddingvectordatabase.monitoring.VectorIntegrityResponse;
import com.enterprise.embeddingvectordatabase.service.VectorIndexPerformanceService;
import com.enterprise.embeddingvectordatabase.service.VectorIntegrityService;
import com.enterprise.embeddingvectordatabase.service.VectorStoreService;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

@Testcontainers
class PgVectorEmbeddingIntegrationTest {

    @Container
    static final PostgreSQLContainer postgres =
            new PostgreSQLContainer("pgvector/pgvector:pg17")
                    .withDatabaseName("vector_integration_test")
                    .withUsername("test_user")
                    .withPassword("test_password");

    @Test
    void shouldVerifyPgVectorHnswSimilarityCollectionIsolationIntegrityAndPagination() {
        DriverManagerDataSource dataSource = new DriverManagerDataSource(
                postgres.getJdbcUrl(),
                postgres.getUsername(),
                postgres.getPassword());
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);

        jdbc.execute("CREATE EXTENSION IF NOT EXISTS vector");
        jdbc.execute("""
                CREATE TABLE public.vector_store (
                    id UUID PRIMARY KEY,
                    content TEXT,
                    metadata JSON,
                    embedding vector(3)
                )
                """);
        jdbc.execute("""
                CREATE INDEX idx_vector_store_hnsw_cosine
                ON public.vector_store
                USING hnsw (embedding vector_cosine_ops)
                WITH (m = 16, ef_construction = 64)
                """);

        UUID id1 = UUID.randomUUID();
        UUID id2 = UUID.randomUUID();
        UUID id3 = UUID.randomUUID();

        jdbc.update(
                "INSERT INTO public.vector_store (id, content, metadata, embedding) VALUES (?::uuid, ?, ?::json, ?::vector)",
                id1.toString(), "Spring Boot vector search", "{\"collection_id\": 1, \"source\": \"spring.md\"}", "[1,0,0]");
        jdbc.update(
                "INSERT INTO public.vector_store (id, content, metadata, embedding) VALUES (?::uuid, ?, ?::json, ?::vector)",
                id2.toString(), "PostgreSQL HNSW indexing", "{\"collection_id\": 1, \"source\": \"pg.md\"}", "[0.8,0.6,0]");
        jdbc.update(
                "INSERT INTO public.vector_store (id, content, metadata, embedding) VALUES (?::uuid, ?, ?::json, ?::vector)",
                id3.toString(), "Isolated collection doc", "{\"collection_id\": 2, \"source\": \"other.md\"}", "[0.99,0.01,0]");

        // 1. Cosine distance ordering within collection 1 (collection isolation!)
        List<String> cosineTop = jdbc.queryForList("""
                SELECT content FROM public.vector_store
                WHERE json_typeof(metadata -> 'collection_id') = 'number'
                  AND metadata ->> 'collection_id' = '1'
                ORDER BY embedding <=> '[1,0,0]'::vector
                LIMIT 2
                """, String.class);
        assertEquals(List.of("Spring Boot vector search", "PostgreSQL HNSW indexing"), cosineTop);

        // 2. Euclidean (L2) distance (<->)
        String l2Closest = jdbc.queryForObject("""
                SELECT content FROM public.vector_store
                ORDER BY embedding <-> '[0.79,0.61,0]'::vector
                LIMIT 1
                """, String.class);
        assertEquals("PostgreSQL HNSW indexing", l2Closest);

        // 3. Inner product (<#>)
        String innerProductTop = jdbc.queryForObject("""
                SELECT content FROM public.vector_store
                ORDER BY embedding <#> '[1,0,0]'::vector
                LIMIT 1
                """, String.class);
        assertEquals("Spring Boot vector search", innerProductTop);

        // 4. VectorStoreService JDBC helpers: existsById, countVectors, listVectors
        VectorStoreService vectorStoreService = new VectorStoreService(mock(VectorStore.class));
        vectorStoreService.setJdbcTemplate(jdbc);

        assertTrue(vectorStoreService.existsById(id1.toString()));
        assertFalse(vectorStoreService.existsById(UUID.randomUUID().toString()));
        assertEquals(3L, vectorStoreService.countVectors(null));
        assertEquals(2L, vectorStoreService.countVectors(1L));
        assertEquals(1L, vectorStoreService.countVectors(2L));

        List<Document> page0 = vectorStoreService.listVectors(0, 2, null);
        List<Document> page1 = vectorStoreService.listVectors(1, 2, null);
        assertEquals(2, page0.size());
        assertEquals(1, page1.size());

        List<Document> col1Page = vectorStoreService.listVectors(0, 10, 1L);
        assertEquals(2, col1Page.size());
        assertTrue(col1Page.stream().allMatch(d -> Integer.valueOf(1).equals(d.getMetadata().get("collection_id"))));

        // 5. Real update & delete check
        jdbc.update("UPDATE public.vector_store SET content = ? WHERE id = ?::uuid",
                "Updated Spring vector", id1.toString());
        assertEquals("Updated Spring vector",
                jdbc.queryForObject("SELECT content FROM public.vector_store WHERE id = ?::uuid",
                        String.class, id1.toString()));

        // 6. VectorIntegrityService against real pgvector
        VectorIntegrityService integrityService = new VectorIntegrityService(jdbc, 3);
        VectorIntegrityResponse integrity = integrityService.validateIntegrity();
        assertEquals("HEALTHY", integrity.status());
        assertEquals(3L, integrity.totalVectors());
        assertEquals(0L, integrity.dimensionMismatches());
        assertEquals(0L, integrity.nullEmbeddings());
        assertEquals(0L, integrity.zeroMagnitudeVectors());

        // 7. VectorIndexPerformanceService reports real HNSW index
        VectorIndexPerformanceService indexService = new VectorIndexPerformanceService(jdbc);
        VectorIndexPerformanceResponse indexPerf = indexService.getIndexPerformance();
        assertEquals("UP", indexPerf.status());
        assertTrue(indexPerf.indexes().stream()
                .anyMatch(idx -> "hnsw".equalsIgnoreCase(idx.indexType())));

        // 8. Delete verification
        jdbc.update("DELETE FROM public.vector_store WHERE id = ?::uuid", id3.toString());
        assertFalse(vectorStoreService.existsById(id3.toString()));
        assertEquals(2L, vectorStoreService.countVectors(null));
    }
}
