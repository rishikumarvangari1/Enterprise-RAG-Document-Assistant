
package com.enterprise.embeddingvectordatabase.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.embedding.EmbeddingModel;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
}
