
package com.enterprise.embeddingvectordatabase.controller;

import com.enterprise.embeddingvectordatabase.collection.DocumentCollectionService;
import com.enterprise.embeddingvectordatabase.service.EmbeddingService;
import com.enterprise.embeddingvectordatabase.service.VectorStoreService;
import com.enterprise.embeddingvectordatabase.service.VectorSimilarityService;
import com.enterprise.embeddingvectordatabase.service.HybridSearchService;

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
    private final DocumentCollectionService collectionService;
    private final HybridSearchService hybridSearchService;
    private final VectorSimilarityService similarityService;

    @org.springframework.beans.factory.annotation.Autowired
    public EmbeddingController(
            EmbeddingService embeddingService,
            VectorStoreService vectorStoreService,
            DocumentCollectionService collectionService,
            HybridSearchService hybridSearchService,
            VectorSimilarityService similarityService) {

        this.embeddingService = embeddingService;
        this.vectorStoreService = vectorStoreService;
        this.collectionService = collectionService;
        this.hybridSearchService = hybridSearchService;
        this.similarityService = similarityService == null
                ? new VectorSimilarityService()
                : similarityService;
    }

    // Backward-compatible constructors for existing unit tests.
    public EmbeddingController(
            EmbeddingService embeddingService,
            VectorStoreService vectorStoreService,
            DocumentCollectionService collectionService,
            HybridSearchService hybridSearchService) {

        this(embeddingService, vectorStoreService, collectionService, hybridSearchService, new VectorSimilarityService());
    }

    public EmbeddingController(
            EmbeddingService embeddingService,
            VectorStoreService vectorStoreService,
            DocumentCollectionService collectionService) {

        this(embeddingService, vectorStoreService, collectionService, null, new VectorSimilarityService());
    }

    public EmbeddingController(
            EmbeddingService embeddingService,
            VectorStoreService vectorStoreService) {

        this(embeddingService, vectorStoreService, null, null, new VectorSimilarityService());
    }
    // Generate embedding using the default or selected model
    @PostMapping("/generate")
    public Map<String, Object> generateEmbedding(
            @RequestBody Map<String, String> request) {

        validateRequest(request);

        String text = request.get("text");

        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException(
                    "Text cannot be empty"
            );
        }

        String model = request.get("model");

        float[] embedding = model == null || model.isBlank()
                ? embeddingService.generateEmbedding(text)
                : embeddingService.generateEmbedding(text, model);

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("success", true);
        response.put("dimensions", embedding.length);
        response.put("embedding", embedding);

        if (model != null && !model.isBlank()) {
            response.put("model", model.trim());
        }

        return response;
    }

    // Generate batch embeddings using the default or selected model
    @PostMapping("/batch")
    public Map<String, Object> generateBatchEmbeddings(
            @RequestBody Map<String, Object> request) {

        validateRequest(request);

        Object textsValue = request.get("texts");
        if (!(textsValue instanceof List<?> rawTexts) || rawTexts.isEmpty()) {
            throw new IllegalArgumentException("texts must be a non-empty list of strings");
        }

        List<String> texts = new ArrayList<>(rawTexts.size());
        for (Object item : rawTexts) {
            if (!(item instanceof String text) || text.isBlank()) {
                throw new IllegalArgumentException("Every item in texts must be a non-empty string");
            }
            texts.add(text);
        }

        Object modelValue = request.get("model");
        if (modelValue != null && !(modelValue instanceof String)) {
            throw new IllegalArgumentException("model must be a string");
        }
        String model = (String) modelValue;

        List<float[]> embeddings = (model == null || model.isBlank())
                ? embeddingService.generateEmbeddings(texts)
                : embeddingService.generateEmbeddings(texts, model);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("count", embeddings.size());
        response.put("dimensions", embeddings.isEmpty() ? 0 : embeddings.get(0).length);
        response.put("embeddings", embeddings);
        if (model != null && !model.isBlank()) {
            response.put("model", model.trim());
        }
        return response;
    }

    // Inspect active embedding engine configuration and cache status
    @GetMapping("/info")
    public Map<String, Object> getEmbeddingInfo() {
        return embeddingService.getEmbeddingInfo();
    }

    // Vector storage counts (overall or scoped to a collection)
    @GetMapping("/stats")
    public Map<String, Object> getVectorStats(
            @RequestParam(value = "collectionId", required = false) Long collectionId) {

        if (collectionId != null) {
            validateCollectionExists(collectionId);
        }
        long count = vectorStoreService.countVectors(collectionId);
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("totalVectors", count);
        if (collectionId != null) {
            response.put("collectionId", collectionId);
        }
        return response;
    }

    // Check whether a vector document exists by ID
    @GetMapping("/exists/{id}")
    public Map<String, Object> vectorExists(@PathVariable String id) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Document ID cannot be null or empty");
        }
        boolean exists = vectorStoreService.existsById(id);
        return Map.of(
                "success", true,
                "id", id.trim(),
                "exists", exists
        );
    }

    // Paginated vector listing (optional collection filter)
    @GetMapping
    public Map<String, Object> listVectors(
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size,
            @RequestParam(value = "collectionId", required = false) Long collectionId) {

        if (collectionId != null) {
            validateCollectionExists(collectionId);
        }
        List<Document> items = vectorStoreService.listVectors(page, size, collectionId);
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("page", page);
        response.put("size", size);
        response.put("count", items.size());
        response.put("items", items);
        if (collectionId != null) {
            response.put("collectionId", collectionId);
        }
        return response;
    }

    // Batch update vector documents (ADMIN only via PUT /api/embeddings/**)
    @PutMapping("/batch")
    public Map<String, Object> updateDocumentsBatch(
            @RequestBody Map<String, Object> request) {

        validateRequest(request);
        Object rawItems = request.get("documents");
        if (!(rawItems instanceof List<?> list) || list.isEmpty()) {
            throw new IllegalArgumentException("documents must be a non-empty list");
        }

        List<Document> docs = new ArrayList<>(list.size());
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> map)) {
                throw new IllegalArgumentException("Each document entry must be an object");
            }
            Object idValue = map.get("id");
            Object textValue = map.get("text");
            if (!(idValue instanceof String id) || id.isBlank()
                    || !(textValue instanceof String text) || text.isBlank()) {
                throw new IllegalArgumentException("Each document must contain non-empty id and text");
            }
            Map<String, Object> metadata = extractMetadata(map.get("metadata"));
            docs.add(new Document(id.trim(), text, metadata));
        }

        vectorStoreService.updateDocuments(docs);
        return Map.of(
                "success", true,
                "updatedCount", docs.size(),
                "message", "Documents updated successfully"
        );
    }

    // Clear the in-memory embedding cache (ADMIN only via SecurityConfig)
    @PostMapping("/cache/clear")
    public Map<String, Object> clearEmbeddingCache() {
        int evicted = embeddingService.clearCache();
        return Map.of(
                "success", true,
                "evictedEntries", evicted,
                "message", "Embedding cache cleared successfully"
        );
    }

    // Compare similarity or distance between two texts using COSINE, EUCLIDEAN, or DOT_PRODUCT
    @PostMapping("/similarity")
    public Map<String, Object> compareSimilarity(
            @RequestBody Map<String, Object> request) {

        validateRequest(request);

        Object firstValue = request.get("textA");
        Object secondValue = request.get("textB");
        if (!(firstValue instanceof String textA) || textA.isBlank()
                || !(secondValue instanceof String textB) || textB.isBlank()) {
            throw new IllegalArgumentException("Both textA and textB must be non-empty strings");
        }

        Object metricValue = request.get("metric");
        if (metricValue != null && !(metricValue instanceof String)) {
            throw new IllegalArgumentException("metric must be a string");
        }
        VectorSimilarityService.Metric metric =
                similarityService.parseMetric((String) metricValue);

        Object modelValue = request.get("model");
        if (modelValue != null && !(modelValue instanceof String)) {
            throw new IllegalArgumentException("model must be a string");
        }
        String model = (String) modelValue;

        List<float[]> vectors = (model == null || model.isBlank())
                ? embeddingService.generateEmbeddings(List.of(textA, textB))
                : embeddingService.generateEmbeddings(List.of(textA, textB), model);

        if (vectors == null || vectors.size() != 2) {
            throw new IllegalStateException("Expected 2 embeddings for similarity comparison");
        }

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.putAll(similarityService.compare(vectors.get(0), vectors.get(1), metric));
        if (model != null && !model.isBlank()) {
            response.put("model", model.trim());
        }
        return response;
    }

    // Store text in PostgreSQL pgvector
    @PostMapping("/store")
    public Map<String, Object> storeText(
            @RequestBody Map<String, ?> request) {

        validateRequest(request);

        Object textValue = request.get("text");

        if (!(textValue instanceof String text) || text.isBlank()) {
            throw new IllegalArgumentException(
                    "Text cannot be empty"
            );
        }

        Map<String, Object> metadata =
                new LinkedHashMap<>(extractMetadata(request.get("metadata")));

        Object sourceValue = request.get("source");

        if (request.containsKey("source")) {
            if (!(sourceValue instanceof String source)) {
                throw new IllegalArgumentException(
                        "Source must be a string"
                );
            }

            metadata.putIfAbsent("source", source);
        }

        metadata.putIfAbsent("source", "manual");

        Long collectionId = extractCollectionId(request.get("collectionId"));

        String documentId;

        if (collectionId == null) {
            documentId = vectorStoreService.storeText(text, metadata);
        } else {
            validateCollectionExists(collectionId);
            documentId = vectorStoreService.storeText(
                    text, metadata, collectionId);
        }

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("success", true);
        response.put("message", "Document stored successfully");

        if (documentId != null) {
            response.put("id", documentId);
        }

        return response;
    }

    // Search similar documents with optional threshold and collection filtering
    @PostMapping("/search")
    public List<Document> searchSimilarText(
            @RequestBody Map<String, Object> request) {

        validateRequest(request);

        Object queryValue = request.get("query");

        if (!(queryValue instanceof String query) || query.isBlank()) {
            throw new IllegalArgumentException("Search query cannot be empty");
        }

        Object topKValue = request.get("topK");

        if (topKValue != null && !(topKValue instanceof Number)) {
            throw new IllegalArgumentException("topK must be a number");
        }

        int topK = topKValue == null ? 5 : ((Number) topKValue).intValue();

        if (topK < 1 || topK > 100
                || (topKValue instanceof Number number
                && number.doubleValue() != topK)) {
            throw new IllegalArgumentException(
                    "topK must be a whole number between 1 and 100");
        }

        Object thresholdValue = request.get("similarityThreshold");

        if (thresholdValue != null && !(thresholdValue instanceof Number)) {
            throw new IllegalArgumentException(
                    "similarityThreshold must be a number");
        }

        double threshold = thresholdValue == null
                ? 0.0
                : ((Number) thresholdValue).doubleValue();

        if (!Double.isFinite(threshold) || threshold < 0.0 || threshold > 1.0) {
            throw new IllegalArgumentException(
                    "similarityThreshold must be between 0.0 and 1.0");
        }

        Object filterValue = request.get("filterExpression");

        if (filterValue != null && !(filterValue instanceof String)) {
            throw new IllegalArgumentException(
                    "filterExpression must be a string");
        }

        String metadataFilter = (String) filterValue;

        if (metadataFilter != null
                && (metadataFilter.isBlank() || metadataFilter.length() > 2048)) {
            throw new IllegalArgumentException(
                    "filterExpression must contain 1 to 2048 characters");
        }

        Long collectionId = extractCollectionId(request.get("collectionId"));

        if (collectionId != null) {
            validateCollectionExists(collectionId);

            if (metadataFilter != null) {
                String combinedFilter = "(" + metadataFilter.trim()
                        + ") && (collection_id == " + collectionId + ")";

                return vectorStoreService.searchSimilarText(
                        query, topK, combinedFilter, threshold);
            }

            return vectorStoreService.searchSimilarText(
                    query, topK, collectionId, threshold);
        }

        if (metadataFilter != null) {
            if (thresholdValue == null) {
                return vectorStoreService.searchSimilarText(
                        query, topK, metadataFilter);
            }

            return vectorStoreService.searchSimilarText(
                    query, topK, metadataFilter, threshold);
        }

        if (thresholdValue == null) {
            return vectorStoreService.searchSimilarText(query, topK);
        }

        return vectorStoreService.searchSimilarText(query, topK, threshold);
    }
    // Combines semantic vector search with PostgreSQL keyword search.
    @PostMapping("/hybrid-search")
    public List<Document> hybridSearch(
            @RequestBody Map<String, Object> request) {

        validateRequest(request);

        if (hybridSearchService == null) {
            throw new IllegalStateException("Hybrid search service is not configured");
        }

        Object queryValue = request.get("query");
        if (!(queryValue instanceof String query) || query.isBlank()) {
            throw new IllegalArgumentException("Search query cannot be empty");
        }

        if (request.containsKey("filterExpression")) {
            throw new IllegalArgumentException(
                    "filterExpression is not supported by hybrid search yet; use collectionId");
        }

        Object topKValue = request.get("topK");
        if (topKValue != null && !(topKValue instanceof Number)) {
            throw new IllegalArgumentException("topK must be a number");
        }

        int topK = topKValue == null ? 5 : ((Number) topKValue).intValue();
        if (topK < 1 || topK > 100
                || (topKValue instanceof Number number
                && number.doubleValue() != topK)) {
            throw new IllegalArgumentException(
                    "topK must be a whole number between 1 and 100");
        }

        Object thresholdValue = request.get("similarityThreshold");
        if (thresholdValue != null && !(thresholdValue instanceof Number)) {
            throw new IllegalArgumentException("similarityThreshold must be a number");
        }

        double threshold = thresholdValue == null
                ? 0.0
                : ((Number) thresholdValue).doubleValue();

        if (!Double.isFinite(threshold) || threshold < 0 || threshold > 1) {
            throw new IllegalArgumentException(
                    "similarityThreshold must be between 0 and 1");
        }

        Long collectionId = extractCollectionId(request.get("collectionId"));
        if (collectionId != null) {
            validateCollectionExists(collectionId);
        }

        return hybridSearchService.search(
                query.trim(), topK, collectionId, threshold);
    }
    // Check for exact and semantically similar documents (read-only)
    @PostMapping("/check-duplicates")
    public Map<String, Object> checkForDuplicates(
            @RequestBody Map<String, Object> request) {

        validateRequest(request);

        Object textValue = request.get("text");

        if (!(textValue instanceof String text) || text.isBlank()) {
            throw new IllegalArgumentException(
                    "Text cannot be empty"
            );
        }

        Object topKValue = request.get("topK");

        if (topKValue != null && !(topKValue instanceof Number)) {
            throw new IllegalArgumentException(
                    "topK must be a number"
            );
        }

        int topK = topKValue == null
                ? 5
                : ((Number) topKValue).intValue();

        if (topK < 1 || topK > 100
                || (topKValue instanceof Number number
                && number.doubleValue() != topK)) {
            throw new IllegalArgumentException(
                    "topK must be a whole number between 1 and 100"
            );
        }

        Object thresholdValue = request.get("similarityThreshold");

        if (thresholdValue != null
                && !(thresholdValue instanceof Number)) {
            throw new IllegalArgumentException(
                    "similarityThreshold must be a number"
            );
        }

        double similarityThreshold = thresholdValue == null
                ? 0.85
                : ((Number) thresholdValue).doubleValue();

        Long collectionId = extractCollectionId(request.get("collectionId"));

        if (collectionId == null) {
            return vectorStoreService.checkForDuplicates(
                    text, topK, similarityThreshold);
        }

        validateCollectionExists(collectionId);

        return vectorStoreService.checkForDuplicates(
                text, topK, similarityThreshold, collectionId);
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

        if (!(textValue instanceof String text)
                || text.isBlank()) {

            throw new IllegalArgumentException(
                    "Text cannot be null or empty"
            );
        }

        Map<String, Object> metadata =
                extractMetadata(request.get("metadata"));

        Long collectionId = extractCollectionId(request.get("collectionId"));

        if (collectionId == null) {
            vectorStoreService.updateDocument(
                    id,
                    text,
                    metadata
            );
        } else {
            validateCollectionExists(collectionId);
            vectorStoreService.updateDocument(
                    id,
                    text,
                    metadata,
                    collectionId
            );
        }

        return Map.of(
                "success", true,
                "message", "Document updated successfully",
                "id", id.trim()
        );
    }

    // Delete all vector documents belonging to one collection
    @DeleteMapping("/collection/{collectionId}")
    public Map<String, Object> deleteCollectionDocuments(
            @PathVariable Long collectionId) {

        validateCollectionExists(collectionId);
        vectorStoreService.deleteDocumentsByCollection(collectionId);

        return Map.of(
                "success", true,
                "message", "Collection documents deleted successfully",
                "collectionId", collectionId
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

        if (!(idsValue instanceof List<?> rawIds)
                || rawIds.isEmpty()) {

            throw new IllegalArgumentException(
                    "Document IDs cannot be null or empty"
            );
        }

        List<String> ids = new ArrayList<>();

        for (Object value : rawIds) {

            if (!(value instanceof String id)
                    || id.isBlank()) {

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

    // Parse an optional positive whole-number collection ID.
    private Long extractCollectionId(Object value) {

        if (value == null) {
            return null;
        }

        if (!(value instanceof Number number)) {
            throw new IllegalArgumentException(
                    "collectionId must be a positive whole number");
        }

        double numericValue = number.doubleValue();

        if (!Double.isFinite(numericValue)
                || numericValue <= 0
                || numericValue != Math.rint(numericValue)
                || numericValue > Long.MAX_VALUE) {

            throw new IllegalArgumentException(
                    "collectionId must be a positive whole number");
        }

        return number.longValue();
    }

    private void validateCollectionExists(Long collectionId) {

        if (collectionService == null) {
            throw new IllegalStateException(
                    "Collection service is not configured");
        }

        collectionService.findById(collectionId);
    }

    // Convert and validate metadata
    private Map<String, Object> extractMetadata(
            Object metadataValue) {

        if (metadataValue == null) {
            return Map.of();
        }

        if (!(metadataValue instanceof Map<?, ?> rawMetadata)) {
            throw new IllegalArgumentException(
                    "Metadata must be a JSON object"
            );
        }

        Map<String, Object> metadata =
                new LinkedHashMap<>();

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
