package com.enterprise.embeddingvectordatabase.controller;

import com.enterprise.embeddingvectordatabase.service.EmbeddingService;
import com.enterprise.embeddingvectordatabase.service.VectorStoreService;

import org.springframework.ai.document.Document;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/embeddings")
public class EmbeddingController {

    private final EmbeddingService embeddingService;
    private final VectorStoreService vectorStoreService;

    public EmbeddingController(
            EmbeddingService embeddingService,
            VectorStoreService vectorStoreService) {

        this.embeddingService = embeddingService;
        this.vectorStoreService = vectorStoreService;
    }

    // Generate embedding
    @PostMapping("/generate")
    public Map<String, Object> generateEmbedding(
            @RequestBody Map<String, String> request) {

        String text = request.get("text");

        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Text cannot be empty");
        }

        float[] embedding = embeddingService.generateEmbedding(text);

        return Map.of(
                "success", true,
                "dimensions", embedding.length,
                "embedding", embedding
        );
    }

    // Store text in PostgreSQL pgvector
    @PostMapping("/store")
    public Map<String, Object> storeText(
            @RequestBody Map<String, String> request) {

        String text = request.get("text");

        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Text cannot be empty");
        }

        Map<String, Object> metadata = Map.of(
                "source", request.getOrDefault("source", "manual")
        );

        vectorStoreService.storeText(text, metadata);

        return Map.of(
                "success", true,
                "message", "Document stored successfully"
        );
    }

    // Search similar documents
    @PostMapping("/search")
    public List<Document> searchSimilarText(
            @RequestBody Map<String, Object> request) {

        Object queryValue = request.get("query");
        if (queryValue != null && !(queryValue instanceof String)) {
            throw new IllegalArgumentException("Search query must be a string");
        }
        String query = (String) queryValue;

        if (query == null || query.isBlank()) {
            throw new IllegalArgumentException("Search query cannot be empty");
        }

        Object topKValue = request.get("topK");
        if (topKValue != null && !(topKValue instanceof Number)) {
            throw new IllegalArgumentException("topK must be a number");
        }

        int topK = topKValue == null
                ? 5
                : ((Number) topKValue).intValue();

        if (topK < 1 || topK > 100) {
            throw new IllegalArgumentException("topK must be between 1 and 100");
        }

        return vectorStoreService.searchSimilarText(query, topK);
    }
}