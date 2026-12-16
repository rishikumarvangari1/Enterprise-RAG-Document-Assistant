package com.enterprise.embeddingvectordatabase.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.document.Document;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MmrRetrievalServiceTest {

    @Mock
    private EmbeddingService embeddingService;

    private MmrRetrievalService mmrService;
    private List<Document> candidates;

    @BeforeEach
    void setUp() {
        mmrService = new MmrRetrievalService(embeddingService);

        candidates = List.of(
                new Document("doc-A", "A", Map.of()),
                new Document("doc-B", "B", Map.of()),
                new Document("doc-C", "C", Map.of())
        );
    }

    private void stubCandidateEmbeddings() {
        when(embeddingService.generateEmbedding("query"))
                .thenReturn(new float[]{1.0f, 0.0f});
        when(embeddingService.generateEmbeddings(List.of("A", "B", "C")))
                .thenReturn(List.of(
                        new float[]{0.95f, 0.312f},
                        new float[]{0.8f, 0.6f},
                        new float[]{0.1f, 0.995f}
                ));
    }

    @Test
    void shouldSelectRelevantAndDiverseDocuments() {
        stubCandidateEmbeddings();

        List<Document> result = mmrService.selectDiversified(
                "query", candidates, 2, 0.3);

        assertEquals(2, result.size());
        assertEquals("doc-A", result.get(0).getId());
        assertEquals("doc-C", result.get(1).getId());
    }

    @Test
    void shouldPrioritizeRelevanceWhenLambdaIsOne() {
        stubCandidateEmbeddings();

        List<Document> result = mmrService.selectDiversified(
                "query", candidates, 2, 1.0);

        assertEquals(List.of("doc-A", "doc-B"),
                result.stream().map(Document::getId).toList());
    }

    @Test
    void shouldReturnAllCandidatesWithoutEmbeddingWhenTopKIsLarge() {
        List<Document> result = mmrService.selectDiversified(
                "query", candidates, 5, 0.7);

        assertEquals(candidates, result);
        verifyNoInteractions(embeddingService);
    }

    @Test
    void shouldReturnEmptyListForEmptyCandidates() {
        assertTrue(mmrService.selectDiversified(
                "query", List.of(), 3, 0.7).isEmpty());

        verifyNoInteractions(embeddingService);
    }

    @Test
    void shouldRejectBlankQuery() {
        assertThrows(IllegalArgumentException.class,
                () -> mmrService.selectDiversified(
                        " ", candidates, 2, 0.7));

        verifyNoInteractions(embeddingService);
    }

    @Test
    void shouldRejectNullCandidates() {
        assertThrows(IllegalArgumentException.class,
                () -> mmrService.selectDiversified(
                        "query", null, 2, 0.7));

        verifyNoInteractions(embeddingService);
    }

    @Test
    void shouldRejectInvalidTopK() {
        assertThrows(IllegalArgumentException.class,
                () -> mmrService.selectDiversified(
                        "query", candidates, 0, 0.7));

        verifyNoInteractions(embeddingService);
    }

    @Test
    void shouldRejectLambdaOutsideRange() {
        assertThrows(IllegalArgumentException.class,
                () -> mmrService.selectDiversified(
                        "query", candidates, 2, 1.1));

        assertThrows(IllegalArgumentException.class,
                () -> mmrService.selectDiversified(
                        "query", candidates, 2, -0.1));

        verifyNoInteractions(embeddingService);
    }

    @Test
    void shouldRejectNonFiniteLambda() {
        assertThrows(IllegalArgumentException.class,
                () -> mmrService.selectDiversified(
                        "query", candidates, 2, Double.NaN));

        verifyNoInteractions(embeddingService);
    }

    @Test
    void shouldRejectEmbeddingDimensionMismatch() {
                when(embeddingService.generateEmbedding("query"))
                .thenReturn(new float[]{1.0f, 0.0f});
when(embeddingService.generateEmbeddings(List.of("A", "B", "C")))
                .thenReturn(List.of(
                        new float[]{1.0f, 0.0f},
                        new float[]{1.0f},
                        new float[]{0.0f, 1.0f}
                ));

        assertThrows(IllegalStateException.class,
                () -> mmrService.selectDiversified(
                        "query", candidates, 2, 0.7));
    }

    @Test
    void shouldRejectZeroMagnitudeEmbedding() {
                when(embeddingService.generateEmbedding("query"))
                .thenReturn(new float[]{1.0f, 0.0f});
when(embeddingService.generateEmbeddings(List.of("A", "B", "C")))
                .thenReturn(List.of(
                        new float[]{1.0f, 0.0f},
                        new float[]{0.0f, 0.0f},
                        new float[]{0.0f, 1.0f}
                ));

        assertThrows(IllegalStateException.class,
                () -> mmrService.selectDiversified(
                        "query", candidates, 2, 0.7));
    }
}