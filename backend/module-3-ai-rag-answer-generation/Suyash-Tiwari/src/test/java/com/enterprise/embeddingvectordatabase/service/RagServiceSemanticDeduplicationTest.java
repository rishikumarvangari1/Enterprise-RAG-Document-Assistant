package com.enterprise.embeddingvectordatabase.service;

import com.enterprise.embeddingvectordatabase.rag.RagResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(org.mockito.junit.jupiter.MockitoExtension.class)
class RagServiceSemanticDeduplicationTest {

    @org.mockito.Mock
    private VectorStoreService vectorStoreService;

    @org.mockito.Mock
    private ChatModel chatModel;

    @org.mockito.Mock
    private SemanticDuplicateFilteringService semanticDuplicateFilteringService;

    private RagService ragService;

    @BeforeEach
    void setUp() {
        ragService = new RagService(
                vectorStoreService,
                chatModel,
                null,
                null,
                null,
                semanticDuplicateFilteringService,
                null
        );

        ReflectionTestUtils.setField(
                ragService,
                "semanticDeduplicationEnabled",
                false
        );
    }

    @Test
    void shouldSkipSemanticDeduplicationWhenFeatureIsDisabled() {
        List<Document> candidates = List.of(
                new Document("doc-1", "First candidate content", Map.of()),
                new Document("doc-2", "Second candidate content", Map.of())
        );

        when(vectorStoreService.searchSimilarText("Question?", 1, 0.0))
                .thenReturn(candidates);

        when(chatModel.call(any(Prompt.class))).thenReturn(
                new ChatResponse(List.of(
                        new Generation(new AssistantMessage("Supported answer"))
                ))
        );

        RagResponse response = ragService.askQuestion(
                "Question?",
                1,
                0.0
        );

        assertTrue(response.success());
        assertEquals(1, response.retrievedDocuments());

        verify(vectorStoreService).searchSimilarText(
                "Question?",
                1,
                0.0
        );

        verifyNoInteractions(semanticDuplicateFilteringService);
        verify(chatModel).call(any(Prompt.class));
    }
}