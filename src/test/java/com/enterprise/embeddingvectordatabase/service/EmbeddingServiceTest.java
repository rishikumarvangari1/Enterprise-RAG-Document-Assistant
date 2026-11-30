
package com.enterprise.embeddingvectordatabase.service;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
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
    }

    // 1. Successful single embedding generation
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

    // 2. Reject null input
    @Test
    void shouldRejectNullInput() {

        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingService.generateEmbedding(null)
        );

        verifyNoInteractions(embeddingModel);
    }

    // 3. Reject empty input
    @Test
    void shouldRejectEmptyInput() {

        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingService.generateEmbedding("")
        );

        verifyNoInteractions(embeddingModel);
    }

    // 4. Reject blank input
    @Test
    void shouldRejectBlankInput() {

        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingService.generateEmbedding("   ")
        );

        verifyNoInteractions(embeddingModel);
    }

    // 5. Reject null embedding response
    @Test
    void shouldRejectNullEmbeddingResponse() {

        when(embeddingModel.embed("Hello"))
                .thenReturn(null);

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbedding("Hello")
        );
    }

    // 6. Reject empty embedding response
    @Test
    void shouldRejectEmptyEmbeddingResponse() {

        when(embeddingModel.embed("Hello"))
                .thenReturn(new float[0]);

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbedding("Hello")
        );
    }

    // 7. Successful batch embedding generation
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

    // 8. Reject null batch input
    @Test
    void shouldRejectNullBatchInput() {

        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingService.generateEmbeddings(null)
        );

        verifyNoInteractions(embeddingModel);
    }

    // 9. Reject empty batch input
    @Test
    void shouldRejectEmptyBatchInput() {

        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingService.generateEmbeddings(List.of())
        );

        verifyNoInteractions(embeddingModel);
    }

    // 10. Reject blank text inside batch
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

    // 11. Reject null batch embedding response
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

    // 12. Reject incorrect batch response size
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

    // 13. Reject empty vector inside batch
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

    // 14. Reject incorrect single embedding dimensions
    @Test
    void shouldRejectIncorrectEmbeddingDimensions() {

        when(embeddingModel.embed("Hello"))
                .thenReturn(new float[]{0.1f, 0.2f, 0.3f});

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbedding("Hello")
        );
    }

    // 15. Reject incorrect batch embedding dimensions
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

    // 16. Reject NaN embedding value
    @Test
    void shouldRejectNaNEmbeddingValue() {

        when(embeddingModel.embed("Hello"))
                .thenReturn(new float[]{0.1f, Float.NaN});

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbedding("Hello")
        );
    }

    // 17. Reject positive infinity
    @Test
    void shouldRejectPositiveInfinityEmbeddingValue() {

        when(embeddingModel.embed("Hello"))
                .thenReturn(new float[]{0.1f, Float.POSITIVE_INFINITY});

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbedding("Hello")
        );
    }

    // 18. Reject negative infinity
    @Test
    void shouldRejectNegativeInfinityEmbeddingValue() {

        when(embeddingModel.embed("Hello"))
                .thenReturn(new float[]{0.1f, Float.NEGATIVE_INFINITY});

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbedding("Hello")
        );
    }

    // 19. Reject non-positive expected dimensions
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

    // 20. Reject invalid numeric value inside batch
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

    // 21. Handle single embedding model exception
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

    // 22. Handle batch embedding model exception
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
}
