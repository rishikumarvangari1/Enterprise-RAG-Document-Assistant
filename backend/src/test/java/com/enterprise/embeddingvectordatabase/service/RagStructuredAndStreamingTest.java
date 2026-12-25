package com.enterprise.embeddingvectordatabase.service;

import com.enterprise.embeddingvectordatabase.rag.ExplicitContextChunk;
import com.enterprise.embeddingvectordatabase.rag.StructuredRagResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RagStructuredAndStreamingTest {

    @Mock
    private VectorStoreService vectorStoreService;

    @Mock
    private ChatModel chatModel;

    private RagService ragService;

    @BeforeEach
    void setUp() {
        lenient().when(chatModel.getOptions()).thenReturn(ChatOptions.builder().build());
        ragService = new RagService(vectorStoreService, chatModel);
    }

    @Test
    void askStructured_whenNoDocumentsFound_returnsNoContextResponse() {
        when(vectorStoreService.searchSimilarText("What is PTO?", 5, 0.0)).thenReturn(List.of());

        StructuredRagResponse response = ragService.askStructured("What is PTO?", 5, 0.0);

        assertTrue(response.success());
        assertFalse(response.foundInContext());
        assertEquals(0, response.retrievedDocuments());
        assertTrue(response.citations().isEmpty());
        assertEquals("NO_CONTEXT", response.citationIntegrity().status());
        verifyNoInteractions(chatModel);
    }

    @Test
    void askStructured_mapsJsonViaBeanOutputConverterAndValidatesCitations() {
        Document doc = new Document(
                "doc-1",
                "Interns receive 2 medical leave days per month.",
                Map.of("source", "leave_policy.pdf"));

        when(vectorStoreService.searchSimilarText("How many medical leaves?", 5, 0.0))
                .thenReturn(List.of(doc));

        String json = """
                {
                  "answer": "Interns receive 2 medical leave days per month [S1].",
                  "citedSourceIds": ["S1"],
                  "foundInContext": true,
                  "confidenceScore": 0.94
                }
                """;
        ChatResponse chatResponse = new ChatResponse(List.of(new Generation(new AssistantMessage(json))));
        when(chatModel.call(any(Prompt.class))).thenReturn(chatResponse);

        StructuredRagResponse response = ragService.askStructured("How many medical leaves?", 5, 0.0);

        assertTrue(response.success());
        assertTrue(response.foundInContext());
        assertEquals(0.94, response.confidenceScore());
        assertEquals(1, response.citations().size());
        assertEquals("S1", response.citations().get(0).sourceId());
        assertEquals("leave_policy.pdf", response.citations().get(0).sourceName());
        assertTrue(response.citationIntegrity().isValid());
        assertEquals(List.of("S1"), response.citationIntegrity().citedSourceIds());
    }

    @Test
    void askStructured_whenModelReturnsPlainText_fallsBackGracefully() {
        Document doc = new Document(
                "doc-2",
                "Core hours are 10 AM to 4 PM IST.",
                Map.of("source", "handbook.txt"));

        when(vectorStoreService.searchSimilarText("Core hours?", 5, 0.0))
                .thenReturn(List.of(doc));

        ChatResponse chatResponse = new ChatResponse(List.of(
                new Generation(new AssistantMessage("Core hours are 10 AM to 4 PM IST [S1]."))));
        when(chatModel.call(any(Prompt.class))).thenReturn(chatResponse);

        StructuredRagResponse response = ragService.askStructured("Core hours?", 5, 0.0);

        assertTrue(response.success());
        assertTrue(response.foundInContext());
        assertEquals("Core hours are 10 AM to 4 PM IST [S1].", response.answer());
        assertEquals(1, response.citations().size());
        assertTrue(response.citationIntegrity().isValid());
    }

    @Test
    void streamQuestion_streamsTokensUsingChatClientAndReturnsEmitter() {
        Document doc = new Document(
                "doc-3",
                "Spring AI supports RAG pipelines.",
                Map.of("source", "rag.md"));

        when(vectorStoreService.searchSimilarText("What does Spring AI support?", 5, 0.0))
                .thenReturn(List.of(doc));

        ChatResponse chunk1 = new ChatResponse(List.of(new Generation(new AssistantMessage("Spring AI "))));
        ChatResponse chunk2 = new ChatResponse(List.of(new Generation(new AssistantMessage("supports RAG [S1]."))));
        when(chatModel.stream(any(Prompt.class))).thenReturn(Flux.just(chunk1, chunk2));

        SseEmitter emitter = ragService.streamQuestion(
                "What does Spring AI support?", 5, 0.0, null, null);

        assertNotNull(emitter);
        verify(chatModel).stream(any(Prompt.class));
    }

    @Test
    void askStructured_parsesMarkdownFencedJsonAndPenalizesUnknownCitation() {
        Document doc = new Document(
                "doc-4",
                "Backups run every night at midnight UTC.",
                Map.of("source", "ops.pdf"));

        when(vectorStoreService.searchSimilarText("When do backups run?", 5, 0.0))
                .thenReturn(List.of(doc));

        String fencedJson = """
                ```json
                {
                  "answer": "Backups run nightly at midnight UTC [S9].",
                  "citedSourceIds": ["S1"],
                  "foundInContext": true,
                  "confidenceScore": 0.96
                }
                ```
                """;
        ChatResponse chatResponse = new ChatResponse(List.of(new Generation(new AssistantMessage(fencedJson))));
        when(chatModel.call(any(Prompt.class))).thenReturn(chatResponse);

        StructuredRagResponse response = ragService.askStructured("When do backups run?", 5, 0.0);

        assertTrue(response.foundInContext());
        assertEquals("UNKNOWN_SOURCE", response.citationIntegrity().status());
        assertTrue(response.confidenceScore() <= 0.55);
    }

    @Test
    void askStructured_reconcilesAbstentionAnswerWithModelFoundFlag() {
        Document doc = new Document(
                "doc-4b",
                "Only PTO rules are documented here.",
                Map.of("source", "hr.pdf"));

        when(vectorStoreService.searchSimilarText("What is the CEO bonus?", 5, 0.0))
                .thenReturn(List.of(doc));

        String misleadingJson = """
                {
                  "answer": "The CEO bonus is not mentioned in the provided documents.",
                  "citedSourceIds": ["S1"],
                  "foundInContext": true,
                  "confidenceScore": 0.89
                }
                """;
        ChatResponse chatResponse = new ChatResponse(List.of(new Generation(new AssistantMessage(misleadingJson))));
        when(chatModel.call(any(Prompt.class))).thenReturn(chatResponse);

        StructuredRagResponse response = ragService.askStructured("What is the CEO bonus?", 5, 0.0);

        assertFalse(response.foundInContext());
        assertEquals(0.0, response.confidenceScore());
        assertTrue(response.citations().isEmpty());
    }

    @Test
    void askWithExplicitContext_answersWithoutVectorStoreLookup() {
        String json = """
                {
                  "answer": "Deployment freezes begin December 20 [S1].",
                  "citedSourceIds": ["S1"],
                  "foundInContext": true,
                  "confidenceScore": 0.92
                }
                """;
        ChatResponse chatResponse = new ChatResponse(List.of(new Generation(new AssistantMessage(json))));
        when(chatModel.call(any(Prompt.class))).thenReturn(chatResponse);

        StructuredRagResponse response = ragService.askWithExplicitContext(
                "When do deployment freezes begin?",
                List.of(new ExplicitContextChunk("release-calendar.md", 2, "Deployment freezes begin December 20.", 0.95)),
                null
        );

        assertTrue(response.success());
        assertTrue(response.foundInContext());
        assertEquals(1, response.retrievedDocuments());
        assertEquals("VALID", response.citationIntegrity().status());
        assertEquals(2, response.citations().get(0).chunkIndex());
        verifyNoInteractions(vectorStoreService);
    }

    @Test
    void streamQuestion_withConversationContextUsesFollowupPrompt() {
        Document doc = new Document(
                "doc-5",
                "Sick leave does not require approval for 1 day.",
                Map.of("source", "leave.pdf"));

        when(vectorStoreService.searchSimilarText(any(), any(Integer.class), any(Double.class)))
                .thenReturn(List.of(doc));

        ChatResponse chunk = new ChatResponse(List.of(new Generation(new AssistantMessage("1 day [S1]."))));
        when(chatModel.stream(any(Prompt.class))).thenReturn(Flux.just(chunk));

        SseEmitter emitter = ragService.streamQuestion(
                "Does it need manager approval?", 5, 0.0, null, "Discussing sick leave rules");

        assertNotNull(emitter);
        verify(chatModel).stream(any(Prompt.class));
    }
}
