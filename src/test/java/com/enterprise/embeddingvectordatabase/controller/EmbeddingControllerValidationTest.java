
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
}
