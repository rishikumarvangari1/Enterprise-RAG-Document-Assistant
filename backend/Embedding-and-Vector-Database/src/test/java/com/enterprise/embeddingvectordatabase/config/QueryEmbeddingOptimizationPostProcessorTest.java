package com.enterprise.embeddingvectordatabase.config;

import org.junit.jupiter.api.Test;
import org.springframework.ai.embedding.EmbeddingModel;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class QueryEmbeddingOptimizationPostProcessorTest {

    private QueryEmbeddingOptimizationPostProcessor createProcessor(
            boolean enabled, int maximumSize) {
        return new QueryEmbeddingOptimizationPostProcessor(
                enabled, maximumSize, "ollama",
                "nomic-embed-text", "1", 768);
    }

    private EmbeddingModel createOptimizedModel(
            QueryEmbeddingOptimizationPostProcessor processor,
            EmbeddingModel delegate) {
        return (EmbeddingModel) processor.postProcessAfterInitialization(
                delegate, "ollamaEmbeddingModel");
    }

    @Test
    void shouldCacheRepeatedQueryEmbeddings() {
        EmbeddingModel delegate = mock(EmbeddingModel.class);
        doReturn(new float[]{1.0f, 2.0f})
                .when(delegate).embed("same query");

        EmbeddingModel optimized =
                createOptimizedModel(createProcessor(true, 10), delegate);

        float[] first = optimized.embed("same query");
        float[] second = optimized.embed("same query");

        assertArrayEquals(first, second);
        verify(delegate, times(1)).embed("same query");
    }

    @Test
    void shouldReturnDefensiveCopiesFromCache() {
        EmbeddingModel delegate = mock(EmbeddingModel.class);
        doReturn(new float[]{1.0f, 2.0f})
                .when(delegate).embed("defensive query");

        EmbeddingModel optimized =
                createOptimizedModel(createProcessor(true, 10), delegate);

        float[] first = optimized.embed("defensive query");
        first[0] = 999.0f;

        float[] second = optimized.embed("defensive query");

        assertArrayEquals(new float[]{1.0f, 2.0f}, second);
        verify(delegate, times(1)).embed("defensive query");
    }

    @Test
    void shouldEvictLeastRecentlyUsedEntryWhenCacheIsFull() {
        EmbeddingModel delegate = mock(EmbeddingModel.class);

        doReturn(new float[]{1.0f}).when(delegate).embed("first");
        doReturn(new float[]{2.0f}).when(delegate).embed("second");

        EmbeddingModel optimized =
                createOptimizedModel(createProcessor(true, 1), delegate);

        optimized.embed("first");
        optimized.embed("second");
        optimized.embed("first");

        verify(delegate, times(2)).embed("first");
        verify(delegate, times(1)).embed("second");
    }

    @Test
    void shouldNotCacheWhenCachingIsDisabled() {
        EmbeddingModel delegate = mock(EmbeddingModel.class);
        doReturn(new float[]{3.0f})
                .when(delegate).embed("uncached query");

        EmbeddingModel optimized =
                createOptimizedModel(createProcessor(false, 10), delegate);

        optimized.embed("uncached query");
        optimized.embed("uncached query");

        verify(delegate, times(2)).embed("uncached query");
    }

    @Test
    void shouldReturnOriginalBeanForOtherBeanNames() {
        EmbeddingModel delegate = mock(EmbeddingModel.class);

        Object result = createProcessor(true, 10)
                .postProcessAfterInitialization(delegate, "anotherBean");

        assertSame(delegate, result);
    }

    @Test
    void shouldReturnOriginalBeanWhenCacheSizeIsZero() {
        EmbeddingModel delegate = mock(EmbeddingModel.class);

        Object result = createProcessor(true, 0)
                .postProcessAfterInitialization(delegate, "ollamaEmbeddingModel");

        assertSame(delegate, result);
    }
}