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
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RagServiceRerankingTest {

    @Mock
    private VectorStoreService vectorStoreService;

    @Mock
    private ChatModel chatModel;

    @Mock
    private RerankingService rerankingService;

    private RagService ragService;
    private List<Document> candidates;

    @BeforeEach
    void setUp() {
        ragService = new RagService(
                vectorStoreService, chatModel, null, rerankingService);

        candidates = IntStream.rangeClosed(1, 15)
                .mapToObj(i -> new Document(
                        "doc-" + i,
                        "Document content " + i,
                        Map.of("source", "doc-" + i + ".txt")))
                .toList();

        when(chatModel.call(any(Prompt.class))).thenReturn(
                new ChatResponse(List.of(
                        new Generation(new AssistantMessage("Grounded answer.")))));
    }

    @Test
    void shouldRetrieveThreeTimesTopKBeforeReranking() {
        Document selected = candidates.get(1);
        when(vectorStoreService.searchSimilarText("Question?", 15, 0.0))
                .thenReturn(candidates);
        when(rerankingService.rerank("Question?", candidates, 5))
                .thenReturn(List.of(selected));

        RagResponse response = ragService.askQuestion("Question?", 5, 0.0);

        verify(vectorStoreService).searchSimilarText("Question?", 15, 0.0);
        verify(rerankingService).rerank("Question?", candidates, 5);
        assertEquals(1, response.retrievedDocuments());
    }

    @Test
    void shouldCapRerankingCandidatesAtSixty() {
        List<Document> manyCandidates = IntStream.rangeClosed(1, 60)
                .mapToObj(i -> new Document(
                        "doc-" + i, "Content " + i, Map.of("source", "doc-" + i)))
                .toList();

        when(vectorStoreService.searchSimilarText("Question?", 60, 0.0))
                .thenReturn(manyCandidates);
        when(rerankingService.rerank("Question?", manyCandidates, 20))
                .thenReturn(manyCandidates.subList(0, 20));

        ragService.askQuestion("Question?", 20, 0.0);

        verify(vectorStoreService).searchSimilarText("Question?", 60, 0.0);
        verify(rerankingService).rerank("Question?", manyCandidates, 20);
    }

    @Test
    void shouldSkipRerankingWhenDisabled() {
        ReflectionTestUtils.setField(ragService, "rerankingEnabled", false);

        when(vectorStoreService.searchSimilarText("Question?", 5, 0.0))
                .thenReturn(candidates.subList(0, 5));

        ragService.askQuestion("Question?", 5, 0.0);

        verify(vectorStoreService).searchSimilarText("Question?", 5, 0.0);
        verifyNoInteractions(rerankingService);
    }
}