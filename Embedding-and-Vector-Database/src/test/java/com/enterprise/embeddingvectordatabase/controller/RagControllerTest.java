package com.enterprise.embeddingvectordatabase.controller;

import com.enterprise.embeddingvectordatabase.rag.RagResponse;
import com.enterprise.embeddingvectordatabase.service.RagService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RagControllerTest {

    @Mock
    private RagService ragService;

    private RagController ragController;

    @BeforeEach
    void setUp() {
        ragController = new RagController(ragService);
    }

    @Test
    void shouldDelegateQuestionWithDefaults() {
        RagResponse expected = new RagResponse(true, "What is RAG?", "Retrieval-Augmented Generation", 1, List.of());
        when(ragService.askQuestion("What is RAG?", 5, 0.0)).thenReturn(expected);

        RagResponse actual = ragController.askQuestion(Map.of("question", "What is RAG?"));

        assertEquals(expected, actual);
        verify(ragService).askQuestion("What is RAG?", 5, 0.0);
    }

    @Test
    void shouldDelegateProvidedSimilarityThreshold() {
        RagResponse expected = new RagResponse(true, "What is RAG?", "Answer", 1, List.of());
        when(ragService.askQuestion("What is RAG?", 5, 0.75)).thenReturn(expected);

        RagResponse actual = ragController.askQuestion(
                Map.of("question", "What is RAG?", "similarityThreshold", 0.75));

        assertEquals(expected, actual);
        verify(ragService).askQuestion("What is RAG?", 5, 0.75);
    }

    @Test
    void shouldAcceptQueryAlias() {
        RagResponse expected = new RagResponse(true, "What is RAG?", "Answer", 1, List.of());
        when(ragService.askQuestion("What is RAG?", 5, 0.0)).thenReturn(expected);

        RagResponse actual = ragController.askQuestion(Map.of("query", "What is RAG?"));

        assertEquals(expected, actual);
        verify(ragService).askQuestion("What is RAG?", 5, 0.0);
    }

    @Test
    void shouldForwardConversationContext() {
        RagResponse expected = new RagResponse(true, "What about its benefits?", "Answer", 1, List.of());
        when(ragService.askQuestion(
                "What about its benefits?", 5, 0.0, null, "Previous discussion about RAG"))
                .thenReturn(expected);

        RagResponse actual = ragController.askQuestion(Map.of(
                "question", "What about its benefits?",
                "context", "Previous discussion about RAG"));

        assertEquals(expected, actual);
        verify(ragService).askQuestion(
                "What about its benefits?", 5, 0.0, null, "Previous discussion about RAG");
    }

    @Test
    void shouldForwardCollectionId() {
        RagResponse expected = new RagResponse(true, "Explain RAG", "Answer", 1, List.of());
        when(ragService.askQuestion("Explain RAG", 5, 0.0, 12L)).thenReturn(expected);

        RagResponse actual = ragController.askQuestion(Map.of(
                "question", "Explain RAG",
                "collectionId", 12));

        assertEquals(expected, actual);
        verify(ragService).askQuestion("Explain RAG", 5, 0.0, 12L);
    }

    @Test
    void shouldForwardCollectionIdAndConversationContext() {
        RagResponse expected = new RagResponse(true, "Explain RAG", "Answer", 1, List.of());
        when(ragService.askQuestion(
                "Explain RAG", 5, 0.0, 12L, "Earlier context")).thenReturn(expected);

        RagResponse actual = ragController.askQuestion(Map.of(
                "question", "Explain RAG",
                "collectionId", 12,
                "context", "Earlier context"));

        assertEquals(expected, actual);
        verify(ragService).askQuestion(
                "Explain RAG", 5, 0.0, 12L, "Earlier context");
    }

    @Test
    void shouldRejectSimilarityThresholdAboveMaximum() {
        assertThrows(IllegalArgumentException.class,
                () -> ragController.askQuestion(
                        Map.of("question", "Hi", "similarityThreshold", 1.1)));
    }

    @Test
    void shouldRejectNegativeSimilarityThreshold() {
        assertThrows(IllegalArgumentException.class,
                () -> ragController.askQuestion(
                        Map.of("question", "Hi", "similarityThreshold", -0.1)));
    }

    @Test
    void shouldRejectNaNSimilarityThreshold() {
        assertThrows(IllegalArgumentException.class,
                () -> ragController.askQuestion(
                        Map.of("question", "Hi", "similarityThreshold", Double.NaN)));
    }

    @Test
    void shouldRejectInfiniteSimilarityThreshold() {
        assertThrows(IllegalArgumentException.class,
                () -> ragController.askQuestion(
                        Map.of("question", "Hi", "similarityThreshold", Double.POSITIVE_INFINITY)));
    }

    @Test
    void shouldRejectNonStringQuestion() {
        assertThrows(IllegalArgumentException.class,
                () -> ragController.askQuestion(Map.of("question", 123)));
    }

    @Test
    void shouldRejectNonNumericTopK() {
        assertThrows(IllegalArgumentException.class,
                () -> ragController.askQuestion(Map.of("question", "Hi", "topK", "five")));
    }

    @Test
    void shouldRejectFractionalTopK() {
        assertThrows(IllegalArgumentException.class,
                () -> ragController.askQuestion(Map.of("question", "Hi", "topK", 5.5)));
    }

    @Test
    void shouldRejectNonStringContext() {
        assertThrows(IllegalArgumentException.class,
                () -> ragController.askQuestion(Map.of("question", "Hi", "context", 123)));
    }

    @Test
    void shouldRejectZeroCollectionId() {
        assertThrows(IllegalArgumentException.class,
                () -> ragController.askQuestion(Map.of("question", "Hi", "collectionId", 0)));
    }

    @Test
    void shouldRejectNegativeCollectionId() {
        assertThrows(IllegalArgumentException.class,
                () -> ragController.askQuestion(Map.of("question", "Hi", "collectionId", -1)));
    }

    @Test
    void shouldRejectFractionalCollectionId() {
        assertThrows(IllegalArgumentException.class,
                () -> ragController.askQuestion(Map.of("question", "Hi", "collectionId", 1.5)));
    }

    @Test
    void shouldRejectNonNumericCollectionId() {
        assertThrows(IllegalArgumentException.class,
                () -> ragController.askQuestion(Map.of("question", "Hi", "collectionId", "12")));
    }
}
