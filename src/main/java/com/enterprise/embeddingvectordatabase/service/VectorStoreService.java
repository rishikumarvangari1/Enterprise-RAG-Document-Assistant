
package com.enterprise.embeddingvectordatabase.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class VectorStoreService {

    private final VectorStore vectorStore;
    private final EmbeddingModelVersionService modelVersionService;

    @Autowired
    public VectorStoreService(
            VectorStore vectorStore,
            EmbeddingModelVersionService modelVersionService) {

        this.vectorStore = vectorStore;
        this.modelVersionService = modelVersionService != null
                ? modelVersionService
                : new EmbeddingModelVersionService();
    }

    // Backward-compatible constructor for existing tests.
    public VectorStoreService(VectorStore vectorStore) {
        this(vectorStore, new EmbeddingModelVersionService());
    }

    /**
     * Stores text and returns its generated document ID.
     */
    public String storeText(String text, Map<String, Object> metadata) {

        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException(
                    "Text cannot be null or empty"
            );
        }

        Map<String, Object> validatedMetadata =
                validateAndCopyMetadata(metadata);

        Map<String, Object> trackedMetadata =
                modelVersionService.addModelVersionMetadata(
                        validatedMetadata
                );

        String documentId = UUID.randomUUID().toString();

        Document document = new Document(
                documentId,
                text,
                trackedMetadata
        );

        vectorStore.add(List.of(document));

        return documentId;
    }

    /**
     * Stores multiple documents with embedding model tracking metadata.
     */
    public void storeDocuments(List<Document> documents) {

        if (documents == null || documents.isEmpty()) {
            throw new IllegalArgumentException(
                    "No documents to store"
            );
        }

        List<Document> validatedDocuments =
                new ArrayList<>(documents.size());

        for (Document document : documents) {

            if (document == null) {
                throw new IllegalArgumentException(
                        "Document list cannot contain null values"
                );
            }

            Map<String, Object> validatedMetadata =
                    validateAndCopyMetadata(document.getMetadata());

            Map<String, Object> trackedMetadata =
                    modelVersionService.addModelVersionMetadata(
                            validatedMetadata
                    );

            validatedDocuments.add(
                    new Document(
                            document.getId(),
                            document.getText(),
                            trackedMetadata
                    )
            );
        }

        vectorStore.add(validatedDocuments);
    }

    /**
     * Updates an existing document using its ID.
     */
    public void updateDocument(
            String id,
            String text,
            Map<String, Object> metadata) {

        String validatedId = validateDocumentId(id);

        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException(
                    "Text cannot be null or empty"
            );
        }

        Map<String, Object> validatedMetadata =
                validateAndCopyMetadata(metadata);

        Map<String, Object> trackedMetadata =
                modelVersionService.addModelVersionMetadata(
                        validatedMetadata
                );

        Document updatedDocument = new Document(
                validatedId,
                text,
                trackedMetadata
        );

        vectorStore.add(List.of(updatedDocument));
    }

    /**
     * Deletes one document using its ID.
     */
    public void deleteDocument(String id) {

        String validatedId = validateDocumentId(id);

        vectorStore.delete(List.of(validatedId));
    }

    /**
     * Deletes multiple documents using their IDs.
     */
    public void deleteDocuments(List<String> ids) {

        if (ids == null || ids.isEmpty()) {
            throw new IllegalArgumentException(
                    "Document IDs cannot be null or empty"
            );
        }

        List<String> validatedIds = new ArrayList<>(ids.size());

        for (String id : ids) {

            String validatedId = validateDocumentId(id);

            if (validatedIds.contains(validatedId)) {
                throw new IllegalArgumentException(
                        "Duplicate document ID: " + validatedId
                );
            }

            validatedIds.add(validatedId);
        }

        vectorStore.delete(validatedIds);
    }

    /**
     * Validates a document ID and returns its trimmed value.
     */
    private String validateDocumentId(String id) {

        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException(
                    "Document ID cannot be null or empty"
            );
        }

        return id.trim();
    }

    /**
     * Searches similar documents.
     */
    public List<Document> searchSimilarText(String query, int topK) {
        return searchSimilarText(query, topK, 0.0);
    }

    /**
     * Searches similar documents with a similarity threshold.
     */
    public List<Document> searchSimilarText(
            String query,
            int topK,
            double similarityThreshold) {

        validateSearchParameters(query, topK);
        validateSimilarityThreshold(similarityThreshold);

        SearchRequest searchRequest = SearchRequest.builder()
                .query(query)
                .topK(topK)
                .similarityThreshold(similarityThreshold)
                .build();

        return vectorStore.similaritySearch(searchRequest);
    }

    /**
     * Searches documents using a metadata filter.
     */
    public List<Document> searchSimilarText(
            String query,
            int topK,
            String filterExpression) {

        return searchSimilarText(
                query,
                topK,
                filterExpression,
                0.0
        );
    }

    /**
     * Searches documents using metadata filter and similarity threshold.
     */
    public List<Document> searchSimilarText(
            String query,
            int topK,
            String filterExpression,
            double similarityThreshold) {

        validateSearchParameters(query, topK);
        validateSimilarityThreshold(similarityThreshold);

        if (filterExpression == null || filterExpression.isBlank()) {
            throw new IllegalArgumentException(
                    "Metadata filter expression cannot be null or empty"
            );
        }

        SearchRequest searchRequest = SearchRequest.builder()
                .query(query)
                .topK(topK)
                .filterExpression(filterExpression.trim())
                .similarityThreshold(similarityThreshold)
                .build();

        return vectorStore.similaritySearch(searchRequest);
    }

    /**
     * Validates search parameters.
     */
    private void validateSearchParameters(String query, int topK) {

        if (query == null || query.isBlank()) {
            throw new IllegalArgumentException(
                    "Search query cannot be null or empty"
            );
        }

        if (topK <= 0) {
            throw new IllegalArgumentException(
                    "Top K must be greater than zero"
            );
        }
    }

    /**
     * Validates the similarity threshold.
     */
    private void validateSimilarityThreshold(double similarityThreshold) {

        if (!Double.isFinite(similarityThreshold)
                || similarityThreshold < 0.0
                || similarityThreshold > 1.0) {

            throw new IllegalArgumentException(
                    "Similarity threshold must be between 0.0 and 1.0"
            );
        }
    }

    /**
     * Validates and copies metadata.
     */
    private Map<String, Object> validateAndCopyMetadata(
            Map<String, Object> metadata) {

        Map<String, Object> validatedMetadata =
                new LinkedHashMap<>();

        if (metadata == null) {
            return validatedMetadata;
        }

        for (Map.Entry<String, Object> entry : metadata.entrySet()) {

            String key = entry.getKey();
            Object value = entry.getValue();

            if (key == null || key.isBlank()) {
                throw new IllegalArgumentException(
                        "Metadata keys cannot be null or blank"
                );
            }

            String normalizedKey = key.trim();

            if (validatedMetadata.containsKey(normalizedKey)) {
                throw new IllegalArgumentException(
                        "Duplicate metadata key: " + normalizedKey
                );
            }

            if (value == null) {
                throw new IllegalArgumentException(
                        "Metadata values cannot be null"
                );
            }

            if (!(value instanceof String)
                    && !(value instanceof Boolean)
                    && !(value instanceof Number)) {

                throw new IllegalArgumentException(
                        "Unsupported metadata value type for key: "
                                + normalizedKey
                );
            }

            if (value instanceof Double number
                    && !Double.isFinite(number)) {

                throw new IllegalArgumentException(
                        "Metadata cannot contain NaN or infinity"
                );
            }

            if (value instanceof Float number
                    && !Float.isFinite(number)) {

                throw new IllegalArgumentException(
                        "Metadata cannot contain NaN or infinity"
                );
            }

            validatedMetadata.put(normalizedKey, value);
        }

        return validatedMetadata;
    }
}
