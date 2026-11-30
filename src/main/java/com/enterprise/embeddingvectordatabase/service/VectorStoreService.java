package com.enterprise.embeddingvectordatabase.service;

import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class VectorStoreService {

    private final VectorStore vectorStore;

    public VectorStoreService(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    /**
     * Stores individual text with validated metadata.
     */
    public void storeText(String text, Map<String, Object> metadata) {

        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException(
                    "Text cannot be null or empty"
            );
        }

        Map<String, Object> validatedMetadata =
                validateAndCopyMetadata(metadata);

        Document document = new Document(text, validatedMetadata);

        vectorStore.add(List.of(document));
    }

    /**
     * Stores processed document chunks after validating their metadata.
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

            validateAndCopyMetadata(document.getMetadata());

            validatedDocuments.add(document);
        }

        vectorStore.add(validatedDocuments);
    }

    /**
     * Searches for similar documents using vector similarity.
     */
    public List<Document> searchSimilarText(String query, int topK) {

        validateSearchParameters(query, topK);

        SearchRequest searchRequest = SearchRequest.builder()
                .query(query)
                .topK(topK)
                .build();

        return vectorStore.similaritySearch(searchRequest);
    }

    /**
     * Searches for similar documents using vector similarity
     * and a metadata filter expression.
     *
     * Example filter:
     * source == 'document.pdf'
     */
    public List<Document> searchSimilarText(
            String query,
            int topK,
            String filterExpression) {

        validateSearchParameters(query, topK);

        if (filterExpression == null || filterExpression.isBlank()) {
            throw new IllegalArgumentException(
                    "Metadata filter expression cannot be null or empty"
            );
        }

        SearchRequest searchRequest = SearchRequest.builder()
                .query(query)
                .topK(topK)
                .filterExpression(filterExpression.trim())
                .build();

        return vectorStore.similaritySearch(searchRequest);
    }

    /**
     * Validates common search parameters.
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
     * Validates metadata and creates a defensive copy.
     *
     * Supported values:
     * String, Boolean, and Number.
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