package com.enterprise.embeddingvectordatabase.service;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import com.enterprise.embeddingvectordatabase.monitoring.EmbeddingMetrics;

import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmbeddingServiceTest {

    @Mock
    private EmbeddingModel embeddingModel;

    @InjectMocks
    private EmbeddingService embeddingService;

    private EmbeddingMetrics embeddingMetrics;

    @BeforeEach
    void setUp() {
        embeddingMetrics = new EmbeddingMetrics();
        embeddingService.setEmbeddingMetrics(embeddingMetrics);
        ReflectionTestUtils.setField(
                embeddingService, "expectedDimensions", 2
        );

        ReflectionTestUtils.setField(
                embeddingService, "defaultModel", "nomic-embed-text"
        );

        ReflectionTestUtils.setField(
                embeddingService, "allowedModelsCsv",
                "nomic-embed-text,all-minilm"
        );

        ReflectionTestUtils.setField(
                embeddingService, "cacheEnabled", true
        );

        ReflectionTestUtils.setField(
                embeddingService, "cacheMaxSize", 1000
        );

        ReflectionTestUtils.setField(
                embeddingService, "normalizationEnabled", false
        );
    }

    // Corrected helper: provide an index for each Embedding.
    private EmbeddingResponse mockResponse(float[]... vectors) {
        List<Embedding> results = new ArrayList<>();

        for (int i = 0; i < vectors.length; i++) {
            results.add(new Embedding(vectors[i], i));
        }

        return new EmbeddingResponse(results);
    }

    // =========================================================
    // FEATURES 1-4: DEFAULT EMBEDDING GENERATION
    // =========================================================

    @Test
    void shouldGenerateEmbedding() {
        float[] expected = {0.3f, 0.4f};

        when(embeddingModel.embed("Hello world"))
                .thenReturn(expected);

        float[] result =
                embeddingService.generateEmbedding("Hello world");

        assertArrayEquals(expected, result);
    }

    @Test
    void shouldRejectNullText() {
        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingService.generateEmbedding(null)
        );
    }

    @Test
    void shouldRejectEmptyText() {
        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingService.generateEmbedding("")
        );
    }

    @Test
    void shouldRejectBlankText() {
        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingService.generateEmbedding("   ")
        );
    }

    @Test
    void shouldRejectInvalidEmbeddingDimensions() {
        when(embeddingModel.embed("Dimension test"))
                .thenReturn(new float[]{0.1f, 0.2f, 0.3f});

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbedding("Dimension test")
        );
    }

    @Test
    void shouldRejectNullEmbedding() {
        when(embeddingModel.embed("Null test"))
                .thenReturn(null);

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbedding("Null test")
        );
    }

    // =========================================================
    // BATCH EMBEDDING GENERATION
    // =========================================================

    @Test
    void shouldGenerateBatchEmbeddings() {
        List<String> texts = List.of("First text", "Second text");

        List<float[]> expected = List.of(
                new float[]{0.1f, 0.2f},
                new float[]{0.3f, 0.4f}
        );

        when(embeddingModel.embed(texts))
                .thenReturn(expected);

        List<float[]> result =
                embeddingService.generateEmbeddings(texts);

        assertEquals(2, result.size());
        assertArrayEquals(expected.get(0), result.get(0));
        assertArrayEquals(expected.get(1), result.get(1));
    }

    @Test
    void shouldRejectEmptyBatch() {
        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingService.generateEmbeddings(List.of())
        );
    }

    @Test
    void shouldRejectNullBatch() {
        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingService.generateEmbeddings(null)
        );
    }

    @Test
    void shouldRejectInvalidBatchDimensions() {
        List<String> texts = List.of("First", "Second");

        when(embeddingModel.embed(texts))
                .thenReturn(List.of(
                        new float[]{0.1f, 0.2f},
                        new float[]{0.1f, 0.2f, 0.3f}
                ));

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbeddings(texts)
        );
    }

    // =========================================================
    // DIMENSION AND NUMERIC VALIDATION
    // =========================================================

    @Test
    void shouldRejectNaNEmbedding() {
        when(embeddingModel.embed("NaN test"))
                .thenReturn(new float[]{Float.NaN, 0.2f});

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbedding("NaN test")
        );
    }

    @Test
    void shouldRejectInfiniteEmbedding() {
        when(embeddingModel.embed("Infinity test"))
                .thenReturn(new float[]{Float.POSITIVE_INFINITY, 0.2f});

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbedding("Infinity test")
        );
    }

    @Test
    void shouldRejectNegativeInfiniteEmbedding() {
        when(embeddingModel.embed("Negative infinity test"))
                .thenReturn(new float[]{Float.NEGATIVE_INFINITY, 0.2f});

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbedding(
                        "Negative infinity test"
                )
        );
    }

    @Test
    void shouldRejectInvalidExpectedDimensions() {
        ReflectionTestUtils.setField(
                embeddingService, "expectedDimensions", 0
        );

        when(embeddingModel.embed("Invalid dimensions"))
                .thenReturn(new float[]{0.1f, 0.2f});

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbedding(
                        "Invalid dimensions"
                )
        );
    }

    // =========================================================
    // ERROR HANDLING
    // =========================================================

    @Test
    void shouldHandleEmbeddingModelFailure() {
        when(embeddingModel.embed("Failure test"))
                .thenThrow(new RuntimeException("Model unavailable"));

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbedding("Failure test")
        );
    }

    @Test
    void shouldHandleBatchModelFailure() {
        List<String> texts = List.of("Batch failure");

        when(embeddingModel.embed(texts))
                .thenThrow(new RuntimeException("Model unavailable"));

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbeddings(texts)
        );
    }

    // =========================================================
    // FEATURE 2: MULTIPLE EMBEDDING MODEL SUPPORT
    // =========================================================

    @Test
    void shouldGenerateEmbeddingUsingSelectedModel() {
        float[] expected = {0.2f, 0.4f};

        EmbeddingResponse response = mockResponse(expected);

        when(embeddingModel.call(any(EmbeddingRequest.class)))
                .thenReturn(response);

        float[] result = embeddingService.generateEmbedding(
                "Alternate model test",
                "all-minilm"
        );

        assertArrayEquals(expected, result);
        assertEquals(1, embeddingMetrics.getSuccessfulRequests());
        assertEquals(1, embeddingMetrics.getGeneratedVectors());
        assertEquals(0, embeddingMetrics.getFailedRequests());
    }

    @Test
    void shouldRejectUnsupportedModel() {
        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingService.generateEmbedding(
                        "Unsupported model",
                        "unsupported-model"
                )
        );
    }

    @Test
    void shouldUseDefaultModelWhenSelectedModelIsNull() {
        float[] expected = {0.2f, 0.4f};

        when(embeddingModel.embed("Default model test"))
                .thenReturn(expected);

        float[] result = embeddingService.generateEmbedding(
                "Default model test",
                null
        );

        assertArrayEquals(expected, result);
    }

    @Test
    void shouldUseDefaultModelWhenSelectedModelIsBlank() {
        float[] expected = {0.2f, 0.4f};

        when(embeddingModel.embed("Blank model test"))
                .thenReturn(expected);

        float[] result = embeddingService.generateEmbedding(
                "Blank model test",
                " "
        );

        assertArrayEquals(expected, result);
    }

    @Test
    void shouldGenerateBatchUsingSelectedModel() {
        List<String> texts = List.of("First alternate", "Second alternate");

        EmbeddingResponse response = mockResponse(
                new float[]{0.1f, 0.2f},
                new float[]{0.3f, 0.4f}
        );

        when(embeddingModel.call(any(EmbeddingRequest.class)))
                .thenReturn(response);

        List<float[]> result = embeddingService.generateEmbeddings(
                texts,
                "all-minilm"
        );

        assertEquals(2, result.size());
        assertArrayEquals(new float[]{0.1f, 0.2f}, result.get(0));
        assertArrayEquals(new float[]{0.3f, 0.4f}, result.get(1));
    }

    @Test
    void shouldRejectInvalidSelectedModelResponse() {
        when(embeddingModel.call(any(EmbeddingRequest.class)))
                .thenReturn(null);

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbedding(
                        "Invalid alternate response",
                        "all-minilm"
                )
        );
    }

    // =========================================================
    // FEATURE 3: AUTOMATIC TEXT PREPROCESSING
    // =========================================================

    @Test
    void shouldNormalizeUnicodeText() {
        when(embeddingModel.embed("caf\u00e9"))
                .thenReturn(new float[]{0.1f, 0.2f});

        float[] result =
                embeddingService.generateEmbedding("cafe\u0301");

        assertArrayEquals(new float[]{0.1f, 0.2f}, result);
    }

    @Test
    void shouldNormalizeLineEndings() {
        when(embeddingModel.embed("first\nsecond"))
                .thenReturn(new float[]{0.1f, 0.2f});

        float[] result = embeddingService.generateEmbedding(
                "first\r\nsecond"
        );

        assertArrayEquals(new float[]{0.1f, 0.2f}, result);
    }

    @Test
    void shouldRemoveControlCharacters() {
        when(embeddingModel.embed("hello world"))
                .thenReturn(new float[]{0.1f, 0.2f});

        float[] result = embeddingService.generateEmbedding(
                "hello\u0000 world"
        );

        assertArrayEquals(new float[]{0.1f, 0.2f}, result);
    }

    @Test
    void shouldNormalizeRepeatedWhitespace() {
        when(embeddingModel.embed("hello world"))
                .thenReturn(new float[]{0.1f, 0.2f});

        float[] result = embeddingService.generateEmbedding(
                "hello     world"
        );

        assertArrayEquals(new float[]{0.1f, 0.2f}, result);
    }

    @Test
    void shouldRejectTextWithOnlyControlCharacters() {
        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingService.generateEmbedding("\u0000\u0001")
        );
    }

    @Test
    void shouldRejectNullInputDirectlyDuringPreprocessing() {
        assertThrows(
                IllegalArgumentException.class,
                () -> ReflectionTestUtils.invokeMethod(
                        embeddingService,
                        "preprocessText",
                        (String) null
                )
        );
    }

    // =========================================================
    // FEATURE 6: EMBEDDING CACHING
    // =========================================================

    @Test
    void shouldReuseCachedEmbeddingForRepeatedText() {
        float[] expected = {0.3f, 0.4f};

        when(embeddingModel.embed("Cache test"))
                .thenReturn(expected);

        float[] first =
                embeddingService.generateEmbedding("Cache test");

        float[] second =
                embeddingService.generateEmbedding("Cache test");

        assertArrayEquals(expected, first);
        assertArrayEquals(expected, second);

        verify(embeddingModel, times(1)).embed("Cache test");
    }

    @Test
    void shouldReturnDefensiveCopyFromEmbeddingCache() {
        float[] expected = {0.3f, 0.4f};

        when(embeddingModel.embed("Defensive copy test"))
                .thenReturn(expected);

        float[] first = embeddingService.generateEmbedding(
                "Defensive copy test"
        );

        first[0] = 99.0f;

        float[] second = embeddingService.generateEmbedding(
                "Defensive copy test"
        );

        assertArrayEquals(expected, second);
    }

    @Test
    void shouldCacheBatchEmbeddings() {
        List<String> texts = List.of("Cache first", "Cache second");

        List<float[]> expected = List.of(
                new float[]{0.1f, 0.2f},
                new float[]{0.3f, 0.4f}
        );

        when(embeddingModel.embed(texts))
                .thenReturn(expected);

        embeddingService.generateEmbeddings(texts);
        embeddingService.generateEmbeddings(texts);

        verify(embeddingModel, times(1)).embed(texts);
    }

    @Test
    void shouldKeepDifferentModelsInSeparateCacheEntries() {
        float[] defaultEmbedding = {0.1f, 0.2f};

        when(embeddingModel.embed("Model cache test"))
                .thenReturn(defaultEmbedding);

        EmbeddingResponse alternateResponse = mockResponse(
                new float[]{0.3f, 0.4f}
        );

        when(embeddingModel.call(any(EmbeddingRequest.class)))
                .thenReturn(alternateResponse);

        float[] first = embeddingService.generateEmbedding(
                "Model cache test"
        );

        float[] second = embeddingService.generateEmbedding(
                "Model cache test",
                "all-minilm"
        );

        assertArrayEquals(defaultEmbedding, first);
        assertArrayEquals(new float[]{0.3f, 0.4f}, second);

        verify(embeddingModel, times(1)).embed("Model cache test");
        verify(embeddingModel, times(1))
                .call(any(EmbeddingRequest.class));
    }

    @Test
    void shouldGenerateFreshEmbeddingWhenModelVersionChanges() {
        String text = "Model version cache isolation";

        when(embeddingModel.embed(text))
                .thenReturn(
                        new float[]{0.1f, 0.2f},
                        new float[]{0.3f, 0.4f}
                );

        float[] first = embeddingService.generateEmbedding(text);

        ReflectionTestUtils.setField(
                embeddingService, "modelVersion", "2"
        );

        float[] second = embeddingService.generateEmbedding(text);

        assertArrayEquals(new float[]{0.1f, 0.2f}, first);
        assertArrayEquals(new float[]{0.3f, 0.4f}, second);
        verify(embeddingModel, times(2)).embed(text);
    }

    @Test
    void shouldGenerateFreshEmbeddingWhenProviderChanges() {
        String text = "Provider cache isolation";

        when(embeddingModel.embed(text))
                .thenReturn(
                        new float[]{0.1f, 0.2f},
                        new float[]{0.3f, 0.4f}
                );

        float[] first = embeddingService.generateEmbedding(text);

        ReflectionTestUtils.setField(
                embeddingService, "embeddingProvider", "another-provider"
        );

        float[] second = embeddingService.generateEmbedding(text);

        assertArrayEquals(new float[]{0.1f, 0.2f}, first);
        assertArrayEquals(new float[]{0.3f, 0.4f}, second);
        verify(embeddingModel, times(2)).embed(text);
    }

    @Test
    void shouldGenerateFreshEmbeddingWhenDimensionsChange() {
        String text = "Dimension cache isolation";

        when(embeddingModel.embed(text))
                .thenReturn(
                        new float[]{0.1f, 0.2f},
                        new float[]{0.1f, 0.2f, 0.3f}
                );

        float[] first = embeddingService.generateEmbedding(text);

        ReflectionTestUtils.setField(
                embeddingService, "expectedDimensions", 3
        );

        float[] second = embeddingService.generateEmbedding(text);

        assertArrayEquals(new float[]{0.1f, 0.2f}, first);
        assertArrayEquals(new float[]{0.1f, 0.2f, 0.3f}, second);
        verify(embeddingModel, times(2)).embed(text);
    }

    @Test
    void shouldGenerateFreshEmbeddingWhenNormalizationChanges() {
        String text = "Normalization cache isolation";

        when(embeddingModel.embed(text))
                .thenReturn(
                        new float[]{3.0f, 4.0f},
                        new float[]{3.0f, 4.0f}
                );

        float[] first = embeddingService.generateEmbedding(text);

        ReflectionTestUtils.setField(
                embeddingService, "normalizationEnabled", true
        );

        float[] second = embeddingService.generateEmbedding(text);

        assertArrayEquals(new float[]{3.0f, 4.0f}, first);
        assertArrayEquals(new float[]{0.6f, 0.8f}, second, 0.0001f);
        verify(embeddingModel, times(2)).embed(text);
    }
    // =========================================================
    // FEATURE 7: EMBEDDING NORMALIZATION
    // =========================================================

    @Test
    void shouldNormalizeEmbeddingToUnitLength() {
        ReflectionTestUtils.setField(
                embeddingService, "normalizationEnabled", true
        );

        when(embeddingModel.embed("Normalization test"))
                .thenReturn(new float[]{3.0f, 4.0f});

        float[] result = embeddingService.generateEmbedding(
                "Normalization test"
        );

        assertEquals(0.6f, result[0], 0.001f);
        assertEquals(0.8f, result[1], 0.001f);
    }

    @Test
    void shouldNormalizeBatchEmbeddings() {
        ReflectionTestUtils.setField(
                embeddingService, "normalizationEnabled", true
        );

        List<String> texts = List.of("Normalize first", "Normalize second");

        when(embeddingModel.embed(texts))
                .thenReturn(List.of(
                        new float[]{3.0f, 4.0f},
                        new float[]{5.0f, 12.0f}
                ));

        List<float[]> result =
                embeddingService.generateEmbeddings(texts);

        assertEquals(0.6f, result.get(0)[0], 0.001f);
        assertEquals(0.8f, result.get(0)[1], 0.001f);
        assertEquals(5.0f / 13.0f, result.get(1)[0], 0.001f);
        assertEquals(12.0f / 13.0f, result.get(1)[1], 0.001f);
    }

    @Test
    void shouldNormalizeAlternateModelEmbedding() {
        ReflectionTestUtils.setField(
                embeddingService, "normalizationEnabled", true
        );

        when(embeddingModel.call(any(EmbeddingRequest.class)))
                .thenReturn(mockResponse(new float[]{3.0f, 4.0f}));

        float[] result = embeddingService.generateEmbedding(
                "Alternate normalization",
                "all-minilm"
        );

        assertEquals(0.6f, result[0], 0.001f);
        assertEquals(0.8f, result[1], 0.001f);
    }

    @Test
    void shouldRejectZeroVectorDuringNormalization() {
        ReflectionTestUtils.setField(
                embeddingService, "normalizationEnabled", true
        );

        when(embeddingModel.embed("Zero normalization test"))
                .thenReturn(new float[]{0.0f, 0.0f});

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbedding(
                        "Zero normalization test"
                )
        );
    }

    // =========================================================
    // FEATURE 8: EMBEDDING QUALITY VALIDATION
    // =========================================================

    @Test
    void shouldRejectNearZeroEmbedding() {
        ReflectionTestUtils.setField(
                embeddingService,
                "minimumEmbeddingMagnitude",
                1.0E-12
        );

        when(embeddingModel.embed("Near zero test"))
                .thenReturn(new float[]{1.0E-15f, 1.0E-15f});

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbedding(
                        "Near zero test"
                )
        );
    }

    @Test
    void shouldRejectZeroEmbeddingEvenWhenNormalizationIsDisabled() {
        ReflectionTestUtils.setField(
                embeddingService,
                "normalizationEnabled",
                false
        );

        when(embeddingModel.embed("Quality zero test"))
                .thenReturn(new float[]{0.0f, 0.0f});

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbedding(
                        "Quality zero test"
                )
        );
    }

    @Test
    void shouldRejectNearZeroVectorInsideBatch() {
        List<String> texts = List.of("Valid text", "Near zero text");

        List<float[]> embeddings = List.of(
                new float[]{0.3f, 0.4f},
                new float[]{1.0E-15f, 1.0E-15f}
        );

        when(embeddingModel.embed(texts))
                .thenReturn(embeddings);

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbeddings(texts)
        );
    }

    @Test
    void shouldAcceptValidEmbeddingWithSimilarValues() {
        ReflectionTestUtils.setField(
                embeddingService,
                "normalizationEnabled",
                false
        );

        float[] expected = {0.5f, 0.5f};

        when(embeddingModel.embed("Similar values test"))
                .thenReturn(expected);

        float[] result = embeddingService.generateEmbedding(
                "Similar values test"
        );

        assertArrayEquals(expected, result);
    }

    @Test
    void shouldRejectInvalidMinimumMagnitudeConfiguration() {
        ReflectionTestUtils.setField(
                embeddingService,
                "minimumEmbeddingMagnitude",
                0.0
        );

        when(embeddingModel.embed("Configuration test"))
                .thenReturn(new float[]{0.3f, 0.4f});

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbedding(
                        "Configuration test"
                )
        );
    }

    @Test
    void shouldValidateNormalizedVectorMagnitude() {
        ReflectionTestUtils.setField(
                embeddingService,
                "normalizationEnabled",
                true
        );

        ReflectionTestUtils.setField(
                embeddingService,
                "normalizedMagnitudeTolerance",
                0.001
        );

        when(embeddingModel.embed("Normalized quality test"))
                .thenReturn(new float[]{3.0f, 4.0f});

        float[] result = embeddingService.generateEmbedding(
                "Normalized quality test"
        );

        double magnitude = Math.sqrt(
                result[0] * result[0] + result[1] * result[1]
        );

        assertEquals(1.0, magnitude, 0.001);
    }

    // =========================================================
    // RESTORED REGRESSION TESTS
    // =========================================================

    @Test
    void shouldRejectEmptyEmbeddingResponse() {
        when(embeddingModel.embed("Empty response test"))
                .thenReturn(new float[0]);

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbedding(
                        "Empty response test"
                )
        );
    }

    @Test
    void shouldRejectBlankTextInsideBatch() {
        List<String> texts = List.of("Valid text", "   ");

        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingService.generateEmbeddings(texts)
        );
    }

    @Test
    void shouldRejectNullEmbeddingBatchResponse() {
        List<String> texts = List.of("First text", "Second text");

        when(embeddingModel.embed(texts))
                .thenReturn(null);

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbeddings(texts)
        );
    }

    @Test
    void shouldRejectIncorrectEmbeddingBatchSize() {
        List<String> texts = List.of(
                "First text",
                "Second text"
        );

        when(embeddingModel.embed(texts))
                .thenReturn(List.of(
                        new float[]{0.1f, 0.2f}
                ));

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbeddings(texts)
        );
    }

    @Test
    void shouldRejectEmptyVectorInsideBatch() {
        List<String> texts = List.of(
                "Valid vector",
                "Empty vector"
        );

        when(embeddingModel.embed(texts))
                .thenReturn(List.of(
                        new float[]{0.1f, 0.2f},
                        new float[0]
                ));

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbeddings(texts)
        );
    }

    @Test
    void shouldRejectInvalidNumericValueInsideBatch() {
        List<String> texts = List.of(
                "Valid vector",
                "Invalid vector"
        );

        when(embeddingModel.embed(texts))
                .thenReturn(List.of(
                        new float[]{0.1f, 0.2f},
                        new float[]{Float.NaN, 0.3f}
                ));

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbeddings(texts)
        );
    }

    @Test
    void shouldRejectDisallowedModelForBatchGeneration() {
        List<String> texts = List.of(
                "First text",
                "Second text"
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingService.generateEmbeddings(
                        texts,
                        "unsupported-model"
                )
        );

        verify(embeddingModel, never())
                .call(any(EmbeddingRequest.class));
    }

    @Test
    void shouldRejectIncorrectAlternateModelBatchSize() {
        List<String> texts = List.of(
                "First alternate",
                "Second alternate"
        );

        when(embeddingModel.call(any(EmbeddingRequest.class)))
                .thenReturn(mockResponse(
                        new float[]{0.1f, 0.2f}
                ));

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbeddings(
                        texts,
                        "all-minilm"
                )
        );
    }

    @Test
    void shouldHandleAlternateModelGenerationException() {
        when(embeddingModel.call(any(EmbeddingRequest.class)))
                .thenThrow(
                        new RuntimeException("Alternate model unavailable")
                );

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbedding(
                        "Alternate failure test",
                        "all-minilm"
                )
        );
    }

    @Test
    void shouldHandleAlternateModelBatchGenerationException() {
        List<String> texts = List.of(
                "First alternate",
                "Second alternate"
        );

        when(embeddingModel.call(any(EmbeddingRequest.class)))
                .thenThrow(
                        new RuntimeException("Alternate batch unavailable")
                );

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbeddings(
                        texts,
                        "all-minilm"
                )
        );
    }

    @Test
    void shouldPreprocessEveryTextInBatchGeneration() {
        List<String> originalTexts = List.of(
                "  First    text  ",
                "Second\r\ntext"
        );

        List<String> processedTexts = List.of(
                "First text",
                "Second\ntext"
        );

        when(embeddingModel.embed(processedTexts))
                .thenReturn(List.of(
                        new float[]{0.1f, 0.2f},
                        new float[]{0.3f, 0.4f}
                ));

        List<float[]> result =
                embeddingService.generateEmbeddings(originalTexts);

        assertEquals(2, result.size());

        verify(embeddingModel, times(1))
                .embed(processedTexts);
    }

    @Test
    void shouldEmbedDuplicateBatchTextsOnlyOnce() {
        List<String> inputTexts = List.of(
                "Duplicate text",
                "Other text",
                "Duplicate text"
        );

        List<String> uniqueTexts = List.of(
                "Duplicate text",
                "Other text"
        );

        float[] duplicateEmbedding = {0.1f, 0.2f};
        float[] otherEmbedding = {0.3f, 0.4f};

        when(embeddingModel.embed(uniqueTexts))
                .thenReturn(List.of(
                        duplicateEmbedding,
                        otherEmbedding
                ));

        List<float[]> result =
                embeddingService.generateEmbeddings(inputTexts);

        assertEquals(3, result.size());
        assertArrayEquals(duplicateEmbedding, result.get(0));
        assertArrayEquals(otherEmbedding, result.get(1));
        assertArrayEquals(duplicateEmbedding, result.get(2));

        verify(embeddingModel, times(1)).embed(uniqueTexts);
    }
    @Test
    void shouldPreserveUnicodeAndMeaningfulPunctuation() {
        String originalText =
                "  Caf\u00e9 \u2014 Java & Spring Boot!  ";
        String processedText =
                "Caf\u00e9 \u2014 Java & Spring Boot!";

        when(embeddingModel.embed(processedText))
                .thenReturn(new float[]{0.1f, 0.2f});

        float[] result =
                embeddingService.generateEmbedding(originalText);

        assertArrayEquals(
                new float[]{0.1f, 0.2f},
                result
        );

        verify(embeddingModel, times(1))
                .embed(processedText);
    }


    @Test
    void shouldMeasureRepeatedEmbeddingCacheHits() {
        float[] expected = {0.3f, 0.4f};
        String text = "Repeated cache performance benchmark";

        when(embeddingModel.embed(text)).thenReturn(expected);

        embeddingService.generateEmbedding(text);

        long startedAt = System.nanoTime();

        for (int i = 0; i < 1000; i++) {
            float[] result = embeddingService.generateEmbedding(text);
            assertArrayEquals(expected, result);
        }

        long elapsedNanos = System.nanoTime() - startedAt;

        verify(embeddingModel, times(1)).embed(text);
        assertEquals(1, embeddingMetrics.getSuccessfulRequests());
        assertEquals(1, embeddingMetrics.getGeneratedVectors());
        assertEquals(1000, embeddingMetrics.getCacheHits());

        double averageCacheHitMicros =
                elapsedNanos / 1000.0 / 1000.0;

        System.out.printf(
                "CACHE_BENCHMARK: iterations=1000, totalMs=%.3f, averageHitMicros=%.3f%n",
                elapsedNanos / 1_000_000.0,
                averageCacheHitMicros
        );
    }

    // =========================================================
    // ADDITIONAL COVERAGE: EXCEPTION HANDLING AND CACHE EDGES
    // =========================================================

    @Test
    void shouldRethrowIllegalArgumentExceptionFromDefaultModel() {
        when(embeddingModel.embed("Illegal argument test"))
                .thenThrow(new IllegalArgumentException("Invalid input"));

        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingService.generateEmbedding("Illegal argument test")
        );

        assertEquals(1, embeddingMetrics.getFailedRequests());
    }

    @Test
    void shouldRethrowIllegalArgumentExceptionFromSelectedModel() {
        when(embeddingModel.call(any(EmbeddingRequest.class)))
                .thenThrow(new IllegalArgumentException("Invalid model request"));

        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingService.generateEmbedding(
                        "Selected illegal argument test",
                        "all-minilm"
                )
        );

        assertEquals(1, embeddingMetrics.getFailedRequests());
    }

    @Test
    void shouldRejectSelectedModelResponseWithNullResults() {
        EmbeddingResponse response = mock(EmbeddingResponse.class);

        when(response.getResults()).thenReturn(null);
        when(embeddingModel.call(any(EmbeddingRequest.class)))
                .thenReturn(response);

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbedding(
                        "Null results test",
                        "all-minilm"
                )
        );
    }

    @Test
    void shouldRejectSelectedModelResponseWithEmptyResults() {
        when(embeddingModel.call(any(EmbeddingRequest.class)))
                .thenReturn(mockResponse());

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbedding(
                        "Empty results test",
                        "all-minilm"
                )
        );
    }

    @Test
    void shouldReuseCachedEmbeddingForSelectedModel() {
        String text = "Selected model cache hit";
        float[] expected = {0.3f, 0.4f};

        when(embeddingModel.call(any(EmbeddingRequest.class)))
                .thenReturn(mockResponse(expected));

        float[] first = embeddingService.generateEmbedding(
                text,
                "all-minilm"
        );

        float[] second = embeddingService.generateEmbedding(
                text,
                "all-minilm"
        );

        assertArrayEquals(expected, first);
        assertArrayEquals(expected, second);

        verify(embeddingModel, times(1))
                .call(any(EmbeddingRequest.class));

        assertEquals(1, embeddingMetrics.getCacheHits());
    }

    @Test
    void shouldNotCacheEmbeddingsWhenCachingIsDisabled() {
        String text = "Cache disabled test";

        ReflectionTestUtils.setField(
                embeddingService,
                "cacheEnabled",
                false
        );

        when(embeddingModel.embed(text))
                .thenReturn(
                        new float[]{0.1f, 0.2f},
                        new float[]{0.3f, 0.4f}
                );

        embeddingService.generateEmbedding(text);
        embeddingService.generateEmbedding(text);

        verify(embeddingModel, times(2)).embed(text);
    }

    @Test
    void shouldNotCacheEmbeddingsWhenMaximumCacheSizeIsZero() {
        String text = "Zero cache capacity test";

        ReflectionTestUtils.setField(
                embeddingService,
                "cacheMaxSize",
                0
        );

        when(embeddingModel.embed(text))
                .thenReturn(
                        new float[]{0.1f, 0.2f},
                        new float[]{0.3f, 0.4f}
                );

        embeddingService.generateEmbedding(text);
        embeddingService.generateEmbedding(text);

        verify(embeddingModel, times(2)).embed(text);
    }

    @Test
    void shouldEvictOldestEmbeddingWhenCacheExceedsMaximumSize() {
        ReflectionTestUtils.setField(
                embeddingService,
                "cacheMaxSize",
                1
        );

        when(embeddingModel.embed("Eviction first"))
                .thenReturn(
                        new float[]{0.1f, 0.2f},
                        new float[]{0.5f, 0.6f}
                );

        when(embeddingModel.embed("Eviction second"))
                .thenReturn(new float[]{0.3f, 0.4f});

        embeddingService.generateEmbedding("Eviction first");
        embeddingService.generateEmbedding("Eviction second");
        embeddingService.generateEmbedding("Eviction first");

        verify(embeddingModel, times(2)).embed("Eviction first");
        verify(embeddingModel, times(1)).embed("Eviction second");
    }

    @Test
    void shouldRethrowIllegalArgumentExceptionFromDefaultBatchModel() {
        List<String> texts = List.of("Batch illegal argument test");

        when(embeddingModel.embed(texts))
                .thenThrow(new IllegalArgumentException("Invalid batch"));

        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingService.generateEmbeddings(texts)
        );
    }

    @Test
    void shouldRethrowIllegalArgumentExceptionFromSelectedBatchModel() {
        List<String> texts = List.of("Selected batch illegal argument");

        when(embeddingModel.call(any(EmbeddingRequest.class)))
                .thenThrow(new IllegalArgumentException("Invalid selected batch"));

        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingService.generateEmbeddings(
                        texts,
                        "all-minilm"
                )
        );
    }

    @Test
    void shouldRejectNegativeNormalizedMagnitudeTolerance() {
        ReflectionTestUtils.setField(
                embeddingService,
                "normalizationEnabled",
                true
        );

        ReflectionTestUtils.setField(
                embeddingService,
                "normalizedMagnitudeTolerance",
                -0.001
        );

        when(embeddingModel.embed("Negative tolerance test"))
                .thenReturn(new float[]{3.0f, 4.0f});

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbedding(
                        "Negative tolerance test"
                )
        );
    }

    @Test
    void shouldRejectNonFiniteNormalizedMagnitudeTolerance() {
        ReflectionTestUtils.setField(
                embeddingService,
                "normalizationEnabled",
                true
        );

        ReflectionTestUtils.setField(
                embeddingService,
                "normalizedMagnitudeTolerance",
                Double.NaN
        );

        when(embeddingModel.embed("NaN tolerance test"))
                .thenReturn(new float[]{3.0f, 4.0f});

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbedding(
                        "NaN tolerance test"
                )
        );
    }

    @Test
    void shouldDelegateSelectedBatchWhenModelMatchesDefaultAndRejectInvalidModelResponses() {
        List<String> texts = List.of("One", "Two");
        when(embeddingModel.embed(texts)).thenReturn(List.of(
                new float[]{1.0f, 0.0f},
                new float[]{0.0f, 1.0f}
        ));

        List<float[]> result = embeddingService.generateEmbeddings(texts, "nomic-embed-text");
        assertEquals(2, result.size());
        verify(embeddingModel, times(1)).embed(texts);

        when(embeddingModel.call(any(EmbeddingRequest.class))).thenReturn(null);
        assertThrows(IllegalStateException.class,
                () -> embeddingService.generateEmbeddings(List.of("Three"), "all-minilm"));

        when(embeddingModel.call(any(EmbeddingRequest.class)))
                .thenReturn(new EmbeddingResponse(List.of()));
        assertThrows(IllegalStateException.class,
                () -> embeddingService.generateEmbeddings(List.of("Four"), "all-minilm"));

        ReflectionTestUtils.setField(embeddingService, "defaultModel", null);
        ReflectionTestUtils.setField(embeddingService, "allowedModelsCsv", null);
        assertThrows(IllegalStateException.class,
                () -> embeddingService.generateEmbedding("Text", ""));

        ReflectionTestUtils.setField(embeddingService, "defaultModel", "nomic-embed-text");
        ReflectionTestUtils.setField(embeddingService, "minimumEmbeddingMagnitude", 0.0);
        when(embeddingModel.embed("Min mag")).thenReturn(new float[]{1.0f, 0.0f});
        assertThrows(IllegalStateException.class,
                () -> embeddingService.generateEmbedding("Min mag"));

        ReflectionTestUtils.setField(embeddingService, "minimumEmbeddingMagnitude", 1.0E-12);
        ReflectionTestUtils.setField(embeddingService, "allowedModelsCsv", "nomic-embed-text,all-minilm");
        EmbeddingResponse nullResultsResponse = mock(EmbeddingResponse.class);
        when(nullResultsResponse.getResults()).thenReturn(null);
        when(embeddingModel.call(any(EmbeddingRequest.class))).thenReturn(nullResultsResponse);
        assertThrows(IllegalStateException.class,
                () -> embeddingService.generateEmbeddings(List.of("Null results"), "all-minilm"));

        ReflectionTestUtils.setField(embeddingService, "allowedModelsCsv", "nomic-embed-text, , all-minilm");
        when(embeddingModel.call(any(EmbeddingRequest.class)))
                .thenReturn(mockResponse(new float[]{1.0f, 0.0f}));
        assertNotNull(embeddingService.generateEmbedding("With blank entry", "all-minilm"));

        ReflectionTestUtils.setField(embeddingService, "allowedModelsCsv", null);
        assertThrows(IllegalArgumentException.class,
                () -> embeddingService.generateEmbedding("Disallowed", "all-minilm"));
    }
}
