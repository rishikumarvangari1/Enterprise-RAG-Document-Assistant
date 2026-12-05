
package com.enterprise.embeddingvectordatabase.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VectorStoreServiceTest {

    @Mock
    private VectorStore vectorStore;

    @InjectMocks
    private VectorStoreService vectorStoreService;

    /**
     * Verifies that embedding model tracking metadata
     * is added whenever a document is stored or updated.
     */
    private boolean hasModelVersionMetadata(Map<String, Object> metadata) {
        return "nomic-embed-text".equals(metadata.get("embedding_model"))
                && "1".equals(metadata.get("embedding_model_version"))
                && "ollama".equals(metadata.get("embedding_provider"))
                && Integer.valueOf(768).equals(
                        metadata.get("embedding_dimensions")
                );
    }

    @Test
    void shouldStoreDocumentSuccessfully() {
        String text = "Spring AI uses pgvector for semantic search.";
        Map<String, Object> metadata = Map.of("source", "test");

        vectorStoreService.storeText(text, metadata);

        verify(vectorStore).add(argThat(documents ->
                documents.size() == 1
                        && documents.get(0).getText().equals(text)
                        && "test".equals(
                                documents.get(0).getMetadata().get("source")
                        )
                        && hasModelVersionMetadata(
                                documents.get(0).getMetadata()
                        )
        ));
    }

    @Test
    void shouldStoreDocumentWithNullMetadata() {
        vectorStoreService.storeText("Test document", null);

        verify(vectorStore).add(argThat(documents ->
                documents.size() == 1
                        && documents.get(0).getMetadata().size() == 4
                        && hasModelVersionMetadata(
                                documents.get(0).getMetadata()
                        )
        ));
    }

    @Test
    void shouldNormalizeMetadataKeys() {
        Map<String, Object> metadata = Map.of(" source ", "test");

        vectorStoreService.storeText("Test document", metadata);

        verify(vectorStore).add(argThat(documents ->
                documents.get(0).getMetadata().containsKey("source")
                        && !documents.get(0).getMetadata().containsKey(" source ")
                        && hasModelVersionMetadata(
                                documents.get(0).getMetadata()
                        )
        ));
    }

    @Test
    void shouldSupportDifferentMetadataValueTypes() {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("source", "document.pdf");
        metadata.put("page", 5);
        metadata.put("verified", true);
        metadata.put("score", 0.95);

        vectorStoreService.storeText("Test document", metadata);

        verify(vectorStore).add(argThat(documents -> {
            Map<String, Object> storedMetadata =
                    documents.get(0).getMetadata();

            return "document.pdf".equals(storedMetadata.get("source"))
                    && Integer.valueOf(5).equals(storedMetadata.get("page"))
                    && Boolean.TRUE.equals(storedMetadata.get("verified"))
                    && Double.valueOf(0.95).equals(
                            storedMetadata.get("score")
                    )
                    && hasModelVersionMetadata(storedMetadata);
        }));
    }

    @Test
    void shouldRejectNullMetadataKey() {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put(null, "test");

        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.storeText("Test document", metadata));
    }

    @Test
    void shouldRejectBlankMetadataKey() {
        Map<String, Object> metadata = Map.of("   ", "test");

        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.storeText("Test document", metadata));
    }

    @Test
    void shouldRejectNullMetadataValue() {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("source", null);

        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.storeText("Test document", metadata));
    }

    @Test
    void shouldRejectUnsupportedMetadataValueType() {
        Map<String, Object> metadata =
                Map.of("tags", List.of("java", "spring"));

        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.storeText("Test document", metadata));
    }

    @Test
    void shouldRejectNonFiniteMetadataNumbers() {
        Map<String, Object> metadata = Map.of("score", Double.NaN);

        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.storeText("Test document", metadata));
    }

    @Test
    void shouldRejectDuplicateNormalizedMetadataKeys() {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("source", "first");
        metadata.put(" source ", "second");

        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.storeText("Test document", metadata));
    }

    @Test
    void shouldRejectNullOrBlankText() {
        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.storeText(null, Map.of()));

        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.storeText("   ", Map.of()));
    }

    @Test
    void shouldStoreMultipleDocumentsSuccessfully() {
        List<Document> documents = List.of(
                new Document("First document", Map.of("source", "first.txt")),
                new Document("Second document", Map.of("source", "second.txt"))
        );

        vectorStoreService.storeDocuments(documents);

        verify(vectorStore).add(argThat(storedDocuments ->
                storedDocuments.size() == 2
                        && storedDocuments.stream().allMatch(document ->
                                hasModelVersionMetadata(
                                        document.getMetadata()
                                )
                        )
        ));
    }

    @Test
    void shouldRejectEmptyDocumentList() {
        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.storeDocuments(List.of()));
    }

    @Test
    void shouldRejectNullDocumentList() {
        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.storeDocuments(null));
    }

    @Test
    void shouldRejectNullDocumentInsideList() {
        List<Document> documents = new ArrayList<>();
        documents.add(null);

        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.storeDocuments(documents));
    }

    @Test
    void shouldRejectNullMetadataValueWhenCreatingDocument() {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("source", null);

        assertThrows(IllegalArgumentException.class,
                () -> new Document("Test document", metadata));
    }

    @Test
    void shouldUpdateDocumentSuccessfully() {
        String id = "document-101";
        String text = "Updated Spring AI document";
        Map<String, Object> metadata = Map.of("source", "updated.pdf");

        vectorStoreService.updateDocument(id, text, metadata);

        verify(vectorStore).add(argThat(documents -> {
            Map<String, Object> storedMetadata =
                    documents.get(0).getMetadata();

            return documents.size() == 1
                    && documents.get(0).getId().equals(id)
                    && documents.get(0).getText().equals(text)
                    && "updated.pdf".equals(
                            storedMetadata.get("source")
                    )
                    && hasModelVersionMetadata(storedMetadata);
        }));
    }

    @Test
    void shouldTrimDocumentIdWhenUpdating() {
        vectorStoreService.updateDocument(
                " document-101 ",
                "Updated document",
                Map.of("source", "test")
        );

        verify(vectorStore).add(argThat(documents ->
                documents.get(0).getId().equals("document-101")
                        && hasModelVersionMetadata(
                                documents.get(0).getMetadata()
                        )
        ));
    }

    @Test
    void shouldRejectInvalidDocumentIdWhenUpdating() {
        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.updateDocument(
                        null, "Updated document", Map.of()
                ));

        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.updateDocument(
                        "   ", "Updated document", Map.of()
                ));
    }

    @Test
    void shouldRejectInvalidTextWhenUpdating() {
        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.updateDocument(
                        "document-101", null, Map.of()
                ));

        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.updateDocument(
                        "document-101", "   ", Map.of()
                ));
    }

    @Test
    void shouldRejectInvalidMetadataWhenUpdating() {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("source", null);

        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.updateDocument(
                        "document-101", "Updated document", metadata
                ));
    }

    @Test
    void shouldDeleteDocumentSuccessfully() {
        vectorStoreService.deleteDocument("document-101");

        verify(vectorStore).delete(List.of("document-101"));
    }

    @Test
    void shouldTrimDocumentIdWhenDeleting() {
        vectorStoreService.deleteDocument(" document-101 ");

        verify(vectorStore).delete(List.of("document-101"));
    }

    @Test
    void shouldRejectInvalidDocumentIdWhenDeleting() {
        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.deleteDocument(null));

        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.deleteDocument("   "));
    }

    @Test
    void shouldDeleteMultipleDocumentsSuccessfully() {
        List<String> ids = List.of("document-101", "document-102");

        vectorStoreService.deleteDocuments(ids);

        verify(vectorStore).delete(ids);
    }

    @Test
    void shouldTrimIdsWhenDeletingMultipleDocuments() {
        vectorStoreService.deleteDocuments(
                List.of(" document-101 ", " document-102 ")
        );

        verify(vectorStore).delete(
                List.of("document-101", "document-102")
        );
    }

    @Test
    void shouldRejectNullOrEmptyDocumentIdList() {
        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.deleteDocuments(null));

        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.deleteDocuments(List.of()));
    }

    @Test
    void shouldRejectNullDocumentIdInsideList() {
        List<String> ids = new ArrayList<>();
        ids.add("document-101");
        ids.add(null);

        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.deleteDocuments(ids));
    }

    @Test
    void shouldRejectBlankDocumentIdInsideList() {
        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.deleteDocuments(
                        List.of("document-101", "   ")
                ));
    }

    @Test
    void shouldRejectDuplicateDocumentIds() {
        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.deleteDocuments(
                        List.of("document-101", " document-101 ")
                ));
    }

    @Test
    void shouldReturnSimilarDocuments() {
        String query = "semantic document search";

        Document expectedDocument = new Document(
                "Spring AI uses pgvector for semantic search.",
                Map.of("source", "test")
        );

        when(vectorStore.similaritySearch(
                org.mockito.ArgumentMatchers.<SearchRequest>any()
        )).thenReturn(List.of(expectedDocument));

        List<Document> results =
                vectorStoreService.searchSimilarText(query, 5);

        assertEquals(1, results.size());
        assertEquals(expectedDocument.getText(), results.get(0).getText());

        verify(vectorStore).similaritySearch(
                org.mockito.ArgumentMatchers.<SearchRequest>argThat(
                        request -> request.getQuery().equals(query)
                                && request.getTopK() == 5
                )
        );
    }

    @Test
    void shouldSearchDocumentsUsingMetadataFilter() {
        String query = "Spring AI document search";
        String filter = "source == 'document.pdf'";

        Document expectedDocument = new Document(
                "Spring AI metadata filtering",
                Map.of("source", "document.pdf")
        );

        when(vectorStore.similaritySearch(
                org.mockito.ArgumentMatchers.<SearchRequest>any()
        )).thenReturn(List.of(expectedDocument));

        List<Document> results =
                vectorStoreService.searchSimilarText(query, 5, filter);

        assertEquals(1, results.size());
        assertEquals(expectedDocument.getText(), results.get(0).getText());

        verify(vectorStore).similaritySearch(
                org.mockito.ArgumentMatchers.<SearchRequest>argThat(
                        request -> request.getQuery().equals(query)
                                && request.getTopK() == 5
                                && request.getFilterExpression() != null
                )
        );
    }

    @Test
    void shouldTrimMetadataFilterExpression() {
        String filter = "  source == 'document.pdf'  ";

        when(vectorStore.similaritySearch(
                org.mockito.ArgumentMatchers.<SearchRequest>any()
        )).thenReturn(List.of());

        vectorStoreService.searchSimilarText(
                "document search", 5, filter
        );

        verify(vectorStore).similaritySearch(
                org.mockito.ArgumentMatchers.<SearchRequest>argThat(
                        request -> request.getFilterExpression() != null
                )
        );
    }

    @Test
    void shouldRejectNullMetadataFilterExpression() {
        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.searchSimilarText(
                        "document search", 5, null
                ));
    }

    @Test
    void shouldRejectBlankMetadataFilterExpression() {
        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.searchSimilarText(
                        "document search", 5, "   "
                ));
    }

    @Test
    void shouldApplySimilarityThreshold() {
        String query = "Spring AI semantic search";
        double threshold = 0.75;

        when(vectorStore.similaritySearch(
                org.mockito.ArgumentMatchers.<SearchRequest>any()
        )).thenReturn(List.of());

        vectorStoreService.searchSimilarText(query, 5, threshold);

        verify(vectorStore).similaritySearch(
                org.mockito.ArgumentMatchers.<SearchRequest>argThat(
                        request -> request.getQuery().equals(query)
                                && request.getTopK() == 5
                                && Double.compare(
                                        request.getSimilarityThreshold(),
                                        threshold
                                ) == 0
                )
        );
    }

    @Test
    void shouldApplySimilarityThresholdWithMetadataFilter() {
        String filter = "source == 'document.pdf'";
        double threshold = 0.80;

        when(vectorStore.similaritySearch(
                org.mockito.ArgumentMatchers.<SearchRequest>any()
        )).thenReturn(List.of());

        vectorStoreService.searchSimilarText(
                "document search",
                5,
                filter,
                threshold
        );

        verify(vectorStore).similaritySearch(
                org.mockito.ArgumentMatchers.<SearchRequest>argThat(
                        request -> request.getFilterExpression() != null
                                && Double.compare(
                                        request.getSimilarityThreshold(),
                                        threshold
                                ) == 0
                )
        );
    }

    @Test
    void shouldAcceptMinimumSimilarityThreshold() {
        when(vectorStore.similaritySearch(
                org.mockito.ArgumentMatchers.<SearchRequest>any()
        )).thenReturn(List.of());

        vectorStoreService.searchSimilarText(
                "document search", 5, 0.0
        );

        verify(vectorStore).similaritySearch(
                org.mockito.ArgumentMatchers.<SearchRequest>argThat(
                        request -> request.getSimilarityThreshold() == 0.0
                )
        );
    }

    @Test
    void shouldAcceptMaximumSimilarityThreshold() {
        when(vectorStore.similaritySearch(
                org.mockito.ArgumentMatchers.<SearchRequest>any()
        )).thenReturn(List.of());

        vectorStoreService.searchSimilarText(
                "document search", 5, 1.0
        );

        verify(vectorStore).similaritySearch(
                org.mockito.ArgumentMatchers.<SearchRequest>argThat(
                        request -> request.getSimilarityThreshold() == 1.0
                )
        );
    }

    @Test
    void shouldRejectNegativeSimilarityThreshold() {
        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.searchSimilarText(
                        "document search", 5, -0.1
                ));
    }

    @Test
    void shouldRejectSimilarityThresholdAboveOne() {
        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.searchSimilarText(
                        "document search", 5, 1.1
                ));
    }

    @Test
    void shouldRejectNaNSimilarityThreshold() {
        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.searchSimilarText(
                        "document search", 5, Double.NaN
                ));
    }

    @Test
    void shouldRejectInfiniteSimilarityThreshold() {
        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.searchSimilarText(
                        "document search", 5, Double.POSITIVE_INFINITY
                ));
    }

    @Test
    void shouldRejectInvalidSearchQuery() {
        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.searchSimilarText(null, 5));

        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.searchSimilarText("   ", 5));
    }

    @Test
    void shouldRejectInvalidTopK() {
        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.searchSimilarText("semantic search", 0));

        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.searchSimilarText("semantic search", -1));
    }

    @Test
    void shouldRejectInvalidTopKForMetadataSearch() {
        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.searchSimilarText(
                        "semantic search", 0, "source == 'test'"
                ));

        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.searchSimilarText(
                        "semantic search", -1, "source == 'test'"
                ));
    }

    @Test
    void shouldRejectInvalidQueryForMetadataSearch() {
        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.searchSimilarText(
                        null, 5, "source == 'test'"
                ));

        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.searchSimilarText(
                        "   ", 5, "source == 'test'"
                ));
    }
}
