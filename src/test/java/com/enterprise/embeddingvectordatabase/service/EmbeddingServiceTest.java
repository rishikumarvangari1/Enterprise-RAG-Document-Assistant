package com.enterprise.embeddingvectordatabase.service;

import java.util.Arrays;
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

    @BeforeEach
    void setUp() {

        ReflectionTestUtils.setField(
                embeddingService,
                "expectedDimensions",
                2
        );

        ReflectionTestUtils.setField(
                embeddingService,
                "defaultModel",
                "nomic-embed-text"
        );

        ReflectionTestUtils.setField(
                embeddingService,
                "allowedModelsCsv",
                "nomic-embed-text,all-minilm"
        );

        ReflectionTestUtils.setField(
                embeddingService,
                "cacheEnabled",
                true
        );

        ReflectionTestUtils.setField(
                embeddingService,
                "cacheMaxSize",
                1000
        );

        // Keep existing tests' original raw-vector expectations.
        // Feature 7 tests explicitly enable normalization.
        ReflectionTestUtils.setField(
                embeddingService,
                "normalizationEnabled",
                false
        );
    }

    // =========================================================
    // HELPER METHOD
    // =========================================================

    private EmbeddingResponse mockResponse(float[]... vectors) {

        List<Embedding> results = Arrays.stream(vectors)
                .map(vector -> {

                    Embedding embedding = mock(Embedding.class);

                    lenient().when(embedding.getOutput())
                            .thenReturn(vector);

                    return embedding;
                })
                .toList();

        EmbeddingResponse response = mock(EmbeddingResponse.class);

        when(response.getResults())
                .thenReturn(results);

        return response;
    }

    // =========================================================
    // 1-6: DEFAULT SINGLE EMBEDDING GENERATION
    // =========================================================

    @Test
    void shouldGenerateEmbeddingSuccessfully() {

        String text = "Hello world";
        float[] expectedEmbedding = {0.1f, 0.2f};

        when(embeddingModel.embed(text))
                .thenReturn(expectedEmbedding);

        float[] result = embeddingService.generateEmbedding(text);

        assertArrayEquals(expectedEmbedding, result);
        verify(embeddingModel).embed(text);
    }

    @Test
    void shouldRejectNullInput() {

        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingService.generateEmbedding(null)
        );

        verifyNoInteractions(embeddingModel);
    }

    @Test
    void shouldRejectEmptyInput() {

        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingService.generateEmbedding("")
        );

        verifyNoInteractions(embeddingModel);
    }

    @Test
    void shouldRejectBlankInput() {

        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingService.generateEmbedding("   ")
        );

        verifyNoInteractions(embeddingModel);
    }

    @Test
    void shouldRejectNullEmbeddingResponse() {

        when(embeddingModel.embed("Hello"))
                .thenReturn(null);

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbedding("Hello")
        );
    }

    @Test
    void shouldRejectEmptyEmbeddingResponse() {

        when(embeddingModel.embed("Hello"))
                .thenReturn(new float[0]);

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbedding("Hello")
        );
    }

    // =========================================================
    // 7-13: DEFAULT BATCH GENERATION
    // =========================================================

    @Test
    void shouldGenerateEmbeddingsForMultipleTexts() {

        List<String> texts = List.of(
                "Hello",
                "How are you?",
                "Java programming"
        );

        List<float[]> expectedEmbeddings = List.of(
                new float[]{0.1f, 0.2f},
                new float[]{0.3f, 0.4f},
                new float[]{0.5f, 0.6f}
        );

        when(embeddingModel.embed(texts))
                .thenReturn(expectedEmbeddings);

        List<float[]> result =
                embeddingService.generateEmbeddings(texts);

        assertEquals(3, result.size());

        for (int i = 0; i < expectedEmbeddings.size(); i++) {
            assertArrayEquals(
                    expectedEmbeddings.get(i),
                    result.get(i)
            );
        }

        verify(embeddingModel).embed(texts);
    }

    @Test
    void shouldRejectNullBatchInput() {

        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingService.generateEmbeddings(null)
        );

        verifyNoInteractions(embeddingModel);
    }

    @Test
    void shouldRejectEmptyBatchInput() {

        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingService.generateEmbeddings(List.of())
        );

        verifyNoInteractions(embeddingModel);
    }

    @Test
    void shouldRejectBlankTextInsideBatch() {

        List<String> texts = List.of(
                "Hello",
                "   ",
                "Java"
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingService.generateEmbeddings(texts)
        );

        verifyNoInteractions(embeddingModel);
    }

    @Test
    void shouldRejectNullEmbeddingBatchResponse() {

        List<String> texts = List.of("Hello", "Java");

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
                "Hello",
                "Java",
                "Spring Boot"
        );

        List<float[]> embeddings = List.of(
                new float[]{0.1f, 0.2f},
                new float[]{0.3f, 0.4f}
        );

        when(embeddingModel.embed(texts))
                .thenReturn(embeddings);

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbeddings(texts)
        );
    }

    @Test
    void shouldRejectEmptyVectorInsideBatch() {

        List<String> texts = List.of("Hello", "Java");

        List<float[]> embeddings = List.of(
                new float[]{0.1f, 0.2f},
                new float[0]
        );

        when(embeddingModel.embed(texts))
                .thenReturn(embeddings);

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbeddings(texts)
        );
    }

    // =========================================================
    // 14-20: DIMENSION AND NUMERIC VALIDATION
    // =========================================================

    @Test
    void shouldRejectIncorrectEmbeddingDimensions() {

        when(embeddingModel.embed("Hello"))
                .thenReturn(new float[]{0.1f, 0.2f, 0.3f});

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbedding("Hello")
        );
    }

    @Test
    void shouldRejectIncorrectBatchEmbeddingDimensions() {

        List<String> texts = List.of("Hello", "Java");

        List<float[]> embeddings = List.of(
                new float[]{0.1f, 0.2f},
                new float[]{0.3f, 0.4f, 0.5f}
        );

        when(embeddingModel.embed(texts))
                .thenReturn(embeddings);

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbeddings(texts)
        );
    }

    @Test
    void shouldRejectNaNEmbeddingValue() {

        when(embeddingModel.embed("Hello"))
                .thenReturn(new float[]{0.1f, Float.NaN});

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbedding("Hello")
        );
    }

    @Test
    void shouldRejectPositiveInfinityEmbeddingValue() {

        when(embeddingModel.embed("Hello"))
                .thenReturn(new float[]{0.1f, Float.POSITIVE_INFINITY});

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbedding("Hello")
        );
    }

    @Test
    void shouldRejectNegativeInfinityEmbeddingValue() {

        when(embeddingModel.embed("Hello"))
                .thenReturn(new float[]{0.1f, Float.NEGATIVE_INFINITY});

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbedding("Hello")
        );
    }

    @Test
    void shouldRejectNonPositiveExpectedDimensions() {

        ReflectionTestUtils.setField(
                embeddingService,
                "expectedDimensions",
                0
        );

        when(embeddingModel.embed("Hello"))
                .thenReturn(new float[]{0.1f, 0.2f});

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbedding("Hello")
        );
    }

    @Test
    void shouldRejectInvalidNumericValueInsideBatch() {

        List<String> texts = List.of("Hello", "Java");

        List<float[]> embeddings = List.of(
                new float[]{0.1f, 0.2f},
                new float[]{0.3f, Float.NaN}
        );

        when(embeddingModel.embed(texts))
                .thenReturn(embeddings);

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbeddings(texts)
        );
    }

    // =========================================================
    // 21-22: ERROR HANDLING
    // =========================================================

    @Test
    void shouldHandleEmbeddingModelException() {

        when(embeddingModel.embed("Hello"))
                .thenThrow(new RuntimeException("Model unavailable"));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbedding("Hello")
        );

        assertEquals(
                "Embedding generation failed",
                exception.getMessage()
        );

        assertNotNull(exception.getCause());

        assertEquals(
                "Model unavailable",
                exception.getCause().getMessage()
        );
    }

    @Test
    void shouldHandleBatchEmbeddingModelException() {

        List<String> texts = List.of("Hello", "Java");

        when(embeddingModel.embed(texts))
                .thenThrow(new RuntimeException("Batch model unavailable"));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbeddings(texts)
        );

        assertEquals(
                "Batch embedding generation failed",
                exception.getMessage()
        );

        assertNotNull(exception.getCause());

        assertEquals(
                "Batch model unavailable",
                exception.getCause().getMessage()
        );
    }

    // =========================================================
    // 23-31: MULTIPLE EMBEDDING MODEL SUPPORT
    // =========================================================

    @Test
    void shouldGenerateEmbeddingUsingAllowedAlternateModel() {

        String text = "Testing alternate embedding model";

        float[] expectedEmbedding = {0.3f, 0.7f};

        EmbeddingResponse response =
                mockResponse(expectedEmbedding);

        when(embeddingModel.call(any(EmbeddingRequest.class)))
                .thenReturn(response);

        float[] result = embeddingService.generateEmbedding(
                text,
                "all-minilm"
        );

        assertArrayEquals(expectedEmbedding, result);

        verify(embeddingModel).call(any(EmbeddingRequest.class));

        verify(embeddingModel, never()).embed(text);
    }

    @Test
    void shouldUseDefaultModelWhenSelectedModelIsNull() {

        String text = "Default model test";

        float[] expectedEmbedding = {0.1f, 0.2f};

        when(embeddingModel.embed(text))
                .thenReturn(expectedEmbedding);

        float[] result = embeddingService.generateEmbedding(
                text,
                null
        );

        assertArrayEquals(expectedEmbedding, result);

        verify(embeddingModel).embed(text);

        verify(embeddingModel, never())
                .call(any(EmbeddingRequest.class));
    }

    @Test
    void shouldRejectDisallowedEmbeddingModel() {

        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingService.generateEmbedding(
                        "Hello",
                        "unauthorized-model"
                )
        );

        verifyNoInteractions(embeddingModel);
    }

    @Test
    void shouldGenerateBatchEmbeddingsUsingAlternateModel() {

        List<String> texts = List.of(
                "First document",
                "Second document"
        );

        float[] first = {0.1f, 0.2f};
        float[] second = {0.3f, 0.4f};

        EmbeddingResponse response =
                mockResponse(first, second);

        when(embeddingModel.call(any(EmbeddingRequest.class)))
                .thenReturn(response);

        List<float[]> result = embeddingService.generateEmbeddings(
                texts,
                "all-minilm"
        );

        assertEquals(2, result.size());

        assertArrayEquals(first, result.get(0));
        assertArrayEquals(second, result.get(1));

        verify(embeddingModel).call(any(EmbeddingRequest.class));

        verify(embeddingModel, never()).embed(texts);
    }

    @Test
    void shouldRejectDisallowedModelForBatchGeneration() {

        List<String> texts = List.of("Hello", "Java");

        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingService.generateEmbeddings(
                        texts,
                        "unauthorized-model"
                )
        );

        verifyNoInteractions(embeddingModel);
    }

    @Test
    void shouldRejectIncorrectDimensionsFromAlternateModel() {

        EmbeddingResponse response = mockResponse(
                new float[]{0.1f, 0.2f, 0.3f}
        );

        when(embeddingModel.call(any(EmbeddingRequest.class)))
                .thenReturn(response);

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbedding(
                        "Hello",
                        "all-minilm"
                )
        );

        verify(embeddingModel).call(any(EmbeddingRequest.class));
    }

    @Test
    void shouldRejectIncorrectAlternateModelBatchSize() {

        List<String> texts = List.of(
                "First document",
                "Second document"
        );

        EmbeddingResponse response = mockResponse(
                new float[]{0.1f, 0.2f}
        );

        when(embeddingModel.call(any(EmbeddingRequest.class)))
                .thenReturn(response);

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbeddings(
                        texts,
                        "all-minilm"
                )
        );

        verify(embeddingModel).call(any(EmbeddingRequest.class));
    }

    @Test
    void shouldHandleAlternateModelGenerationException() {

        when(embeddingModel.call(any(EmbeddingRequest.class)))
                .thenThrow(new RuntimeException("Alternate model unavailable"));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbedding(
                        "Hello",
                        "all-minilm"
                )
        );

        assertEquals(
                "Embedding generation failed for selected model",
                exception.getMessage()
        );

        assertNotNull(exception.getCause());

        assertEquals(
                "Alternate model unavailable",
                exception.getCause().getMessage()
        );
    }

    @Test
    void shouldHandleAlternateModelBatchGenerationException() {

        List<String> texts = List.of("Hello", "Java");

        when(embeddingModel.call(any(EmbeddingRequest.class)))
                .thenThrow(new RuntimeException("Alternate batch unavailable"));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbeddings(
                        texts,
                        "all-minilm"
                )
        );

        assertEquals(
                "Batch embedding generation failed for selected model",
                exception.getMessage()
        );

        assertNotNull(exception.getCause());

        assertEquals(
                "Alternate batch unavailable",
                exception.getCause().getMessage()
        );
    }

    // =========================================================
    // 32-37: AUTOMATIC TEXT PREPROCESSING
    // =========================================================

    @Test
    void shouldNormalizeWhitespaceBeforeSingleEmbedding() {

        String originalText =
                "  Hello    world!  \r\n\r\n  Java\tProgramming  ";

        String cleanedText =
                "Hello world!\n\nJava Programming";

        float[] expected = {0.1f, 0.2f};

        when(embeddingModel.embed(cleanedText))
                .thenReturn(expected);

        float[] result =
                embeddingService.generateEmbedding(originalText);

        assertArrayEquals(expected, result);

        verify(embeddingModel).embed(cleanedText);
    }

    @Test
    void shouldNormalizeLineEndingsBeforeEmbedding() {

        String originalText =
                "First line\r\nSecond line\rThird line";

        String cleanedText =
                "First line\nSecond line\nThird line";

        float[] expected = {0.1f, 0.2f};

        when(embeddingModel.embed(cleanedText))
                .thenReturn(expected);

        float[] result =
                embeddingService.generateEmbedding(originalText);

        assertArrayEquals(expected, result);

        verify(embeddingModel).embed(cleanedText);
    }

    @Test
    void shouldRemoveControlCharactersBeforeEmbedding() {

        String originalText = "Hello\u0000 World\u0007!";
        String cleanedText = "Hello World!";

        float[] expected = {0.1f, 0.2f};

        when(embeddingModel.embed(cleanedText))
                .thenReturn(expected);

        float[] result =
                embeddingService.generateEmbedding(originalText);

        assertArrayEquals(expected, result);

        verify(embeddingModel).embed(cleanedText);
    }

    @Test
    void shouldPreprocessEveryTextInBatchGeneration() {

        List<String> originalTexts = List.of(
                "  First   document  ",
                "Second\t document\r\ncontent"
        );

        List<String> cleanedTexts = List.of(
                "First document",
                "Second document\ncontent"
        );

        List<float[]> expected = List.of(
                new float[]{0.1f, 0.2f},
                new float[]{0.3f, 0.4f}
        );

        when(embeddingModel.embed(cleanedTexts))
                .thenReturn(expected);

        List<float[]> result =
                embeddingService.generateEmbeddings(originalTexts);

        assertEquals(2, result.size());

        assertArrayEquals(expected.get(0), result.get(0));
        assertArrayEquals(expected.get(1), result.get(1));

        verify(embeddingModel).embed(cleanedTexts);
    }

    @Test
    void shouldPreserveUnicodeAndMeaningfulPunctuation() {

        String originalText =
                "  Café — Java & Spring Boot!  ";

        String cleanedText =
                "Café — Java & Spring Boot!";

        float[] expected = {0.1f, 0.2f};

        when(embeddingModel.embed(cleanedText))
                .thenReturn(expected);

        float[] result =
                embeddingService.generateEmbedding(originalText);

        assertArrayEquals(expected, result);

        verify(embeddingModel).embed(cleanedText);
    }

    @Test
    void shouldRejectTextContainingOnlyControlCharacters() {

        String text = "\u0000\u0007\u0001";

        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingService.generateEmbedding(text)
        );

        verifyNoInteractions(embeddingModel);
    }

    // =========================================================
    // 38-41: FEATURE 6 - EMBEDDING CACHE
    // =========================================================

    @Test
    void shouldReuseCachedEmbeddingForRepeatedText() {

        String text = "Cache test";
        float[] expected = {0.1f, 0.2f};

        when(embeddingModel.embed(text))
                .thenReturn(expected);

        float[] first =
                embeddingService.generateEmbedding(text);

        float[] second =
                embeddingService.generateEmbedding(text);

        assertArrayEquals(expected, first);
        assertArrayEquals(expected, second);

        verify(embeddingModel, times(1)).embed(text);
    }

    @Test
    void shouldReturnDefensiveCopyFromEmbeddingCache() {

        String text = "Defensive copy test";
        float[] expected = {0.1f, 0.2f};

        when(embeddingModel.embed(text))
                .thenReturn(expected);

        float[] first =
                embeddingService.generateEmbedding(text);

        first[0] = 99.0f;

        float[] second =
                embeddingService.generateEmbedding(text);

        assertArrayEquals(expected, second);

        verify(embeddingModel, times(1)).embed(text);
    }

    @Test
    void shouldCacheBatchEmbeddings() {

        List<String> texts = List.of(
                "First cache text",
                "Second cache text"
        );

        List<float[]> expected = List.of(
                new float[]{0.1f, 0.2f},
                new float[]{0.3f, 0.4f}
        );

        when(embeddingModel.embed(texts))
                .thenReturn(expected);

        List<float[]> first =
                embeddingService.generateEmbeddings(texts);

        List<float[]> second =
                embeddingService.generateEmbeddings(texts);

        assertEquals(2, first.size());
        assertEquals(2, second.size());

        assertArrayEquals(expected.get(0), second.get(0));
        assertArrayEquals(expected.get(1), second.get(1));

        verify(embeddingModel, times(1)).embed(texts);
    }

    @Test
    void shouldKeepDifferentModelsInSeparateCacheEntries() {

        String text = "Model-specific cache test";

        float[] defaultEmbedding = {0.1f, 0.2f};
        float[] alternateEmbedding = {0.3f, 0.4f};

        EmbeddingResponse alternateResponse =
                mockResponse(alternateEmbedding);

        when(embeddingModel.embed(text))
                .thenReturn(defaultEmbedding);

        when(embeddingModel.call(any(EmbeddingRequest.class)))
                .thenReturn(alternateResponse);

        float[] first =
                embeddingService.generateEmbedding(text);

        float[] second =
                embeddingService.generateEmbedding(text, "all-minilm");

        float[] third =
                embeddingService.generateEmbedding(text, "all-minilm");

        assertArrayEquals(defaultEmbedding, first);
        assertArrayEquals(alternateEmbedding, second);
        assertArrayEquals(alternateEmbedding, third);

        verify(embeddingModel, times(1)).embed(text);

        verify(embeddingModel, times(1))
                .call(any(EmbeddingRequest.class));
    }

    // =========================================================
    // 42-45: FEATURE 7 - EMBEDDING NORMALIZATION
    // =========================================================

    @Test
    void shouldNormalizeEmbeddingToUnitLength() {

        ReflectionTestUtils.setField(
                embeddingService,
                "normalizationEnabled",
                true
        );

        when(embeddingModel.embed("Normalization test"))
                .thenReturn(new float[]{3.0f, 4.0f});

        float[] result =
                embeddingService.generateEmbedding("Normalization test");

        assertEquals(0.6f, result[0], 0.0001f);
        assertEquals(0.8f, result[1], 0.0001f);

        double magnitude = Math.sqrt(
                result[0] * result[0] + result[1] * result[1]
        );

        assertEquals(1.0, magnitude, 0.0001);
    }

    @Test
    void shouldNormalizeBatchEmbeddings() {

        ReflectionTestUtils.setField(
                embeddingService,
                "normalizationEnabled",
                true
        );

        List<String> texts = List.of("First", "Second");

        List<float[]> embeddings = List.of(
                new float[]{3.0f, 4.0f},
                new float[]{0.0f, 5.0f}
        );

        when(embeddingModel.embed(texts))
                .thenReturn(embeddings);

        List<float[]> result =
                embeddingService.generateEmbeddings(texts);

        assertEquals(0.6f, result.get(0)[0], 0.0001f);
        assertEquals(0.8f, result.get(0)[1], 0.0001f);

        assertEquals(0.0f, result.get(1)[0], 0.0001f);
        assertEquals(1.0f, result.get(1)[1], 0.0001f);
    }

    @Test
    void shouldNormalizeAlternateModelEmbedding() {

        ReflectionTestUtils.setField(
                embeddingService,
                "normalizationEnabled",
                true
        );

        EmbeddingResponse response =
                mockResponse(new float[]{3.0f, 4.0f});

        when(embeddingModel.call(any(EmbeddingRequest.class)))
                .thenReturn(response);

        float[] result = embeddingService.generateEmbedding(
                "Alternate normalization test",
                "all-minilm"
        );

        assertEquals(0.6f, result[0], 0.0001f);
        assertEquals(0.8f, result[1], 0.0001f);
    }

    @Test
    void shouldRejectZeroVectorDuringNormalization() {

        ReflectionTestUtils.setField(
                embeddingService,
                "normalizationEnabled",
                true
        );

        when(embeddingModel.embed("Zero vector"))
                .thenReturn(new float[]{0.0f, 0.0f});

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbedding("Zero vector")
        );
    }
}