package com.enterprise.embeddingvectordatabase.service;

import com.enterprise.embeddingvectordatabase.collection.DocumentCollectionService;
import com.enterprise.embeddingvectordatabase.monitoring.RetrievalMetrics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class RagServiceChatGenerationMetricsTest {

    private VectorStoreService vectorStore;
    private ChatModel chatModel;
    private RetrievalMetrics metrics;
    private RagService ragService;

    @BeforeEach
    void setUp() {
        vectorStore = mock(VectorStoreService.class);
        chatModel = mock(ChatModel.class);
        metrics = new RetrievalMetrics();

        ragService = new RagService(
                vectorStore,
                chatModel,
                mock(DocumentCollectionService.class),
                mock(RerankingService.class),
                mock(MmrRetrievalService.class),
                mock(SemanticDuplicateFilteringService.class),
                metrics
        );

        ReflectionTestUtils.setField(ragService, "semanticDeduplicationEnabled", false);
        ReflectionTestUtils.setField(ragService, "mmrEnabled", false);
        ReflectionTestUtils.setField(ragService, "rerankingEnabled", false);

        when(vectorStore.searchSimilarText(anyString(), anyInt(), anyDouble()))
                .thenReturn(List.of(
                        new Document("metrics-doc", "Relevant test context",
                                Map.of("source", "test.txt"))
                ));
    }

    @Test
    void shouldRecordChatGenerationStageOnSuccess() {
        when(chatModel.call(any(Prompt.class))).thenReturn(
                new ChatResponse(List.of(
                        new Generation(new AssistantMessage("Grounded answer."))
                ))
        );

        var response = ragService.askQuestion("Question?", 1, 0.0);

        assertTrue(response.success());
        assertChatGenerationStageRecorded();
        assertEquals(1L, metrics.getSnapshot().get("successfulRequests"));
    }

    @Test
    void shouldRecordChatGenerationStageWhenChatModelFails() {
        when(chatModel.call(any(Prompt.class)))
                .thenThrow(new RuntimeException("Simulated chat failure"));

        assertThrows(
                IllegalStateException.class,
                () -> ragService.askQuestion("Question?", 1, 0.0)
        );

        assertChatGenerationStageRecorded();
        assertEquals(1L, metrics.getSnapshot().get("failedRequests"));
    }

    @SuppressWarnings("unchecked")
    private void assertChatGenerationStageRecorded() {
        Map<String, Object> stages =
                (Map<String, Object>) metrics.getSnapshot().get("stages");

        assertNotNull(stages);
        assertTrue(stages.containsKey("chatGeneration"));

        Map<String, Object> stage =
                (Map<String, Object>) stages.get("chatGeneration");

        assertEquals(1L, stage.get("calls"));
        assertTrue(((Number) stage.get("totalDurationNanos")).longValue() >= 0);
    }
}