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
    void shouldRejectNonStringQuestion() {
        assertThrows(IllegalArgumentException.class, () -> ragController.askQuestion(Map.of("question", 123)));
    }

    @Test
    void shouldRejectNonNumericTopK() {
        assertThrows(IllegalArgumentException.class,
                () -> ragController.askQuestion(Map.of("question", "Hi", "topK", "five")));
    }
}
