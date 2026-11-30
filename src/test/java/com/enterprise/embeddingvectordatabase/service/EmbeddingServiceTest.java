
package com.enterprise.embeddingvectordatabase.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.embedding.EmbeddingModel;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmbeddingServiceTest {

    @Mock
    private EmbeddingModel embeddingModel;

    @InjectMocks
    private EmbeddingService embeddingService;

    @Test
    void shouldGenerateEmbeddingSuccessfully() {

        String input = "Enterprise RAG Document Assistant";
        float[] expectedEmbedding = {0.1f, 0.2f, 0.3f};

        when(embeddingModel.embed(input))
                .thenReturn(expectedEmbedding);

        float[] actualEmbedding =
                embeddingService.generateEmbedding(input);

        assertArrayEquals(expectedEmbedding, actualEmbedding);
        verify(embeddingModel).embed(input);
    }

    @Test
    void shouldRejectNullInput() {
        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingService.generateEmbedding(null)
        );
    }

    @Test
    void shouldRejectEmptyInput() {
        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingService.generateEmbedding("")
        );
    }

    @Test
    void shouldRejectBlankInput() {
        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingService.generateEmbedding("   ")
        );
    }

    @Test
    void shouldRejectNullEmbeddingResponse() {

        String input = "Enterprise RAG";
        when(embeddingModel.embed(input)).thenReturn(null);

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbedding(input)
        );
    }

    @Test
    void shouldRejectEmptyEmbeddingResponse() {

        String input = "Enterprise RAG";
        when(embeddingModel.embed(input)).thenReturn(new float[0]);

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbedding(input)
        );
    }

    @Test
    void shouldGenerateEmbeddingsForMultipleTexts() {

        List<String> texts = List.of(
                "Enterprise RAG",
                "Vector Database",
                "Embedding Generation"
        );

        List<float[]> expectedEmbeddings = List.of(
                new float[]{0.1f, 0.2f},
                new float[]{0.3f, 0.4f},
                new float[]{0.5f, 0.6f}
        );

        when(embeddingModel.embed(texts))
                .thenReturn(expectedEmbeddings);

        List<float[]> actualEmbeddings =
                embeddingService.generateEmbeddings(texts);

        assertEquals(3, actualEmbeddings.size());

        for (int i = 0; i < expectedEmbeddings.size(); i++) {
            assertArrayEquals(
                    expectedEmbeddings.get(i),
                    actualEmbeddings.get(i)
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
    }

    @Test
    void shouldRejectEmptyBatchInput() {
        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingService.generateEmbeddings(List.of())
        );
    }

    @Test
    void shouldRejectBlankTextInsideBatch() {

        List<String> texts = List.of(
                "Valid text",
                "   "
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingService.generateEmbeddings(texts)
        );
    }

    @Test
    void shouldRejectNullEmbeddingBatchResponse() {

        List<String> texts = List.of("Enterprise RAG");
        when(embeddingModel.embed(texts)).thenReturn(null);

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbeddings(texts)
        );
    }

    @Test
    void shouldRejectIncorrectEmbeddingBatchSize() {

        List<String> texts = List.of("Text one", "Text two");

        when(embeddingModel.embed(texts))
                .thenReturn(List.of(new float[]{0.1f, 0.2f}));

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbeddings(texts)
        );
    }

    @Test
    void shouldRejectEmptyVectorInsideBatch() {

        List<String> texts = List.of("Enterprise RAG");

        when(embeddingModel.embed(texts))
                .thenReturn(List.of(new float[0]));

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbeddings(texts)
        );
    }
}
