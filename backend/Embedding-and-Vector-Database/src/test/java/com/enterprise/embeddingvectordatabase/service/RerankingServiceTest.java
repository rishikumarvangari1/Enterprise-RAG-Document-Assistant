package com.enterprise.embeddingvectordatabase.service;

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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RerankingServiceTest {

    @Mock
    private ChatModel chatModel;

    private RerankingService rerankingService;
    private Document first;
    private Document second;
    private Document third;

    @BeforeEach
    void setUp() {
        rerankingService = new RerankingService(chatModel);
        first = new Document("doc-1", "General introduction.", Map.of("source", "first.txt"));
        second = new Document("doc-2", "Detailed vector search explanation.", Map.of("source", "second.txt"));
        third = new Document("doc-3", "Deployment instructions.", Map.of("source", "third.txt"));
    }

    @Test
    void shouldReorderDocumentsUsingModelRanking() {
        when(chatModel.call(any(Prompt.class))).thenReturn(response("ORDER: 2,1,3"));

        List<Document> result = rerankingService.rerank(
                "Explain vector search.", List.of(first, second, third), 2);

        assertEquals(List.of("doc-2", "doc-1"),
                result.stream().map(Document::getId).toList());
        verify(chatModel).call(any(Prompt.class));
    }

    @Test
    void shouldKeepOriginalOrderWhenRankingIsInvalid() {
        when(chatModel.call(any(Prompt.class))).thenReturn(response("I cannot rank these documents."));

        List<Document> result = rerankingService.rerank(
                "Explain vector search.", List.of(first, second, third), 2);

        assertEquals(List.of("doc-1", "doc-2"),
                result.stream().map(Document::getId).toList());
    }

    @Test
    void shouldKeepOriginalOrderWhenRankingContainsDuplicatePositions() {
        when(chatModel.call(any(Prompt.class))).thenReturn(response("ORDER: 2,2,1"));

        List<Document> result = rerankingService.rerank(
                "Explain vector search.", List.of(first, second, third), 3);

        assertEquals(List.of("doc-1", "doc-2", "doc-3"),
                result.stream().map(Document::getId).toList());
    }

    @Test
    void shouldKeepOriginalOrderWhenRankingContainsOutOfRangePosition() {
        when(chatModel.call(any(Prompt.class))).thenReturn(response("ORDER: 2,4,1"));

        List<Document> result = rerankingService.rerank(
                "Explain vector search.", List.of(first, second, third), 3);

        assertEquals(List.of("doc-1", "doc-2", "doc-3"),
                result.stream().map(Document::getId).toList());
    }

    @Test
    void shouldAppendOmittedCandidatesInOriginalOrderForPartialRanking() {
        when(chatModel.call(any(Prompt.class))).thenReturn(response("ORDER: 3,1"));

        List<Document> result = rerankingService.rerank(
                "Explain vector search.", List.of(first, second, third), 3);

        assertEquals(List.of("doc-3", "doc-1", "doc-2"),
                result.stream().map(Document::getId).toList());
    }

    @Test
    void shouldKeepOriginalOrderWhenModelFails() {
        when(chatModel.call(any(Prompt.class)))
                .thenThrow(new RuntimeException("Ollama unavailable"));

        List<Document> result = rerankingService.rerank(
                "Explain vector search.", List.of(first, second, third), 2);

        assertEquals(List.of("doc-1", "doc-2"),
                result.stream().map(Document::getId).toList());
    }

    @Test
    void shouldNotCallModelForSingleCandidate() {
        List<Document> result = rerankingService.rerank(
                "Explain vector search.", List.of(second), 1);

        assertEquals("doc-2", result.get(0).getId());
        verifyNoInteractions(chatModel);
    }

    @Test
    void shouldReturnEmptyListForEmptyCandidates() {
        assertTrue(rerankingService.rerank("Question?", List.of(), 5).isEmpty());
        verifyNoInteractions(chatModel);
    }

    @Test
    void shouldReturnEmptyListForNullCandidates() {
        assertTrue(rerankingService.rerank("Question?", null, 5).isEmpty());
        verifyNoInteractions(chatModel);
    }

    @Test
    void shouldRejectBlankQuestion() {
        assertThrows(IllegalArgumentException.class,
                () -> rerankingService.rerank("  ", List.of(first, second), 2));
        verifyNoInteractions(chatModel);
    }

    @Test
    void shouldRejectNullQuestion() {
        assertThrows(IllegalArgumentException.class,
                () -> rerankingService.rerank(null, List.of(first, second), 2));
        verifyNoInteractions(chatModel);
    }

    @Test
    void shouldRejectNonPositiveTopK() {
        assertThrows(IllegalArgumentException.class,
                () -> rerankingService.rerank("Question?", List.of(first, second), 0));
        verifyNoInteractions(chatModel);
    }

    @Test
    void shouldRejectNullDocumentInsideCandidates() {
        assertThrows(IllegalArgumentException.class,
                () -> rerankingService.rerank("Question?", java.util.Arrays.asList(first, null), 2));
        verifyNoInteractions(chatModel);
    }

    private ChatResponse response(String text) {
        return new ChatResponse(List.of(
                new Generation(new AssistantMessage(text))));
    }
}