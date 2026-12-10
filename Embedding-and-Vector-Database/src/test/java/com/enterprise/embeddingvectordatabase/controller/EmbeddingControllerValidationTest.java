
package com.enterprise.embeddingvectordatabase.controller;

import com.enterprise.embeddingvectordatabase.service.EmbeddingService;
import com.enterprise.embeddingvectordatabase.service.VectorStoreService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.ai.document.Document;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmbeddingControllerValidationTest {

    @Mock
    private EmbeddingService embeddingService;

    @Mock
    private VectorStoreService vectorStoreService;

    @InjectMocks
    private EmbeddingController embeddingController;

    // GENERATE VALIDATION TESTS

    @Test
    void shouldRejectMissingTextForGenerate() {
        Map<String, String> request = Map.of();

        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingController.generateEmbedding(request)
        );

        verifyNoInteractions(embeddingService, vectorStoreService);
    }

    @Test
    void shouldRejectBlankTextForGenerate() {
        Map<String, String> request = Map.of("text", " ");

        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingController.generateEmbedding(request)
        );

        verifyNoInteractions(embeddingService, vectorStoreService);
    }

    // STORE VALIDATION TESTS

    @Test
    void shouldRejectMissingTextForStore() {
        Map<String, String> request = Map.of();

        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingController.storeText(request)
        );

        verifyNoInteractions(embeddingService, vectorStoreService);
    }

    @Test
    void shouldRejectBlankTextForStore() {
        Map<String, String> request = Map.of("text", " ");

        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingController.storeText(request)
        );

        verifyNoInteractions(embeddingService, vectorStoreService);
    }

    // SEARCH VALIDATION TESTS

    @Test
    void shouldRejectMissingSearchQuery() {
        Map<String, Object> request = Map.of();

        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingController.searchSimilarText(request)
        );

        verifyNoInteractions(embeddingService, vectorStoreService);
    }

    @Test
    void shouldRejectBlankSearchQuery() {
        Map<String, Object> request = Map.of("query", " ");

        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingController.searchSimilarText(request)
        );

        verifyNoInteractions(embeddingService, vectorStoreService);
    }

    @Test
    void shouldRejectTopKBelowMinimum() {
        Map<String, Object> request = Map.of(
                "query", "Spring AI",
                "topK", 0
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingController.searchSimilarText(request)
        );

        verifyNoInteractions(embeddingService, vectorStoreService);
    }

    @Test
    void shouldRejectTopKAboveMaximum() {
        Map<String, Object> request = Map.of(
                "query", "Spring AI",
                "topK", 101
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingController.searchSimilarText(request)
        );

        verifyNoInteractions(embeddingService, vectorStoreService);
    }

    // DEFAULT TOP-K TEST

    @Test
    void shouldUseDefaultTopKWhenNotProvided() {
        Map<String, Object> request = Map.of(
                "query", "Spring AI"
        );

        when(vectorStoreService.searchSimilarText("Spring AI", 5))
                .thenReturn(List.<Document>of());

        embeddingController.searchSimilarText(request);

        verify(vectorStoreService)
                .searchSimilarText("Spring AI", 5);
    }

    // MINIMUM TOP-K TEST

    @Test
    void shouldAcceptMinimumTopKValue() {
        Map<String, Object> request = Map.of(
                "query", "Spring AI",
                "topK", 1
        );

        when(vectorStoreService.searchSimilarText("Spring AI", 1))
                .thenReturn(List.<Document>of());

        embeddingController.searchSimilarText(request);

        verify(vectorStoreService)
                .searchSimilarText("Spring AI", 1);
    }

    // MAXIMUM TOP-K TEST

    @Test
    void shouldAcceptMaximumTopKValue() {
        Map<String, Object> request = Map.of(
                "query", "Spring AI",
                "topK", 100
        );

        when(vectorStoreService.searchSimilarText("Spring AI", 100))
                .thenReturn(List.<Document>of());

        embeddingController.searchSimilarText(request);

        verify(vectorStoreService)
                .searchSimilarText("Spring AI", 100);
    }

    @Test
    void shouldUseProvidedSimilarityThreshold() {
        Map<String, Object> request = Map.of(
                "query", "Spring AI",
                "topK", 10,
                "similarityThreshold", 0.75
        );

        when(vectorStoreService.searchSimilarText("Spring AI", 10, 0.75))
                .thenReturn(List.<Document>of());

        embeddingController.searchSimilarText(request);

        verify(vectorStoreService)
                .searchSimilarText("Spring AI", 10, 0.75);
    }

    @Test
    void shouldRejectSimilarityThresholdAboveMaximum() {
        Map<String, Object> request = Map.of(
                "query", "Spring AI",
                "similarityThreshold", 1.1
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingController.searchSimilarText(request)
        );

        verifyNoInteractions(embeddingService, vectorStoreService);
    }

    @Test
    void shouldRejectFractionalTopK() {
        Map<String, Object> request = Map.of(
                "query", "Spring AI",
                "topK", 5.5
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingController.searchSimilarText(request)
        );

        verifyNoInteractions(embeddingService, vectorStoreService);
    }
    @Test
    void shouldApplyMetadataFilterThroughController() {
        Map<String, Object> request = Map.of(
                "query", "Spring AI",
                "filterExpression", "source == 'document.pdf'"
        );

        when(vectorStoreService.searchSimilarText(
                "Spring AI", 5, "source == 'document.pdf'"))
                .thenReturn(List.<Document>of());

        embeddingController.searchSimilarText(request);

        verify(vectorStoreService).searchSimilarText(
                "Spring AI", 5, "source == 'document.pdf'");
    }

    @Test
    void shouldApplyMetadataFilterAndSimilarityThreshold() {
        Map<String, Object> request = Map.of(
                "query", "Spring AI",
                "topK", 10,
                "filterExpression", "department == 'research'",
                "similarityThreshold", 0.75
        );

        when(vectorStoreService.searchSimilarText(
                "Spring AI", 10, "department == 'research'", 0.75))
                .thenReturn(List.<Document>of());

        embeddingController.searchSimilarText(request);

        verify(vectorStoreService).searchSimilarText(
                "Spring AI", 10, "department == 'research'", 0.75);
    }

    @Test
    void shouldRejectNonStringMetadataFilter() {
        Map<String, Object> request = Map.of(
                "query", "Spring AI",
                "filterExpression", 123
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingController.searchSimilarText(request)
        );

        verifyNoInteractions(embeddingService, vectorStoreService);
    }

    @Test
    void shouldRejectBlankMetadataFilter() {
        Map<String, Object> request = Map.of(
                "query", "Spring AI",
                "filterExpression", "   "
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingController.searchSimilarText(request)
        );

        verifyNoInteractions(embeddingService, vectorStoreService);
    }}
