package com.enterprise.embeddingvectordatabase.controller;

import com.enterprise.embeddingvectordatabase.service.EmbeddingService;
import com.enterprise.embeddingvectordatabase.service.VectorStoreService;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EmbeddingControllerUpgradeTest {

    @Test
    void shouldGenerateBatchEmbeddingsWithDefaultAndSelectedModel() {
        EmbeddingService embeddingService = mock(EmbeddingService.class);
        VectorStoreService vectorStoreService = mock(VectorStoreService.class);
        EmbeddingController controller = new EmbeddingController(embeddingService, vectorStoreService);

        float[] v1 = new float[] { 0.5f, 0.5f };
        float[] v2 = new float[] { 0.2f, 0.8f };
        when(embeddingService.generateEmbeddings(List.of("one", "two")))
                .thenReturn(List.of(v1, v2));
        when(embeddingService.generateEmbeddings(List.of("one"), "nomic-embed-text:latest"))
                .thenReturn(List.of(v1));

        Map<String, Object> defaultResp = controller.generateBatchEmbeddings(
                Map.of("texts", List.of("one", "two")));
        assertEquals(true, defaultResp.get("success"));
        assertEquals(2, defaultResp.get("count"));
        assertEquals(2, defaultResp.get("dimensions"));

        Map<String, Object> modelResp = controller.generateBatchEmbeddings(
                Map.of("texts", List.of("one"), "model", "nomic-embed-text:latest"));
        assertEquals("nomic-embed-text:latest", modelResp.get("model"));
    }

    @Test
    void shouldRejectInvalidBatchEmbeddingRequests() {
        EmbeddingController controller = new EmbeddingController(
                mock(EmbeddingService.class),
                mock(VectorStoreService.class));

        assertThrows(IllegalArgumentException.class,
                () -> controller.generateBatchEmbeddings(Map.of()));
        assertThrows(IllegalArgumentException.class,
                () -> controller.generateBatchEmbeddings(Map.of("texts", List.of())));
        assertThrows(IllegalArgumentException.class,
                () -> controller.generateBatchEmbeddings(Map.of("texts", List.of(" "))));
        assertThrows(IllegalArgumentException.class,
                () -> controller.generateBatchEmbeddings(Map.of("texts", List.of("ok"), "model", 123)));
    }

    @Test
    void shouldReturnEmbeddingInfoAndClearCache() {
        EmbeddingService embeddingService = mock(EmbeddingService.class);
        EmbeddingController controller = new EmbeddingController(
                embeddingService,
                mock(VectorStoreService.class));

        when(embeddingService.getEmbeddingInfo()).thenReturn(Map.of("defaultModel", "nomic-embed-text:latest"));
        when(embeddingService.clearCache()).thenReturn(5);

        assertEquals("nomic-embed-text:latest", controller.getEmbeddingInfo().get("defaultModel"));

        Map<String, Object> cleared = controller.clearEmbeddingCache();
        assertEquals(true, cleared.get("success"));
        assertEquals(5, cleared.get("evictedEntries"));
    }

    @Test
    void shouldCompareSimilarityAndRejectInvalidSimilarityInputs() {
        EmbeddingService embeddingService = mock(EmbeddingService.class);
        EmbeddingController controller = new EmbeddingController(
                embeddingService,
                mock(VectorStoreService.class));

        when(embeddingService.generateEmbeddings(List.of("hello", "world")))
                .thenReturn(List.of(new float[]{1.0f, 0.0f}, new float[]{0.0f, 1.0f}));
        when(embeddingService.generateEmbeddings(List.of("a", "b"), "nomic-embed-text:latest"))
                .thenReturn(List.of(new float[]{1.0f, 0.0f}, new float[]{1.0f, 0.0f}));

        Map<String, Object> resp = controller.compareSimilarity(
                Map.of("textA", "hello", "textB", "world", "metric", "EUCLIDEAN"));
        assertEquals(true, resp.get("success"));
        assertEquals("EUCLIDEAN", resp.get("metric"));
        assertEquals(Math.sqrt(2.0), (Double) resp.get("score"), 1e-9);

        Map<String, Object> modelResp = controller.compareSimilarity(
                Map.of("textA", "a", "textB", "b", "model", "nomic-embed-text:latest"));
        assertEquals("nomic-embed-text:latest", modelResp.get("model"));
        assertEquals(1.0, (Double) modelResp.get("score"), 1e-9);

        assertThrows(IllegalArgumentException.class,
                () -> controller.compareSimilarity(Map.of("textA", " ", "textB", "world")));
        assertThrows(IllegalArgumentException.class,
                () -> controller.compareSimilarity(Map.of("textA", "hello", "textB", "world", "metric", 123)));
        assertThrows(IllegalArgumentException.class,
                () -> controller.compareSimilarity(Map.of("textA", "hello", "textB", "world", "model", 123)));

        EmbeddingController fourArgController = new EmbeddingController(
                embeddingService,
                mock(VectorStoreService.class),
                null,
                null);
        assertNotNull(fourArgController);
    }

    @Test
    void shouldServeVectorStatsExistsListAndBatchUpdate() {
        VectorStoreService vectorStoreService = mock(VectorStoreService.class);
        EmbeddingController controller = new EmbeddingController(
                mock(EmbeddingService.class),
                vectorStoreService);

        when(vectorStoreService.countVectors(null)).thenReturn(12L);
        when(vectorStoreService.existsById("doc-1")).thenReturn(true);
        when(vectorStoreService.listVectors(0, 20, null)).thenReturn(List.of());

        assertEquals(12L, controller.getVectorStats(null).get("totalVectors"));
        assertEquals(true, controller.vectorExists("doc-1").get("exists"));
        assertEquals(0, controller.listVectors(0, 20, null).get("count"));

        Map<String, Object> updated = controller.updateDocumentsBatch(Map.of(
                "documents", List.of(Map.of("id", "doc-1", "text", "updated content", "metadata", Map.of("source", "a.txt")))));
        assertEquals(true, updated.get("success"));
        assertEquals(1, updated.get("updatedCount"));
        verify(vectorStoreService).updateDocuments(anyList());

        assertThrows(IllegalArgumentException.class, () -> controller.vectorExists(" "));
        assertThrows(IllegalArgumentException.class, () -> controller.updateDocumentsBatch(Map.of("documents", List.of())));
        assertThrows(IllegalArgumentException.class, () -> controller.updateDocumentsBatch(Map.of("documents", List.of("bad"))));
        assertThrows(IllegalArgumentException.class, () -> controller.updateDocumentsBatch(Map.of("documents", List.of(Map.of("id", " ", "text", "x")))));
    }
}
