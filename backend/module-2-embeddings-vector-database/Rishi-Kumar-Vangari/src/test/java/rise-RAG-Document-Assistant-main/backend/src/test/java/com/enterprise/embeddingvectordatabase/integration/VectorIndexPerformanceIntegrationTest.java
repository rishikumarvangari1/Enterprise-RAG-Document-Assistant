package com.enterprise.embeddingvectordatabase.integration;

import com.enterprise.embeddingvectordatabase.monitoring.VectorIndexPerformanceResponse;
import com.enterprise.embeddingvectordatabase.service.VectorIndexPerformanceService;
import org.junit.jupiter.api.Test;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
class VectorIndexPerformanceIntegrationTest {

    private static final int DIMENSIONS = 768;
    private static final int DOCUMENT_COUNT = 2000;

    @Container
    static final PostgreSQLContainer postgres =
            new PostgreSQLContainer("pgvector/pgvector:pg17")
                    .withDatabaseName("vector_performance_test")
                    .withUsername("test_user")
                    .withPassword("test_password");

    @Test
    void shouldVerifyRealHnswIndexQueryPlanAndMonitoringMetrics() throws Exception {

        DriverManagerDataSource dataSource = new DriverManagerDataSource();
        dataSource.setDriverClassName("org.postgresql.Driver");
        dataSource.setUrl(postgres.getJdbcUrl());
        dataSource.setUsername(postgres.getUsername());
        dataSource.setPassword(postgres.getPassword());

        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);

        PgVectorStore vectorStore = PgVectorStore.builder(
                        jdbcTemplate,
                        new PgVectorStoreIntegrationTest.DeterministicEmbeddingModel()
                )
                .dimensions(DIMENSIONS)
                .distanceType(PgVectorStore.PgDistanceType.COSINE_DISTANCE)
                .indexType(PgVectorStore.PgIndexType.HNSW)
                .vectorTableName("vector_store")
                .initializeSchema(true)
                .build();

        vectorStore.afterPropertiesSet();

        String vectorLiteral = createVectorLiteral();

        List<Object[]> rows = new ArrayList<>();

        for (int i = 0; i < DOCUMENT_COUNT; i++) {
            rows.add(new Object[]{
                    UUID.randomUUID(),
                    "Vector performance document " + i,
                    "{}",
                    vectorLiteral
            });
        }

        jdbcTemplate.batchUpdate(
                """
                INSERT INTO public.vector_store
                    (id, content, metadata, embedding)
                VALUES (?::uuid, ?, ?::json, ?::vector)
                """,
                rows
        );

        jdbcTemplate.execute("ANALYZE public.vector_store");

        List<Map<String, Object>> indexDefinitions =
                jdbcTemplate.queryForList("""
                        SELECT indexname, indexdef
                        FROM pg_indexes
                        WHERE schemaname = 'public'
                          AND tablename = 'vector_store'
                        ORDER BY indexname
                        """);

        System.out.println("========== ACTUAL POSTGRESQL INDEXES ==========");

        indexDefinitions.forEach(System.out::println);

        String hnswDefinition = indexDefinitions.stream()
                .filter(row -> row.get("indexdef").toString()
                        .toLowerCase().contains("using hnsw"))
                .map(row -> row.get("indexdef").toString())
                .findFirst()
                .orElseThrow(() ->
                        new AssertionError("Actual HNSW index was not created"));

        assertTrue(
                hnswDefinition.toLowerCase().contains("vector_cosine_ops"),
                "HNSW index must use cosine distance operator class"
        );

        System.out.println("Verified HNSW definition: " + hnswDefinition);

        String queryPlan = executeExplainAnalyze(vectorLiteral);

        System.out.println("========== COSINE QUERY EXECUTION PLAN ==========");
        System.out.println(queryPlan);

        assertTrue(
                queryPlan.toLowerCase().contains("index scan"),
                "PostgreSQL should use an index scan for the cosine query"
        );

        assertTrue(
                queryPlan.toLowerCase().contains("spring_ai_vector_index"),
                "The query plan should identify the actual HNSW index"
        );

        VectorIndexPerformanceService monitoringService =
                new VectorIndexPerformanceService(jdbcTemplate);

        VectorIndexPerformanceResponse metrics =
                monitoringService.getIndexPerformance();

        assertEquals("UP", metrics.status());
        assertTrue(metrics.indexCount() > 0);

        assertTrue(
                metrics.indexes().stream().anyMatch(index ->
                        "hnsw".equalsIgnoreCase(index.indexType())
                                && index.indexDefinition() != null
                                && index.indexDefinition().toLowerCase()
                                .contains("vector_cosine_ops")),
                "Monitoring must report the real HNSW cosine index"
        );

        System.out.println("========== VECTOR INDEX MONITORING ==========");
        System.out.println(metrics);

        System.out.println("========== HNSW PERFORMANCE VERIFICATION PASSED ==========");
    }

    private String executeExplainAnalyze(String vectorLiteral) throws Exception {

        String sql = """
                EXPLAIN (ANALYZE, BUFFERS)
                SELECT id
                FROM public.vector_store
                ORDER BY embedding <=> ?::vector
                LIMIT 10
                """;

        StringBuilder plan = new StringBuilder();

        try (Connection connection = DriverManager.getConnection(
                postgres.getJdbcUrl(),
                postgres.getUsername(),
                postgres.getPassword());
             Statement settings = connection.createStatement()) {

            settings.execute("SET enable_seqscan = off");

            try (PreparedStatement statement =
                         connection.prepareStatement(sql)) {

                statement.setString(1, vectorLiteral);

                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) {
                        plan.append(result.getString(1))
                                .append(System.lineSeparator());
                    }
                }
            }
        }

        return plan.toString();
    }

    private static String createVectorLiteral() {

        StringBuilder vector = new StringBuilder("[1");

        for (int i = 1; i < DIMENSIONS; i++) {
            vector.append(",0");
        }

        return vector.append("]").toString();
    }
}