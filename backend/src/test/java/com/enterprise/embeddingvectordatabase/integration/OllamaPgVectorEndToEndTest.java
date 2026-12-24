package com.enterprise.embeddingvectordatabase.integration;

import com.enterprise.embeddingvectordatabase.monitoring.VectorIntegrityResponse;
import com.enterprise.embeddingvectordatabase.service.VectorIndexManagementService;
import com.enterprise.embeddingvectordatabase.service.VectorIntegrityService;
import com.enterprise.embeddingvectordatabase.service.VectorMigrationService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
class OllamaPgVectorEndToEndTest {

    private static final String OLLAMA_BASE_URL = "http://localhost:11434";
    private static final String MODEL = "nomic-embed-text:latest";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Container
    static final PostgreSQLContainer postgres =
            new PostgreSQLContainer("pgvector/pgvector:pg17")
                    .withDatabaseName("ollama_e2e_test")
                    .withUsername("test_user")
                    .withPassword("test_password");

    @Test
    void shouldEmbedWithLocalOllamaStoreInPgVectorAndVerifySearchAndIntegrity() throws Exception {
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2))
                .build();

        boolean ollamaReachable = isOllamaReachable(client);
        Assumptions.assumeTrue(ollamaReachable,
                "Skipping live Ollama E2E test: Ollama HTTP server is not reachable at " + OLLAMA_BASE_URL);

        float[] javaVec = fetchOllamaEmbedding(client, "Java Spring Boot microservice backend development");
        float[] sqlVec = fetchOllamaEmbedding(client, "PostgreSQL relational database SQL indexing");
        float[] queryVec = fetchOllamaEmbedding(client, "How do I build a Java Spring API?");

        assertEquals(768, javaVec.length);
        assertEquals(768, sqlVec.length);
        assertEquals(768, queryVec.length);

        DriverManagerDataSource ds = new DriverManagerDataSource(
                postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        JdbcTemplate jdbc = new JdbcTemplate(ds);

        jdbc.execute("CREATE EXTENSION IF NOT EXISTS vector");
        jdbc.execute("""
                CREATE TABLE public.vector_store (
                    id UUID PRIMARY KEY,
                    content TEXT,
                    metadata JSON,
                    embedding vector(768)
                )
                """);

        VectorIndexManagementService indexMgmt = new VectorIndexManagementService(jdbc);
        indexMgmt.ensureHnswIndex("idx_e2e_hnsw_cos", VectorIndexManagementService.DistanceMetric.COSINE, 16, 64);

        jdbc.update(
                "INSERT INTO public.vector_store (id, content, metadata, embedding) VALUES (?::uuid, ?, ?::json, ?::vector)",
                UUID.randomUUID().toString(), "Java Spring doc", "{\"collection_id\": 1}", toVectorLiteral(javaVec));
        jdbc.update(
                "INSERT INTO public.vector_store (id, content, metadata, embedding) VALUES (?::uuid, ?, ?::json, ?::vector)",
                UUID.randomUUID().toString(), "PostgreSQL SQL doc", "{\"collection_id\": 2}", toVectorLiteral(sqlVec));

        String qLiteral = toVectorLiteral(queryVec);
        String topCosine = jdbc.queryForObject(
                "SELECT content FROM public.vector_store ORDER BY embedding <=> ?::vector LIMIT 1",
                String.class, qLiteral);
        assertEquals("Java Spring doc", topCosine);

        String topL2 = jdbc.queryForObject(
                "SELECT content FROM public.vector_store ORDER BY embedding <-> ?::vector LIMIT 1",
                String.class, qLiteral);
        assertEquals("Java Spring doc", topL2);

        List<String> col2Only = jdbc.queryForList("""
                SELECT content FROM public.vector_store
                WHERE json_typeof(metadata -> 'collection_id') = 'number'
                  AND metadata ->> 'collection_id' = '2'
                """, String.class);
        assertEquals(List.of("PostgreSQL SQL doc"), col2Only);

        VectorIntegrityService integrityService = new VectorIntegrityService(jdbc, 768);
        VectorIntegrityResponse integrity = integrityService.validateIntegrity();
        assertEquals("HEALTHY", integrity.status());
        assertEquals(2L, integrity.totalVectors());
        assertEquals(0L, integrity.dimensionMismatches());
    }

    private boolean isOllamaReachable(HttpClient client) {
        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(OLLAMA_BASE_URL + "/api/tags"))
                    .timeout(Duration.ofSeconds(2))
                    .GET()
                    .build();
            HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString());
            return resp.statusCode() == 200;
        } catch (Exception ignored) {
            return false;
        }
    }

    private float[] fetchOllamaEmbedding(HttpClient client, String text) throws Exception {
        String body = MAPPER.writeValueAsString(Map.of("model", MODEL, "input", text));
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(OLLAMA_BASE_URL + "/api/embed"))
                .timeout(Duration.ofSeconds(30))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());
        JsonNode root = MAPPER.readTree(resp.body());
        JsonNode arr = root.get("embeddings").get(0);
        float[] vec = new float[arr.size()];
        for (int i = 0; i < arr.size(); i++) {
            vec[i] = (float) arr.get(i).asDouble();
        }
        return vec;
    }

    private String toVectorLiteral(float[] embedding) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < embedding.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(embedding[i]);
        }
        return sb.append(']').toString();
    }
}
