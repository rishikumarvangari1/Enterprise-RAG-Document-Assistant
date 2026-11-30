
package com.enterprise.embeddingvectordatabase.integration;

import com.enterprise.embeddingvectordatabase.service.VectorStoreService;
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
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

@Testcontainers
class PgVectorStoreIntegrationTest {

    private static final int DIMENSIONS = 768;

    @Container
    static final PostgreSQLContainer postgres =
            new PostgreSQLContainer("pgvector/pgvector:pg17")
                    .withDatabaseName("rag_integration_test")
                    .withUsername("test_user")
                    .withPassword("test_password");

    @Test
    void shouldStoreUpdateDeleteAndRetrieveDocumentsUsingPgVectorStore() {

        // 1. Connect to the real PostgreSQL Testcontainer
        DriverManagerDataSource dataSource =
                new DriverManagerDataSource();

        dataSource.setDriverClassName("org.postgresql.Driver");
        dataSource.setUrl(postgres.getJdbcUrl());
        dataSource.setUsername(postgres.getUsername());
        dataSource.setPassword(postgres.getPassword());

        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);

        // 2. Create a deterministic test embedding model
        EmbeddingModel embeddingModel =
                new DeterministicEmbeddingModel();

        // 3. Build the actual Spring AI PGVectorStore
        PgVectorStore vectorStore = PgVectorStore.builder(
                        jdbcTemplate,
                        embeddingModel
                )
                .dimensions(DIMENSIONS)
                .distanceType(
                        PgVectorStore.PgDistanceType.COSINE_DISTANCE
                )
                .indexType(
                        PgVectorStore.PgIndexType.HNSW
                )
                .vectorTableName("test_vector_store")
                .initializeSchema(true)
                .build();

        vectorStore.afterPropertiesSet();

        // 4. Use the actual application service
        VectorStoreService service =
                new VectorStoreService(vectorStore);

        // 5. Store two normal documents
        String javaText = "Java programming language";
        String pythonText = "Python programming language";

        service.storeText(
                javaText,
                Map.of("source", "java-test")
        );

        service.storeText(
                pythonText,
                Map.of("source", "python-test")
        );

        // 6. Verify normal document retrieval
        List<Document> results =
                service.searchSimilarText(
                        "Java programming language",
                        2
                );

        assertFalse(
                results.isEmpty(),
                "Spring AI should retrieve stored documents"
        );

        assertEquals(
                javaText,
                results.get(0).getText(),
                "The closest matching Java document should rank first"
        );

        assertEquals(
                "java-test",
                results.get(0).getMetadata().get("source")
        );

        // 7. Verify the initial database record count
        Integer initialCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM test_vector_store",
                Integer.class
        );

        assertEquals(
                2,
                initialCount,
                "Both original documents should exist"
        );

        // 8. Create a document with a known ID
        String documentId = UUID.randomUUID().toString();

        String originalText = "Original document content";
        String updatedText = "Updated document content";

        service.storeDocuments(
                List.of(
                        new Document(
                                documentId,
                                originalText,
                                Map.of("source", "original")
                        )
                )
        );

        // Verify the document was inserted
        String storedOriginalText = jdbcTemplate.queryForObject(
                "SELECT content FROM test_vector_store WHERE id = ?::uuid",
                String.class,
                documentId
        );

        assertEquals(
                originalText,
                storedOriginalText,
                "The original document should be stored"
        );

        // 9. Update the existing document using the same ID
        service.updateDocument(
                documentId,
                updatedText,
                Map.of("source", "updated")
        );

        // Verify the content was replaced
        String storedUpdatedText = jdbcTemplate.queryForObject(
                "SELECT content FROM test_vector_store WHERE id = ?::uuid",
                String.class,
                documentId
        );

        assertEquals(
                updatedText,
                storedUpdatedText,
                "The document content should be updated"
        );

        // Verify the metadata was replaced
        String updatedSource = jdbcTemplate.queryForObject(
                "SELECT metadata ->> 'source' FROM test_vector_store WHERE id = ?::uuid",
                String.class,
                documentId
        );

        assertEquals(
                "updated",
                updatedSource,
                "The document metadata should be updated"
        );

        // Verify updating did not create a duplicate
        Integer countAfterUpdate = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM test_vector_store",
                Integer.class
        );

        assertEquals(
                3,
                countAfterUpdate,
                "Updating a document should not create a duplicate row"
        );

        // 10. Delete the document using its ID
        service.deleteDocument(documentId);

        // Verify the document no longer exists
        Integer remainingDocumentCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM test_vector_store WHERE id = ?::uuid",
                Integer.class,
                documentId
        );

        assertEquals(
                0,
                remainingDocumentCount,
                "The deleted document should no longer exist"
        );

        // Verify the other two documents remain untouched
        Integer finalDocumentCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM test_vector_store",
                Integer.class
        );

        assertEquals(
                2,
                finalDocumentCount,
                "Deleting one document should preserve the other documents"
        );
    }

    /**
     * Deterministic embedding model for automated testing.
     *
     * Generates repeatable 768-dimensional vectors.
     * No Ollama connection is required.
     */
    static class DeterministicEmbeddingModel
            implements EmbeddingModel {

        @Override
        public EmbeddingResponse call(EmbeddingRequest request) {

            List<Embedding> embeddings = new ArrayList<>();

            int index = 0;

            for (String text : request.getInstructions()) {

                embeddings.add(
                        new Embedding(
                                generateVector(text),
                                index++
                        )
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
