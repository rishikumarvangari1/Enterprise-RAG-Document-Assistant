package com.enterprise.embeddingvectordatabase.service;

import org.junit.jupiter.api.Test;
import org.springframework.ai.embedding.EmbeddingModel;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

class VectorSimilarityServiceTest {

    private final VectorSimilarityService service = new VectorSimilarityService();

    @Test
    void shouldComputeCosineEuclideanAndDotProductMetrics() {
        float[] a = { 1.0f, 0.0f, 0.0f };
        float[] b = { 0.0f, 1.0f, 0.0f };
        float[] c = { 3.0f, 4.0f, 0.0f };

        assertEquals(1.0, service.cosineSimilarity(a, a), 1e-9);
        assertEquals(0.0, service.cosineSimilarity(a, b), 1e-9);
        assertEquals(Math.sqrt(2.0), service.euclideanDistance(a, b), 1e-9);
        assertEquals(0.0, service.euclideanDistance(a, a), 1e-9);
        assertEquals(25.0, service.dotProduct(c, c), 1e-9);

        Map<String, Object> cosine = service.compare(a, a, null);
        assertEquals("COSINE", cosine.get("metric"));
        assertEquals(1.0, (Double) cosine.get("score"), 1e-9);
        assertEquals(3, cosine.get("dimensions"));

        assertEquals("EUCLIDEAN", service.compare(a, b, VectorSimilarityService.Metric.EUCLIDEAN).get("metric"));
        assertEquals("DOT_PRODUCT", service.compare(c, c, VectorSimilarityService.Metric.DOT_PRODUCT).get("metric"));
    }

    @Test
    void shouldParseMetricsAndRejectInvalidInputs() {
        assertEquals(VectorSimilarityService.Metric.COSINE, service.parseMetric(null));
        assertEquals(VectorSimilarityService.Metric.COSINE, service.parseMetric("  "));
        assertEquals(VectorSimilarityService.Metric.EUCLIDEAN, service.parseMetric("euclidean"));
        assertEquals(VectorSimilarityService.Metric.DOT_PRODUCT, service.parseMetric("DOT_PRODUCT"));

        assertThrows(IllegalArgumentException.class, () -> service.parseMetric("MANHATTAN"));
        assertThrows(IllegalArgumentException.class, () -> service.cosineSimilarity(null, new float[]{1}));
        assertThrows(IllegalArgumentException.class, () -> service.cosineSimilarity(new float[]{}, new float[]{}));
        assertThrows(IllegalArgumentException.class, () -> service.cosineSimilarity(new float[]{1, 2}, new float[]{1}));
        assertThrows(IllegalArgumentException.class, () -> service.cosineSimilarity(new float[]{Float.NaN}, new float[]{1}));
        assertThrows(IllegalArgumentException.class, () -> service.cosineSimilarity(new float[]{Float.POSITIVE_INFINITY}, new float[]{1}));
        assertThrows(IllegalArgumentException.class, () -> service.cosineSimilarity(new float[]{0.0f}, new float[]{1.0f}));
    }

    @Test
    void shouldGenerateEmbeddingsAsynchronously() {
        EmbeddingModel model = mock(EmbeddingModel.class);
        float[] vec = new float[768];
        vec[0] = 1.0f;
        when(model.embed(anyList())).thenReturn(List.of(vec, vec));

        EmbeddingService embeddingService = new EmbeddingService(model);
        List<float[]> result = embeddingService
                .generateEmbeddingsAsync(List.of("alpha", "beta"), null)
                .join();

        assertEquals(2, result.size());
        assertEquals(768, result.get(0).length);
    }

    @Test
    void shouldRetryTransientFailureAndRejectOversizedInput() {
        EmbeddingModel model = mock(EmbeddingModel.class);
        float[] vec = new float[768];
        vec[0] = 1.0f;
        when(model.embed("retry-me"))
                .thenThrow(new RuntimeException("transient glitch"))
                .thenReturn(vec);

        EmbeddingService embeddingService = new EmbeddingService(model);
        float[] output = embeddingService.generateEmbedding("retry-me");
        assertEquals(768, output.length);
        verify(model, times(2)).embed("retry-me");

        String oversized = "x".repeat(32001);
        assertThrows(IllegalArgumentException.class,
                () -> embeddingService.generateEmbedding(oversized));
    }
}
