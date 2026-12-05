
package com.enterprise.embeddingvectordatabase.controller;

import com.enterprise.embeddingvectordatabase.service.EmbeddingService;
import com.enterprise.embeddingvectordatabase.service.VectorStoreService;

import org.springframework.ai.document.Document;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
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

        validateRequest(request);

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

        validateRequest(request);

        String text = request.get("text");

        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Text cannot be empty");
        }

        Map<String, Object> metadata = Map.of(
                "source", request.getOrDefault("source", "manual")
        );

        String documentId = vectorStoreService.storeText(text, metadata);

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("success", true);
        response.put("message", "Document stored successfully");

        if (documentId != null) {
            response.put("id", documentId);
        }

        return response;
    }

    // Search similar documents
    @PostMapping("/search")
    public List<Document> searchSimilarText(
            @RequestBody Map<String, Object> request) {

        validateRequest(request);

        Object queryValue = request.get("query");

        if (!(queryValue instanceof String query) || query.isBlank()) {
            throw new IllegalArgumentException(
                    "Search query cannot be empty"
            );
        }

        Object topKValue = request.get("topK");

        if (topKValue != null && !(topKValue instanceof Number)) {
            throw new IllegalArgumentException("topK must be a number");
        }

        int topK = topKValue == null
                ? 5
                : ((Number) topKValue).intValue();

        if (topK < 1 || topK > 100) {
            throw new IllegalArgumentException(
                    "topK must be between 1 and 100"
            );
        }

        return vectorStoreService.searchSimilarText(query, topK);
    }

    // Update an existing document
    @PutMapping("/{id}")
    public Map<String, Object> updateDocument(
            @PathVariable String id,
            @RequestBody Map<String, Object> request) {

        validateRequest(request);

        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException(
                    "Document ID cannot be null or empty"
            );
        }

        Object textValue = request.get("text");

        if (!(textValue instanceof String text) || text.isBlank()) {
            throw new IllegalArgumentException(
                    "Text cannot be null or empty"
            );
        }

        Map<String, Object> metadata =
                extractMetadata(request.get("metadata"));

        vectorStoreService.updateDocument(id, text, metadata);

        return Map.of(
                "success", true,
                "message", "Document updated successfully",
                "id", id.trim()
        );
    }

    // Delete one document
    @DeleteMapping("/{id}")
    public Map<String, Object> deleteDocument(
            @PathVariable String id) {

        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException(
                    "Document ID cannot be null or empty"
            );
        }

        vectorStoreService.deleteDocument(id);

        return Map.of(
                "success", true,
                "message", "Document deleted successfully",
                "id", id.trim()
        );
    }

    // Delete multiple documents
    @PostMapping("/delete-batch")
    public Map<String, Object> deleteDocuments(
            @RequestBody Map<String, Object> request) {

        validateRequest(request);

        Object idsValue = request.get("ids");

        if (!(idsValue instanceof List<?> rawIds) || rawIds.isEmpty()) {
            throw new IllegalArgumentException(
                    "Document IDs cannot be null or empty"
            );
        }

        List<String> ids = new ArrayList<>();

        for (Object value : rawIds) {

            if (!(value instanceof String id) || id.isBlank()) {
                throw new IllegalArgumentException(
                        "Every document ID must be a non-empty string"
                );
            }

            ids.add(id.trim());
        }

        vectorStoreService.deleteDocuments(ids);

        return Map.of(
                "success", true,
                "message", "Documents deleted successfully",
                "deletedCount", ids.size()
        );
    }

    // Convert and validate metadata
    private Map<String, Object> extractMetadata(Object metadataValue) {

        if (metadataValue == null) {
            return Map.of();
        }

        if (!(metadataValue instanceof Map<?, ?> rawMetadata)) {
            throw new IllegalArgumentException(
                    "Metadata must be a JSON object"
            );
        }

        Map<String, Object> metadata = new LinkedHashMap<>();

        for (Map.Entry<?, ?> entry : rawMetadata.entrySet()) {

            if (!(entry.getKey() instanceof String key)
                    || key.isBlank()) {
                throw new IllegalArgumentException(
                        "Metadata keys must be non-empty strings"
                );
            }

            metadata.put(key, entry.getValue());
        }

        return metadata;
    }

    // Validate request body
    private void validateRequest(Map<?, ?> request) {

        if (request == null || request.isEmpty()) {
            throw new IllegalArgumentException(
                    "Request body cannot be empty"
            );
        }
    }
}
