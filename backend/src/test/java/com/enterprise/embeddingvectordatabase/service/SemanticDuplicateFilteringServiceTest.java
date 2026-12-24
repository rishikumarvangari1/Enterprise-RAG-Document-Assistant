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
class SemanticDuplicateFilteringServiceTest {

    @Mock
    private EmbeddingService embeddingService;

    private SemanticDuplicateFilteringService filteringService;

    private List<Document> candidates;

    @BeforeEach
    void setUp() {
        filteringService =
                new SemanticDuplicateFilteringService(embeddingService);

        candidates = List.of(
                new Document("doc-A", "First document", Map.of()),
                new Document("doc-B", "Similar document", Map.of()),
                new Document("doc-C", "Different document", Map.of())
        );
    }

    @Test
    void shouldRemoveSemanticallySimilarDocuments() {

        when(embeddingService.generateEmbeddings(
                List.of(
                        "First document",
                        "Similar document",
                        "Different document"
                )))
                .thenReturn(List.of(
                        new float[]{1.0f, 0.0f},
                        new float[]{0.99f, 0.10f},
                        new float[]{0.0f, 1.0f}
                ));

        List<Document> result =
                filteringService.filterDuplicates(candidates, 0.95);

        assertEquals(
                List.of("doc-A", "doc-C"),
                result.stream().map(Document::getId).toList()
        );
    }

    @Test
    void shouldPreserveOriginalOrderForUniqueDocuments() {

        when(embeddingService.generateEmbeddings(anyList()))
                .thenReturn(List.of(
                        new float[]{1.0f, 0.0f},
                        new float[]{0.0f, 1.0f},
                        new float[]{-1.0f, 0.0f}
                ));

        List<Document> result =
                filteringService.filterDuplicates(candidates, 0.95);

        assertEquals(candidates, result);
    }

    @Test
    void shouldKeepFirstDocumentWhenAllCandidatesAreDuplicates() {

        when(embeddingService.generateEmbeddings(anyList()))
                .thenReturn(List.of(
                        new float[]{1.0f, 0.0f},
                        new float[]{0.999f, 0.01f},
                        new float[]{0.998f, 0.02f}
                ));

        List<Document> result =
                filteringService.filterDuplicates(candidates, 0.95);

        assertEquals(1, result.size());
        assertEquals("doc-A", result.get(0).getId());
    }

    @Test
    void shouldReturnEmptyListForEmptyCandidates() {

        assertTrue(
                filteringService.filterDuplicates(List.of(), 0.92).isEmpty()
        );

        verifyNoInteractions(embeddingService);
    }

    @Test
    void shouldReturnSingleCandidateWithoutGeneratingEmbeddings() {

        List<Document> single = List.of(candidates.get(0));

        assertEquals(
                single,
                filteringService.filterDuplicates(single, 0.92)
        );

        verifyNoInteractions(embeddingService);
    }

    @Test
    void shouldRejectNullCandidates() {

        assertThrows(
                IllegalArgumentException.class,
                () -> filteringService.filterDuplicates(null, 0.92)
        );

        verifyNoInteractions(embeddingService);
    }

    @Test
    void shouldRejectInvalidThreshold() {

        assertThrows(
                IllegalArgumentException.class,
                () -> filteringService.filterDuplicates(candidates, -0.1)
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> filteringService.filterDuplicates(candidates, 1.1)
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> filteringService.filterDuplicates(candidates, Double.NaN)
        );

        verifyNoInteractions(embeddingService);
    }

    @Test
    void shouldRejectNullDocument() {

        assertThrows(
                IllegalArgumentException.class,
                () -> filteringService.filterDuplicates(
                        java.util.Arrays.asList(candidates.get(0), null),
                        0.92
                )
        );

        verifyNoInteractions(embeddingService);
    }

    @Test
    void shouldRejectInvalidEmbeddingDimensions() {

        when(embeddingService.generateEmbeddings(anyList()))
                .thenReturn(List.of(
                        new float[]{1.0f, 0.0f},
                        new float[]{1.0f},
                        new float[]{0.0f, 1.0f}
                ));

        assertThrows(
                IllegalStateException.class,
                () -> filteringService.filterDuplicates(candidates, 0.92)
        );
    }

    @Test
    void shouldRejectZeroMagnitudeEmbedding() {

        when(embeddingService.generateEmbeddings(anyList()))
                .thenReturn(List.of(
                        new float[]{1.0f, 0.0f},
                        new float[]{0.0f, 0.0f},
                        new float[]{0.0f, 1.0f}
                ));

        assertThrows(
                IllegalStateException.class,
                () -> filteringService.filterDuplicates(candidates, 0.92)
        );
    }

    @Test
    void shouldRejectBlankDocumentTextAndInvalidEmbeddingPayloads() {
        List<Document> withBlank = List.of(
                new Document("1", "Valid", java.util.Map.of()),
                new Document("2", "   ", java.util.Map.of()));
        assertThrows(IllegalArgumentException.class,
                () -> filteringService.filterDuplicates(withBlank, 0.92));

        when(embeddingService.generateEmbeddings(anyList())).thenReturn(null);
        assertThrows(IllegalStateException.class,
                () -> filteringService.filterDuplicates(candidates, 0.92));

        when(embeddingService.generateEmbeddings(anyList()))
                .thenReturn(List.of(new float[]{1.0f, 0.0f}));
        assertThrows(IllegalStateException.class,
                () -> filteringService.filterDuplicates(candidates, 0.92));

        when(embeddingService.generateEmbeddings(anyList()))
                .thenReturn(List.of(new float[]{}, new float[]{1.0f, 0.0f}, new float[]{0.0f, 1.0f}));
        assertThrows(IllegalStateException.class,
                () -> filteringService.filterDuplicates(candidates, 0.92));

        when(embeddingService.generateEmbeddings(anyList()))
                .thenReturn(List.of(new float[]{Float.POSITIVE_INFINITY, 0.0f}, new float[]{1.0f, 0.0f}, new float[]{0.0f, 1.0f}));
        assertThrows(IllegalStateException.class,
                () -> filteringService.filterDuplicates(candidates, 0.92));
    }
}