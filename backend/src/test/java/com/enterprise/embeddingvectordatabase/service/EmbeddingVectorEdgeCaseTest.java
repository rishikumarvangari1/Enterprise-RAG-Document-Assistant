package com.enterprise.embeddingvectordatabase.service;

import com.enterprise.embeddingvectordatabase.controller.VectorAdminController;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class EmbeddingVectorEdgeCaseTest {

    @Test
    void shouldBatchUpdateDocumentsDirectlyOnVectorStoreService() {
        VectorStore vectorStore = mock(VectorStore.class);
        VectorStoreService service = new VectorStoreService(vectorStore);

        Document doc1 = new Document("id-1", "updated text one", Map.of("source", "a.txt"));
        Document doc2 = new Document("id-2", "updated text two", Map.of("source", "b.txt"));

        service.updateDocuments(List.of(doc1, doc2));
        verify(vectorStore, times(1)).add(anyList());

        assertThrows(IllegalArgumentException.class, () -> service.updateDocuments(List.of()));
    }

    @Test
    void shouldValidateMissingJdbcTemplateAndPaginationBounds() {
        VectorStoreService service = new VectorStoreService(mock(VectorStore.class));

        assertThrows(IllegalStateException.class, () -> service.existsById("abc"));
        assertThrows(IllegalStateException.class, () -> service.countVectors(null));
        assertThrows(IllegalStateException.class, () -> service.listVectors(0, 10, null));
        assertThrows(IllegalArgumentException.class, () -> service.listVectors(-1, 10, null));
        assertThrows(IllegalArgumentException.class, () -> service.listVectors(0, 0, null));
        assertThrows(IllegalArgumentException.class, () -> service.listVectors(0, 101, null));
    }

    @Test
    void shouldMigrateVectorsAndPreserveFailedOnes() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        EmbeddingService embeddingService = mock(EmbeddingService.class);
        EmbeddingModelVersionService versionService = new EmbeddingModelVersionService();

        when(jdbc.queryForList(anyString())).thenReturn(List.of(
                Map.of("document_id", "id-ok", "content", "valid text", "metadata_json", "{\"source\":\"a.txt\"}"),
                Map.of("document_id", "id-fail", "content", "failing text", "metadata_json", "{}"),
                Map.of("document_id", "id-empty", "content", "  ")
        ));

        when(embeddingService.generateEmbedding("valid text")).thenReturn(new float[]{1.0f, 0.0f});
        when(embeddingService.generateEmbedding("failing text")).thenThrow(new IllegalStateException("Ollama down"));

        VectorMigrationService migrationService = new VectorMigrationService(jdbc, embeddingService, versionService);
        Map<String, Object> result = migrationService.reembedVectors(null, null);

        assertEquals(false, result.get("success"));
        assertEquals(3, result.get("totalScanned"));
        assertEquals(1, result.get("migratedCount"));
        assertEquals(1, result.get("skippedCount"));
        assertEquals(1, result.get("failedCount"));
        assertEquals(List.of("id-fail"), result.get("failedIds"));
        assertEquals(2, result.get("dimensions"));
        verify(jdbc, times(1)).update(anyString(), eq("[1.0,0.0]"), anyString(), eq("id-ok"));

        assertThrows(IllegalArgumentException.class, () -> migrationService.reembedVectors(0L, null));
    }

    @Test
    void shouldValidateAndExecuteSafePgVectorIndexManagement() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForList(anyString())).thenReturn(List.of(Map.of("index_name", "idx_hnsw")));

        VectorIndexManagementService service = new VectorIndexManagementService(jdbc);
        assertEquals(1, service.listIndexes().size());

        Map<String, Object> hnsw = service.ensureHnswIndex(
                "idx_vector_hnsw_cos", VectorIndexManagementService.DistanceMetric.COSINE, 16, 64);
        assertEquals("HNSW", hnsw.get("indexType"));
        assertEquals("COSINE", hnsw.get("metric"));

        Map<String, Object> ivf = service.ensureIvfFlatIndex(
                "idx_vector_ivf_l2", VectorIndexManagementService.DistanceMetric.L2, 100);
        assertEquals("IVFFLAT", ivf.get("indexType"));
        assertEquals("L2", ivf.get("metric"));

        assertEquals(VectorIndexManagementService.DistanceMetric.COSINE, service.parseMetric(null));
        assertEquals(VectorIndexManagementService.DistanceMetric.INNER_PRODUCT, service.parseMetric("inner_product"));

        // SQL injection protection
        assertThrows(IllegalArgumentException.class, () -> service.ensureHnswIndex("bad; DROP TABLE x;", null, 16, 64));
        assertThrows(IllegalArgumentException.class, () -> service.ensureHnswIndex("idx_ok", null, 1, 64));
        assertThrows(IllegalArgumentException.class, () -> service.ensureHnswIndex("idx_ok", null, 16, 2));
        assertThrows(IllegalArgumentException.class, () -> service.ensureIvfFlatIndex("idx_ok", null, 0));
        assertThrows(IllegalArgumentException.class, () -> service.parseMetric("UNKNOWN"));
    }

    @Test
    void shouldRouteVectorAdminControllerEndpointsAndValidateInputs() {
        VectorMigrationService migrationService = mock(VectorMigrationService.class);
        VectorIndexManagementService indexService = mock(VectorIndexManagementService.class);
        VectorAdminController controller = new VectorAdminController(migrationService, indexService);

        when(migrationService.reembedVectors(1L, "nomic-embed-text:latest"))
                .thenReturn(Map.of("success", true, "migratedCount", 2));
        when(indexService.listIndexes()).thenReturn(List.of());
        when(indexService.parseMetric("COSINE")).thenReturn(VectorIndexManagementService.DistanceMetric.COSINE);
        when(indexService.ensureHnswIndex("idx_hnsw_test", VectorIndexManagementService.DistanceMetric.COSINE, 16, 64))
                .thenReturn(Map.of("success", true));
        when(indexService.ensureIvfFlatIndex("idx_ivf_test", VectorIndexManagementService.DistanceMetric.COSINE, 100))
                .thenReturn(Map.of("success", true));

        assertEquals(true, controller.migrateVectors(Map.of("collectionId", 1, "model", "nomic-embed-text:latest")).get("success"));
        assertTrue(controller.listIndexes().isEmpty());
        assertEquals(true, controller.ensureHnswIndex(Map.of("indexName", "idx_hnsw_test", "metric", "COSINE")).get("success"));
        assertEquals(true, controller.ensureIvfFlatIndex(Map.of("indexName", "idx_ivf_test", "metric", "COSINE")).get("success"));

        assertThrows(IllegalArgumentException.class, () -> controller.migrateVectors(Map.of("collectionId", 0)));
        assertThrows(IllegalArgumentException.class, () -> controller.migrateVectors(Map.of("model", 123)));
        assertThrows(IllegalArgumentException.class, () -> controller.ensureHnswIndex(Map.of()));
        assertThrows(IllegalArgumentException.class, () -> controller.ensureIvfFlatIndex(Map.of()));
        assertThrows(IllegalArgumentException.class, () -> controller.ensureHnswIndex(Map.of("indexName", " ")));
    }
}
