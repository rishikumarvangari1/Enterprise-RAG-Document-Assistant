
package com.enterprise.embeddingvectordatabase.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.ai.vectorstore.filter.Filter;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;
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
        return "nomic-embed-text:latest".equals(metadata.get("embedding_model"))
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
    void shouldStoreSingleDocumentWithSelectedCollectionMetadata() {
        vectorStoreService.storeText(
                "Collection scoped document",
                Map.of("source", "collection-test"),
                42L
        );

        verify(vectorStore).add(argThat(documents ->
                documents.size() == 1
                        && Long.valueOf(42L).equals(
                                documents.get(0).getMetadata().get("collection_id"))
                        && "collection-test".equals(
                                documents.get(0).getMetadata().get("source"))
                        && hasModelVersionMetadata(documents.get(0).getMetadata())
        ));
    }

    @Test
    void shouldRejectMismatchedExistingCollectionMetadata() {
        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.storeText(
                        "Collection scoped document",
                        Map.of("collection_id", 8L),
                        7L
                ));

        verify(vectorStore, times(0)).add(
                org.mockito.ArgumentMatchers.<List<Document>>any()
        );
    }

    @Test
    void shouldRejectFractionalExistingCollectionMetadata() {
        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.storeText(
                        "Collection scoped document",
                        Map.of("collection_id", 7.5),
                        7L
                ));

        verify(vectorStore, times(0)).add(
                org.mockito.ArgumentMatchers.<List<Document>>any()
        );
    }

    @Test
    void shouldStoreBatchDocumentsWithSelectedCollectionMetadata() {
        List<Document> documents = List.of(
                new Document("collection-doc-1", "First collection document",
                        Map.of("source", "batch-test")),
                new Document("collection-doc-2", "Second collection document",
                        Map.of("source", "batch-test"))
        );

        vectorStoreService.storeDocuments(documents, 42L);

        verify(vectorStore).add(argThat(storedDocuments ->
                storedDocuments.size() == 2
                        && "collection-doc-1".equals(storedDocuments.get(0).getId())
                        && "collection-doc-2".equals(storedDocuments.get(1).getId())
                        && "First collection document".equals(storedDocuments.get(0).getText())
                        && Long.valueOf(42L).equals(
                                storedDocuments.get(0).getMetadata().get("collection_id"))
                        && Long.valueOf(42L).equals(
                                storedDocuments.get(1).getMetadata().get("collection_id"))
                        && hasModelVersionMetadata(storedDocuments.get(0).getMetadata())
                        && hasModelVersionMetadata(storedDocuments.get(1).getMetadata())
        ));
    }

    @Test
    void shouldRejectNonFiniteFloatMetadataValues() {
        for (Float invalidValue : List.of(
                Float.NaN,
                Float.POSITIVE_INFINITY,
                Float.NEGATIVE_INFINITY
        )) {
            assertThrows(IllegalArgumentException.class,
                    () -> vectorStoreService.storeText(
                            "Invalid float metadata",
                            Map.of("score", invalidValue)
                    ));
        }

        verify(vectorStore, times(0)).add(
                org.mockito.ArgumentMatchers.<List<Document>>any()
        );
    }

    @Test
    void shouldRejectStorageWhenBatchSizeIsNotPositive() throws Exception {
        java.lang.reflect.Field batchSizeField =
                VectorStoreService.class.getDeclaredField("storageBatchSize");
        batchSizeField.setAccessible(true);
        batchSizeField.setInt(vectorStoreService, 0);

        assertThrows(IllegalStateException.class,
                () -> vectorStoreService.storeDocuments(
                        List.of(new Document("batch-invalid", "Batch test", Map.of()))
                ));

        verify(vectorStore, times(0)).add(
                org.mockito.ArgumentMatchers.<List<Document>>any()
        );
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
    void shouldStoreLargeDocumentListInConfiguredBatches() {
        List<Document> documents = new ArrayList<>();

        for (int i = 1; i <= 205; i++) {
            documents.add(new Document(
                    "Document content " + i,
                    Map.of("source", "document-" + i + ".txt")
            ));
        }

        vectorStoreService.storeDocuments(documents);

        ArgumentCaptor<List<Document>> captor =
                ArgumentCaptor.forClass(List.class);

        verify(vectorStore, times(3)).add(captor.capture());

        List<List<Document>> batches = captor.getAllValues();

        assertEquals(100, batches.get(0).size());
        assertEquals(100, batches.get(1).size());
        assertEquals(5, batches.get(2).size());
        assertEquals(205, batches.stream().mapToInt(List::size).sum());
        assertEquals("Document content 1", batches.get(0).get(0).getText());
        assertEquals("Document content 201", batches.get(2).get(0).getText());
        assertEquals(true, batches.stream().flatMap(List::stream)
                .allMatch(document -> hasModelVersionMetadata(document.getMetadata())));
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
    void shouldDeleteOnlyDocumentsInSelectedCollection() {
        Long collectionId = 2L;

        vectorStoreService.deleteDocumentsByCollection(collectionId);

        Filter.Expression expectedFilter = new Filter.Expression(
                Filter.ExpressionType.EQ,
                new Filter.Key("collection_id"),
                new Filter.Value(collectionId)
        );

        verify(vectorStore).delete(expectedFilter);
    }

    @Test
    void shouldRejectNullCollectionIdWhenDeletingCollectionDocuments() {
        assertThrows(
                IllegalArgumentException.class,
                () -> vectorStoreService.deleteDocumentsByCollection(null)
        );
    }

    @Test
    void shouldRejectNonPositiveCollectionIdWhenDeletingCollectionDocuments() {
        assertThrows(
                IllegalArgumentException.class,
                () -> vectorStoreService.deleteDocumentsByCollection(0L)
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> vectorStoreService.deleteDocumentsByCollection(-1L)
        );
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

    @Test
    void shouldDetectExactDuplicateDocuments() {
        Document existing = new Document.Builder()
                .id("duplicate-1")
                .text("Spring AI   vector database")
                .metadata(Map.of("source", "test"))
                .score(0.98)
                .build();

        when(vectorStore.similaritySearch(
                org.mockito.ArgumentMatchers.<SearchRequest>any()
        )).thenReturn(List.of(existing));

        Map<String, Object> result =
                vectorStoreService.checkForDuplicates(
                        " spring ai vector database ", 5, 0.85
                );

        assertEquals(true, result.get("duplicateFound"));
        assertEquals(true, result.get("exactDuplicateFound"));
        assertEquals(false, result.get("semanticDuplicateFound"));
        assertEquals(1, ((List<?>) result.get("exactDuplicates")).size());
        assertEquals(0, ((List<?>) result.get("semanticDuplicates")).size());
    }

    @Test
    void shouldDetectSemanticDuplicateCandidates() {
        Document existing = new Document.Builder()
                .id("semantic-1")
                .text("Spring AI provides semantic search capabilities")
                .metadata(Map.of("source", "test"))
                .score(0.91)
                .build();

        when(vectorStore.similaritySearch(
                org.mockito.ArgumentMatchers.<SearchRequest>any()
        )).thenReturn(List.of(existing));

        Map<String, Object> result =
                vectorStoreService.checkForDuplicates(
                        "Spring AI semantic retrieval", 5, 0.85
                );

        assertEquals(true, result.get("duplicateFound"));
        assertEquals(false, result.get("exactDuplicateFound"));
        assertEquals(true, result.get("semanticDuplicateFound"));
        assertEquals(1, ((List<?>) result.get("semanticDuplicates")).size());
    }

    @Test
    void shouldReturnNoDuplicatesWhenSearchFindsNoMatches() {
        when(vectorStore.similaritySearch(
                org.mockito.ArgumentMatchers.<SearchRequest>any()
        )).thenReturn(List.of());

        Map<String, Object> result =
                vectorStoreService.checkForDuplicates(
                        "A completely new document", 5, 0.85
                );

        assertEquals(false, result.get("duplicateFound"));
        assertEquals(false, result.get("exactDuplicateFound"));
        assertEquals(false, result.get("semanticDuplicateFound"));
        assertEquals(0, result.get("checkedCandidates"));
    }

    @Test
    void shouldRejectInvalidDuplicateCheckParameters() {
        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.checkForDuplicates(
                        null, 5, 0.85
                ));

        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.checkForDuplicates(
                        "valid text", 0, 0.85
                ));

        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.checkForDuplicates(
                        "valid text", 5, 1.5
                ));
    }

    @Test
    void shouldDetectDuplicatesWithinSelectedCollection() {
        Document existing = new Document.Builder()
                .id("collection-duplicate-1")
                .text("Collection scoped retrieval document")
                .metadata(Map.of("collection_id", 42L))
                .score(0.97)
                .build();

        when(vectorStore.similaritySearch(
                org.mockito.ArgumentMatchers.<SearchRequest>any()
        )).thenReturn(List.of(existing));

        Map<String, Object> result =
                vectorStoreService.checkForDuplicates(
                        "Collection scoped retrieval document",
                        5,
                        0.85,
                        42L
                );

        verify(vectorStore).similaritySearch(argThat((SearchRequest request) ->
                request.getFilterExpression() != null
        ));

        assertEquals(true, result.get("duplicateFound"));
        assertEquals(true, result.get("exactDuplicateFound"));
        assertEquals(1, result.get("checkedCandidates"));
    }

    @Test
    void shouldPassAllGeneratedChunksToVectorStore() throws Exception {

        String longText = java.util.stream.IntStream.range(0, 250)
                .mapToObj(index -> "Record " + index
                        + ": Enterprise retrieval augmented generation "
                        + "preserves document context and semantic search accuracy.")
                .collect(java.util.stream.Collectors.joining(" "));

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "multi-chunk-test.txt",
                "text/plain",
                longText.getBytes(StandardCharsets.UTF_8)
        );

        DocumentProcessingService processingService =
                new DocumentProcessingService();

        List<Document> chunks = processingService.processFile(file);

        assertEquals(true, chunks.size() > 1,
                "The processing service should generate multiple chunks.");

        vectorStoreService.storeDocuments(chunks);

        ArgumentCaptor<List<Document>> captor =
                ArgumentCaptor.forClass(List.class);

        verify(vectorStore, times(1)).add(captor.capture());

        List<Document> storedChunks = captor.getValue();

        assertEquals(chunks.size(), storedChunks.size());

        assertEquals(true, storedChunks.stream().allMatch(document ->
                document.getText() != null
                        && !document.getText().isBlank()
                        && "multi-chunk-test.txt".equals(
                                document.getMetadata().get("source"))
                        && hasModelVersionMetadata(document.getMetadata())
        ));

        String storedText = storedChunks.stream()
                .map(Document::getText)
                .collect(java.util.stream.Collectors.joining(" "));

        assertEquals(true, storedText.contains("Record 0"));
        assertEquals(true, storedText.contains("Record 249"));

        System.out.println("GENERATED CHUNKS: " + chunks.size());
        System.out.println("STORED CHUNKS: " + storedChunks.size());
        System.out.println("SOURCE METADATA: VERIFIED");
        System.out.println("MODEL VERSION METADATA: VERIFIED");
        System.out.println("CONTENT BOUNDARIES: VERIFIED");
    }

    @Test
    void shouldNormalizeCaseAndWhitespaceWhenDetectingExactDuplicates() {
        Document existing = new Document.Builder()
                .id("normalized-duplicate")
                .text("spring ai vector database")
                .metadata(Map.of("source", "test"))
                .build();

        when(vectorStore.similaritySearch(
                org.mockito.ArgumentMatchers.<SearchRequest>any()
        )).thenReturn(List.of(existing));

        Map<String, Object> result =
                vectorStoreService.checkForDuplicates(
                        "  SPRING   AI    VECTOR DATABASE  ", 5, 0.85
                );

        assertEquals(true, result.get("duplicateFound"));
        assertEquals(true, result.get("exactDuplicateFound"));
        assertEquals(false, result.get("semanticDuplicateFound"));
        assertEquals(1, ((List<?>) result.get("exactDuplicates")).size());
    }

    @Test
    void shouldIgnoreNullSearchResultsAndCountAllReturnedCandidates() {
        Document existing = new Document.Builder()
                .id("valid-after-null")
                .text("Spring AI vector database")
                .metadata(Map.of("source", "test"))
                .build();

        List<Document> matches = java.util.Arrays.asList(null, existing);

        when(vectorStore.similaritySearch(
                org.mockito.ArgumentMatchers.<SearchRequest>any()
        )).thenReturn(matches);

        Map<String, Object> result =
                vectorStoreService.checkForDuplicates(
                        "Spring AI vector database", 5, 0.85
                );

        assertEquals(true, result.get("duplicateFound"));
        assertEquals(1, ((List<?>) result.get("exactDuplicates")).size());
        assertEquals(2, result.get("checkedCandidates"));
    }

    @Test
    void shouldHandleDuplicateCandidateWithoutSimilarityScore() {
        Document existing = new Document.Builder()
                .id("no-score-duplicate")
                .text("Spring AI vector database")
                .metadata(Map.of("source", "test"))
                .build();

        when(vectorStore.similaritySearch(
                org.mockito.ArgumentMatchers.<SearchRequest>any()
        )).thenReturn(List.of(existing));

        Map<String, Object> result =
                vectorStoreService.checkForDuplicates(
                        "Spring AI vector database", 5, 0.85
                );

        assertEquals(true, result.get("duplicateFound"));

        List<?> duplicates = (List<?>) result.get("exactDuplicates");
        assertEquals(1, duplicates.size());

        Map<?, ?> candidate = (Map<?, ?>) duplicates.get(0);
        assertEquals("no-score-duplicate", candidate.get("id"));
        assertEquals(false, candidate.containsKey("score"));
    }
    @Test
    void shouldRejectInvalidCollectionAwareDocumentLists() {
        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.storeDocuments(null, 42L));

        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.storeDocuments(List.of(), 42L));

        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.storeDocuments(
                        java.util.Arrays.asList((Document) null), 42L));

        verify(vectorStore, times(0)).add(
                org.mockito.ArgumentMatchers.<List<Document>>any());
    }

    @Test
    void shouldHandleNullAndSemanticCandidatesWithinSelectedCollection() {
        Document exact = new Document.Builder()
                .id("exact-collection")
                .text("Exact collection retrieval text")
                .metadata(Map.of("source", "test"))
                .build();

        Document semantic = new Document.Builder()
                .id("semantic-collection")
                .text("Related but different retrieval content")
                .metadata(Map.of("source", "test"))
                .score(0.91)
                .build();

        when(vectorStore.similaritySearch(
                org.mockito.ArgumentMatchers.<SearchRequest>any()))
                .thenReturn(java.util.Arrays.asList(null, exact, semantic));

        Map<String, Object> result =
                vectorStoreService.checkForDuplicates(
                        "Exact collection retrieval text", 5, 0.85, 42L);

        assertEquals(true, result.get("duplicateFound"));
        assertEquals(true, result.get("exactDuplicateFound"));
        assertEquals(true, result.get("semanticDuplicateFound"));
        assertEquals(3, result.get("checkedCandidates"));

        List<?> exactResults = (List<?>) result.get("exactDuplicates");
        List<?> semanticResults = (List<?>) result.get("semanticDuplicates");

        assertEquals(1, exactResults.size());
        assertEquals(1, semanticResults.size());

        @SuppressWarnings("unchecked")
        Map<String, Object> exactCandidate =
                (Map<String, Object>) exactResults.get(0);

        assertEquals(false, exactCandidate.containsKey("score"));
    }

    @Test
    void shouldDetectSemanticOnlyDuplicateWithinSelectedCollection() {
        Document semantic = new Document.Builder()
                .id("semantic-only-collection")
                .text("Related but different collection retrieval content")
                .metadata(Map.of("source", "test"))
                .score(0.91)
                .build();

        when(vectorStore.similaritySearch(
                org.mockito.ArgumentMatchers.<SearchRequest>any()))
                .thenReturn(List.of(semantic));

        Map<String, Object> result =
                vectorStoreService.checkForDuplicates(
                        "Collection scoped retrieval query", 5, 0.85, 42L);

        assertEquals(true, result.get("duplicateFound"));
        assertEquals(false, result.get("exactDuplicateFound"));
        assertEquals(true, result.get("semanticDuplicateFound"));
        assertEquals(0, ((List<?>) result.get("exactDuplicates")).size());
        assertEquals(1, ((List<?>) result.get("semanticDuplicates")).size());
    }

    @Test
    void shouldReturnNoDuplicatesWithinSelectedCollectionWhenSearchFindsNoMatches() {
        when(vectorStore.similaritySearch(
                org.mockito.ArgumentMatchers.<SearchRequest>any()))
                .thenReturn(List.of());

        Map<String, Object> result =
                vectorStoreService.checkForDuplicates(
                        "New collection retrieval query", 5, 0.85, 42L);

        assertEquals(false, result.get("duplicateFound"));
        assertEquals(false, result.get("exactDuplicateFound"));
        assertEquals(false, result.get("semanticDuplicateFound"));
        assertEquals(0, result.get("checkedCandidates"));
    }

    @Test
    void shouldAcceptMatchingExistingCollectionMetadata() {
        vectorStoreService.storeText(
                "Matching existing collection metadata",
                Map.of("collection_id", 42L),
                42L);

        verify(vectorStore).add(argThat(documents ->
                documents.size() == 1
                        && Long.valueOf(42L).equals(
                                documents.get(0).getMetadata().get("collection_id"))));
    }
    @Test
    void shouldRejectNonNumericExistingCollectionMetadata() {
        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.storeText(
                        "Invalid collection metadata",
                        Map.of("collection_id", "42"),
                        42L));

        verify(vectorStore, times(0)).add(
                org.mockito.ArgumentMatchers.<List<Document>>any());
    }

    @Test
    void shouldHandleNullTextDuplicateCandidate() {
        Document nullTextDocument = org.mockito.Mockito.mock(Document.class);
        when(nullTextDocument.getId()).thenReturn("null-text-candidate");
        when(nullTextDocument.getText()).thenReturn(null);
        when(nullTextDocument.getMetadata()).thenReturn(Map.of());

        when(vectorStore.similaritySearch(
                org.mockito.ArgumentMatchers.<SearchRequest>any()))
                .thenReturn(List.of(nullTextDocument));

        Map<String, Object> result =
                vectorStoreService.checkForDuplicates(
                        "A valid search query", 5, 0.85);

        assertEquals(true, result.get("duplicateFound"));
        assertEquals(true, result.get("semanticDuplicateFound"));
        assertEquals(1, result.get("checkedCandidates"));
    }

    @Test
    void shouldRejectMalformedNumericCollectionMetadata() {
        Number malformedNumber = new Number() {
            @Override
            public int intValue() {
                return 42;
            }

            @Override
            public long longValue() {
                return 42L;
            }

            @Override
            public float floatValue() {
                return 42.0F;
            }

            @Override
            public double doubleValue() {
                return 42.0;
            }

            @Override
            public String toString() {
                return "not-a-number";
            }
        };

        assertThrows(IllegalArgumentException.class,
                () -> vectorStoreService.storeText(
                        "Malformed numeric collection metadata",
                        Map.of("collection_id", malformedNumber),
                        42L));

        verify(vectorStore, times(0)).add(
                org.mockito.ArgumentMatchers.<List<Document>>any());
    }

    @Test
    void shouldUseConstructorDependencyFallbacks() {
        VectorStoreService fallbackService =
                new VectorStoreService(vectorStore, null, null);

        fallbackService.storeText("Constructor fallback test", Map.of());

        verify(vectorStore).add(argThat(documents ->
                documents.size() == 1
                        && documents.get(0).getText()
                                .equals("Constructor fallback test")));

        VectorStoreService compatibilityService =
                new VectorStoreService(vectorStore, null);

        compatibilityService.storeText(
                "Backward compatible constructor test", Map.of());

        verify(vectorStore, times(2)).add(
                org.mockito.ArgumentMatchers.<List<Document>>any());

        VectorStoreService singleArgumentService =
                new VectorStoreService(vectorStore);

        singleArgumentService.storeText(
                "Single argument constructor test", Map.of());

        verify(vectorStore, times(3)).add(
                org.mockito.ArgumentMatchers.<List<Document>>any());
    }
    @Test
    void shouldAcceptFiniteFloatMetadata() {
        vectorStoreService.storeText(
                "Finite float metadata",
                Map.of("confidence", 0.75F));

        verify(vectorStore).add(argThat(documents ->
                Float.valueOf(0.75F).equals(
                        documents.get(0).getMetadata().get("confidence"))));
    }

    @Test
    void shouldUpdateDocumentWithCollectionIsolation() {
        vectorStoreService.updateDocument(
                "doc-77",
                "Updated collection text",
                Map.of("source", "unit-test"),
                9L);

        verify(vectorStore).add(argThat(documents ->
                documents.size() == 1
                        && "doc-77".equals(documents.get(0).getId())
                        && Long.valueOf(9L).equals(
                                documents.get(0).getMetadata().get("collection_id"))));
    }

    @Test
    void shouldRejectCrossCollectionUpdateWhenMetadataMismatches() {
        assertThrows(
                IllegalArgumentException.class,
                () -> vectorStoreService.updateDocument(
                        "doc-77",
                        "Updated collection text",
                        Map.of("collection_id", 2L),
                        9L));
    }

    @Test
    void shouldPropagateFailureOnDeleteBatchForTransactionRollback() {
        org.mockito.Mockito.doThrow(new RuntimeException("DB failure"))
                .when(vectorStore).delete(List.of("doc-1", "doc-2"));

        assertThrows(
                RuntimeException.class,
                () -> vectorStoreService.deleteDocuments(List.of("doc-1", "doc-2")));
    }
}
