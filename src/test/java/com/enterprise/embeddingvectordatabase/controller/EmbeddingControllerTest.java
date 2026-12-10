
package com.enterprise.embeddingvectordatabase.controller;

import com.enterprise.embeddingvectordatabase.service.EmbeddingService;
import com.enterprise.embeddingvectordatabase.service.VectorStoreService;
import com.enterprise.embeddingvectordatabase.service.HybridSearchService;
import com.enterprise.embeddingvectordatabase.collection.DocumentCollectionService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.ai.document.Document;
import com.enterprise.embeddingvectordatabase.collection.DocumentCollection;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.http.MediaType.APPLICATION_JSON;

@ExtendWith(MockitoExtension.class)
class EmbeddingControllerTest {

    @Mock
    private EmbeddingService embeddingService;

    @Mock
    private VectorStoreService vectorStoreService;

    @Mock
    private DocumentCollectionService collectionService;

    @Mock
    private HybridSearchService hybridSearchService;

    @InjectMocks
    private EmbeddingController embeddingController;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(embeddingController)
                .build();
    }

    @Test
    void shouldGenerateEmbeddingSuccessfully() throws Exception {

        when(embeddingService.generateEmbedding("test document"))
                .thenReturn(new float[]{0.1f, 0.2f, 0.3f});

        mockMvc.perform(post("/api/embeddings/generate")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                    "text": "test document"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.dimensions").value(3));

        verify(embeddingService).generateEmbedding("test document");
    }

    @Test
    void shouldStoreDocumentSuccessfully() throws Exception {

        mockMvc.perform(post("/api/embeddings/store")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                    "text": "Spring AI with pgvector",
                                    "source": "junit-test"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message")
                        .value("Document stored successfully"));

        verify(vectorStoreService).storeText(
                eq("Spring AI with pgvector"),
                eq(Map.of("source", "junit-test"))
        );
    }

    @Test
    void shouldSearchSimilarDocumentsSuccessfully() throws Exception {

        Document document = new Document(
                "Spring AI supports semantic search.",
                Map.of("source", "junit-test")
        );

        when(vectorStoreService.searchSimilarText(
                "semantic search",
                5
        )).thenReturn(List.of(document));

        mockMvc.perform(post("/api/embeddings/search")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                    "query": "semantic search",
                                    "topK": 5
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].text")
                        .value("Spring AI supports semantic search."))
                .andExpect(jsonPath("$[0].metadata.source")
                        .value("junit-test"));

        verify(vectorStoreService).searchSimilarText(
                "semantic search",
                5
        );
    }

    @Test
    void shouldStoreDocumentWithAdvancedMetadata() throws Exception {

        mockMvc.perform(post("/api/embeddings/store")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                    "text": "Advanced metadata test",
                                    "source": "api-test",
                                    "metadata": {
                                        "department": "research",
                                        "version": 2,
                                        "verified": true
                                    }
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(vectorStoreService).storeText(
                eq("Advanced metadata test"),
                eq(Map.of(
                        "source", "api-test",
                        "department", "research",
                        "version", 2,
                        "verified", true
                ))
        );
    }

    @Test
    void shouldCheckForDuplicatesWithProvidedParameters() throws Exception {

        Map<String, Object> result = Map.of(
                "duplicateFound", true,
                "exactDuplicateFound", true,
                "semanticDuplicateFound", false,
                "exactDuplicates", List.of(),
                "semanticDuplicates", List.of(),
                "checkedCandidates", 3
        );

        when(vectorStoreService.checkForDuplicates(
                "Spring AI vector database",
                10,
                0.90
        )).thenReturn(result);

        mockMvc.perform(post("/api/embeddings/check-duplicates")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                    "text": "Spring AI vector database",
                                    "topK": 10,
                                    "similarityThreshold": 0.90
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.duplicateFound").value(true))
                .andExpect(jsonPath("$.exactDuplicateFound").value(true))
                .andExpect(jsonPath("$.checkedCandidates").value(3));

        verify(vectorStoreService).checkForDuplicates(
                "Spring AI vector database",
                10,
                0.90
        );
    }

    @Test
    void shouldCheckForDuplicatesUsingDefaultParameters() throws Exception {

        Map<String, Object> result = Map.of(
                "duplicateFound", false,
                "exactDuplicateFound", false,
                "semanticDuplicateFound", false,
                "exactDuplicates", List.of(),
                "semanticDuplicates", List.of(),
                "checkedCandidates", 0
        );

        when(vectorStoreService.checkForDuplicates(
                "New document",
                5,
                0.85
        )).thenReturn(result);

        mockMvc.perform(post("/api/embeddings/check-duplicates")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                    "text": "New document"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.duplicateFound").value(false))
                .andExpect(jsonPath("$.checkedCandidates").value(0));

        verify(vectorStoreService).checkForDuplicates(
                "New document",
                5,
                0.85
        );
    }
    @Test
    void shouldDeleteCollectionDocumentsSuccessfully() throws Exception {

        when(collectionService.findById(7L))
                .thenReturn(new DocumentCollection());

        mockMvc.perform(delete("/api/embeddings/collection/7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.collectionId").value(7))
                .andExpect(jsonPath("$.message")
                        .value("Collection documents deleted successfully"));

        verify(collectionService).findById(7L);
        verify(vectorStoreService).deleteDocumentsByCollection(7L);
    }

    @Test
    void shouldNotDeleteDocumentsWhenCollectionDoesNotExist() {

        when(collectionService.findById(999L))
                .thenThrow(new IllegalArgumentException("Collection not found: 999"));

        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingController.deleteCollectionDocuments(999L)
        );

        verify(collectionService).findById(999L);
        verify(vectorStoreService, never()).deleteDocumentsByCollection(999L);
    }
    @Test
    void shouldPerformHybridSearchSuccessfully() throws Exception {

        Document document = new Document(
                "Hybrid search result",
                Map.of("source", "hybrid-test")
        );

        when(hybridSearchService.search(
                "hybrid search",
                5,
                null,
                0.0
        )).thenReturn(List.of(document));

        mockMvc.perform(post("/api/embeddings/hybrid-search")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                    "query": "  hybrid search  "
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].text")
                        .value("Hybrid search result"))
                .andExpect(jsonPath("$[0].metadata.source")
                        .value("hybrid-test"));

        verify(hybridSearchService).search(
                "hybrid search",
                5,
                null,
                0.0
        );
    }

    @Test
    void shouldRejectHybridSearchWithInvalidTopK() {

        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingController.hybridSearch(
                        Map.of("query", "hybrid search", "topK", 101)
                )
        );

        verify(hybridSearchService, never())
                .search("hybrid search", 101, null, 0.0);
    }

    @Test
    void shouldRejectHybridSearchWithFractionalTopK() {

        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingController.hybridSearch(
                        Map.of("query", "hybrid search", "topK", 2.5)
                )
        );

        verify(hybridSearchService, never())
                .search("hybrid search", 2, null, 0.0);
    }

    @Test
    void shouldRejectHybridSearchWithInvalidSimilarityThreshold() {

        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingController.hybridSearch(
                        Map.of(
                                "query", "hybrid search",
                                "similarityThreshold", 1.1
                        )
                )
        );
    }

    @Test
    void shouldRejectHybridSearchWithUnsupportedFilterExpression() {

        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingController.hybridSearch(
                        Map.of(
                                "query", "hybrid search",
                                "filterExpression", "source == 'manual'"
                        )
                )
        );
    }

    @Test
    void shouldUpdateDocumentSuccessfully() throws Exception {

        mockMvc.perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .put("/api/embeddings/doc-123")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                    "text": "Updated document text",
                                    "metadata": {
                                        "source": "controller-test"
                                    }
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message")
                        .value("Document updated successfully"))
                .andExpect(jsonPath("$.id").value("doc-123"));

        verify(vectorStoreService).updateDocument(
                eq("doc-123"),
                eq("Updated document text"),
                eq(Map.of("source", "controller-test"))
        );
    }

    @Test
    void shouldUpdateDocumentWithinValidatedCollection() throws Exception {
        when(collectionService.findById(5L))
                .thenReturn(new com.enterprise.embeddingvectordatabase.collection.DocumentCollection(
                        5L, "Engineering", "Docs", java.time.Instant.now()));

        mockMvc.perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .put("/api/embeddings/doc-456")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                    "text": "Updated scoped text",
                                    "collectionId": 5,
                                    "metadata": {
                                        "source": "controller-test"
                                    }
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.id").value("doc-456"));

        verify(collectionService).findById(5L);
        verify(vectorStoreService).updateDocument(
                eq("doc-456"),
                eq("Updated scoped text"),
                eq(Map.of("source", "controller-test")),
                eq(5L)
        );
    }

    @Test
    void shouldDeleteDocumentSuccessfully() throws Exception {

        mockMvc.perform(delete("/api/embeddings/doc-123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message")
                        .value("Document deleted successfully"))
                .andExpect(jsonPath("$.id").value("doc-123"));

        verify(vectorStoreService).deleteDocument("doc-123");
    }

    @Test
    void shouldDeleteMultipleDocumentsSuccessfully() throws Exception {

        mockMvc.perform(post("/api/embeddings/delete-batch")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                    "ids": [" doc-101 ", "doc-102"]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message")
                        .value("Documents deleted successfully"))
                .andExpect(jsonPath("$.deletedCount").value(2));

        verify(vectorStoreService).deleteDocuments(
                eq(List.of("doc-101", "doc-102"))
        );
    }

    @Test
    void shouldSearchWithMetadataFilterSuccessfully() throws Exception {

        Document document = new Document(
                "Filtered search result",
                Map.of("source", "manual")
        );

        when(vectorStoreService.searchSimilarText(
                "filtered query",
                5,
                "source == 'manual'"
        )).thenReturn(List.of(document));

        mockMvc.perform(post("/api/embeddings/search")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                    "query": "filtered query",
                                    "topK": 5,
                                    "filterExpression": "source == 'manual'"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].text")
                        .value("Filtered search result"))
                .andExpect(jsonPath("$[0].metadata.source")
                        .value("manual"));

        verify(vectorStoreService).searchSimilarText(
                "filtered query",
                5,
                "source == 'manual'"
        );
    }


    // Phase 8 validation tests: collection IDs and metadata

    @Test
    void shouldRejectStoreWithNonNumericCollectionId() {
        assertThrows(IllegalArgumentException.class,
                () -> embeddingController.storeText(
                        Map.of("text", "valid text", "collectionId", "seven")));
    }

    @Test
    void shouldRejectStoreWithZeroCollectionId() {
        assertThrows(IllegalArgumentException.class,
                () -> embeddingController.storeText(
                        Map.of("text", "valid text", "collectionId", 0)));
    }

    @Test
    void shouldRejectStoreWithNegativeCollectionId() {
        assertThrows(IllegalArgumentException.class,
                () -> embeddingController.storeText(
                        Map.of("text", "valid text", "collectionId", -1)));
    }

    @Test
    void shouldRejectStoreWithFractionalCollectionId() {
        assertThrows(IllegalArgumentException.class,
                () -> embeddingController.storeText(
                        Map.of("text", "valid text", "collectionId", 1.5)));
    }

    @Test
    void shouldRejectStoreWithNaNCollectionId() {
        assertThrows(IllegalArgumentException.class,
                () -> embeddingController.storeText(
                        Map.of("text", "valid text", "collectionId", Double.NaN)));
    }

    @Test
    void shouldRejectStoreWithInfiniteCollectionId() {
        assertThrows(IllegalArgumentException.class,
                () -> embeddingController.storeText(
                        Map.of("text", "valid text",
                                "collectionId", Double.POSITIVE_INFINITY)));
    }

    @Test
    void shouldRejectStoreWithNonObjectMetadata() {
        assertThrows(IllegalArgumentException.class,
                () -> embeddingController.storeText(
                        Map.of("text", "valid text", "metadata", "not-an-object")));
    }

    @Test
    void shouldRejectStoreWithBlankMetadataKey() {
        assertThrows(IllegalArgumentException.class,
                () -> embeddingController.storeText(
                        Map.of("text", "valid text",
                                "metadata", Map.of(" ", "invalid"))));
    }

    @Test
    void shouldRejectStoreWithNonStringMetadataKey() {
        assertThrows(IllegalArgumentException.class,
                () -> embeddingController.storeText(
                        Map.of("text", "valid text",
                                "metadata", Map.of(123, "invalid"))));
    }

    @Test
    void shouldRejectStoreWithNonStringSource() {
        assertThrows(IllegalArgumentException.class,
                () -> embeddingController.storeText(
                        Map.of("text", "valid text", "source", 123)));
    }
}