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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RagServiceMmrTest {

    @Mock
    private VectorStoreService vectorStoreService;

    @Mock
    private ChatModel chatModel;

    @Mock
    private MmrRetrievalService mmrRetrievalService;

    private RagService ragService;
    private List<Document> candidates;

    @BeforeEach
    void setUp() {
        ragService = new RagService(
                vectorStoreService,
                chatModel,
                null,
                null,
                mmrRetrievalService
        );

        candidates = List.of(
                new Document("doc-1", "First candidate", Map.of()),
                new Document("doc-2", "Second candidate", Map.of()),
                new Document("doc-3", "Third candidate", Map.of())
        );

        when(chatModel.call(any(Prompt.class))).thenReturn(
                new ChatResponse(List.of(
                        new Generation(
                                new AssistantMessage("Grounded answer.")
                        )
                ))
        );
    }

    @Test
    void shouldExpandCandidatesAndApplyMmr() {
        List<Document> selected = candidates.subList(0, 1);

        when(vectorStoreService.searchSimilarText("Question?", 3, 0.0))
                .thenReturn(candidates);

        when(mmrRetrievalService.selectDiversified(
                "Question?", candidates, 1, 0.7))
                .thenReturn(selected);

        RagResponse response = ragService.askQuestion(
                "Question?", 1, 0.0);

        verify(vectorStoreService).searchSimilarText("Question?", 3, 0.0);

        verify(mmrRetrievalService).selectDiversified(
                "Question?", candidates, 1, 0.7);

        assertEquals(1, response.retrievedDocuments());
    }

    @Test
    void shouldFallBackToVectorCandidatesWhenMmrFails() {
        when(vectorStoreService.searchSimilarText("Question?", 3, 0.0))
                .thenReturn(candidates);

        when(mmrRetrievalService.selectDiversified(
                anyString(), anyList(), anyInt(), anyDouble()))
                .thenThrow(new IllegalStateException("Embedding unavailable"));

        RagResponse response = ragService.askQuestion(
                "Question?", 1, 0.0);

        assertEquals(1, response.retrievedDocuments());
        verify(chatModel).call(any(Prompt.class));
    }

    @Test
    void shouldNotInvokeMmrWhenDisabled() {
        org.springframework.test.util.ReflectionTestUtils.setField(
                ragService, "mmrEnabled", false);

        when(vectorStoreService.searchSimilarText("Question?", 1, 0.0))
                .thenReturn(candidates);

        RagResponse response = ragService.askQuestion(
                "Question?", 1, 0.0);

        assertEquals(1, response.retrievedDocuments());
        verifyNoInteractions(mmrRetrievalService);
        verify(vectorStoreService).searchSimilarText(
                "Question?", 1, 0.0);
    }
}