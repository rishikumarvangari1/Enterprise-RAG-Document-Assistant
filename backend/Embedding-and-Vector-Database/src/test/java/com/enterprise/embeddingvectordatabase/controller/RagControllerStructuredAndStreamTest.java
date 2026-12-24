package com.enterprise.embeddingvectordatabase.controller;

import com.enterprise.embeddingvectordatabase.rag.CitationIntegrity;
import com.enterprise.embeddingvectordatabase.rag.ExplicitContextChunk;
import com.enterprise.embeddingvectordatabase.rag.StructuredCitation;
import com.enterprise.embeddingvectordatabase.rag.StructuredRagResponse;
import com.enterprise.embeddingvectordatabase.service.RagService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RagControllerStructuredAndStreamTest {

    @Mock
    private RagService ragService;

    private RagController ragController;

    @BeforeEach
    void setUp() {
        ragController = new RagController(ragService);
    }

    @Test
    void askStructured_delegatesValidatedParameters() {
        StructuredRagResponse expected = new StructuredRagResponse(
                true,
                "What is RAG?",
                "Retrieval-Augmented Generation [S1].",
                true,
                0.95,
                1,
                List.of(new StructuredCitation("S1", "doc-1", "guide.pdf", "Retrieval-Augmented Generation...")),
                new CitationIntegrity("VALID", 1, List.of("S1"), List.of(), List.of()),
                Instant.now()
        );
        when(ragService.askStructured("What is RAG?", 4, 0.6, 10L, "Previous turn"))
                .thenReturn(expected);

        StructuredRagResponse actual = ragController.askStructured(Map.of(
                "question", "What is RAG?",
                "topK", 4,
                "similarityThreshold", 0.6,
                "collectionId", 10,
                "context", "Previous turn"
        ));

        assertEquals(expected, actual);
        verify(ragService).askStructured("What is RAG?", 4, 0.6, 10L, "Previous turn");
    }

    @Test
    void streamQuestion_delegatesToService() {
        SseEmitter emitter = new SseEmitter();
        when(ragService.streamQuestion("What is RAG?", 5, 0.0, null, null))
                .thenReturn(emitter);

        SseEmitter actual = ragController.streamQuestion(Map.of("question", "What is RAG?"));

        assertSame(emitter, actual);
        verify(ragService).streamQuestion("What is RAG?", 5, 0.0, null, null);
    }

    @Test
    void askStructured_rejectsInvalidSimilarityThreshold() {
        assertThrows(IllegalArgumentException.class,
                () -> ragController.askStructured(Map.of("question", "Hi", "similarityThreshold", 1.5)));
    }

    @Test
    void askStructured_rejectsNullRequestBody() {
        assertThrows(IllegalArgumentException.class, () -> ragController.askStructured(null));
    }

    @Test
    void health_returnsModuleThreeMetadata() {
        Map<String, Object> status = ragController.health();
        assertEquals("module-3-ai-rag-answer-generation", status.get("module"));
        assertEquals("UP", status.get("status"));
    }

    @Test
    void askWithContext_parsesExplicitChunksAndDelegates() {
        StructuredRagResponse expected = new StructuredRagResponse(
                true,
                "What is the SLA?",
                "99.9% uptime [S1].",
                true,
                0.93,
                1,
                List.of(new StructuredCitation("S1", "1", "sla.pdf", "99.9% uptime", 0, 0.99)),
                new CitationIntegrity("VALID", 1, List.of("S1"), List.of(), List.of()),
                Instant.now()
        );
        List<ExplicitContextChunk> expectedChunks = List.of(
                new ExplicitContextChunk("sla.pdf", 0, "99.9% uptime guaranteed.", 0.99));
        when(ragService.askWithExplicitContext("What is the SLA?", expectedChunks, null))
                .thenReturn(expected);

        StructuredRagResponse actual = ragController.askWithContext(Map.of(
                "question", "What is the SLA?",
                "contextChunks", List.of(Map.of(
                        "documentName", "sla.pdf",
                        "chunkIndex", 0,
                        "content", "99.9% uptime guaranteed.",
                        "similarityScore", 0.99
                ))
        ));

        assertEquals(expected, actual);
        verify(ragService).askWithExplicitContext("What is the SLA?", expectedChunks, null);
    }

    @Test
    void askWithContext_rejectsNonListContextChunks() {
        assertThrows(IllegalArgumentException.class,
                () -> ragController.askWithContext(Map.of(
                        "question", "What is the SLA?",
                        "contextChunks", "invalid-type"
                )));
    }
}
