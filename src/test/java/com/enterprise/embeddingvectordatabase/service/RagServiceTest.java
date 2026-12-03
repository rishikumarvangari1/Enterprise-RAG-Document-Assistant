package com.enterprise.embeddingvectordatabase.service;

import com.enterprise.embeddingvectordatabase.rag.RagResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RagServiceTest {

    @Mock
    private VectorStoreService vectorStoreService;

    @Mock
    private ChatModel chatModel;

    private RagService ragService;

    @BeforeEach
    void setUp() {
        ragService = new RagService(vectorStoreService, chatModel);
    }

    @Test
    void shouldRejectBlankQuestion() {
        assertThrows(IllegalArgumentException.class, () -> ragService.askQuestion("  ", 5, 0.0));
        verifyNoInteractions(vectorStoreService, chatModel);
    }

    @Test
    void shouldRejectOutOfRangeTopK() {
        assertThrows(IllegalArgumentException.class, () -> ragService.askQuestion("What is RAG?", 21, 0.0));
        verifyNoInteractions(vectorStoreService, chatModel);
    }

    @Test
    void shouldReturnNoContextMessageWhenNoDocumentsFound() {
        when(vectorStoreService.searchSimilarText("What is RAG?", 5, 0.0)).thenReturn(List.of());

        RagResponse response = ragService.askQuestion("What is RAG?", 5, 0.0);

        assertTrue(response.success());
        assertEquals(0, response.retrievedDocuments());
        assertTrue(response.sources().isEmpty());
        verifyNoInteractions(chatModel);
    }

    @Test
    void shouldReturnGroundedAnswerWhenDocumentsAreFound() {
        Document doc = new Document("doc-1", "Spring AI integrates PGVector with Ollama.", Map.of("source", "guide.txt"));
        when(vectorStoreService.searchSimilarText("What does Spring AI integrate?", 5, 0.0))
                .thenReturn(List.of(doc));
        ChatResponse chatResponse = new ChatResponse(List.of(new Generation(new AssistantMessage("It integrates PGVector with Ollama."))));
        when(chatModel.call(any(Prompt.class))).thenReturn(chatResponse);

        RagResponse response = ragService.askQuestion("What does Spring AI integrate?", 5, 0.0);

        assertTrue(response.success());
        assertEquals("It integrates PGVector with Ollama.", response.answer());
        assertEquals(1, response.retrievedDocuments());
        assertEquals(1, response.sources().size());
    }

    @Test
    void shouldThrowIllegalStateExceptionWhenChatModelFails() {
        Document doc = new Document("doc-1", "Some context", Map.of("source", "guide.txt"));
        when(vectorStoreService.searchSimilarText("Question?", 5, 0.0)).thenReturn(List.of(doc));
        when(chatModel.call(any(Prompt.class))).thenThrow(new RuntimeException("402 Payment Required"));

        assertThrows(IllegalStateException.class, () -> ragService.askQuestion("Question?", 5, 0.0));
    }
}
