package com.enterprise.embeddingvectordatabase.service;

import org.springframework.ai.document.Document;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Feature 29: Semantic duplicate retrieval filtering.
 *
 * Preserves the earliest candidate and removes subsequent candidates
 * whose embedding cosine similarity meets the configured threshold.
 */
@Service
public class SemanticDuplicateFilteringService {

    private final EmbeddingService embeddingService;

    public SemanticDuplicateFilteringService(
            EmbeddingService embeddingService) {

        this.embeddingService = Objects.requireNonNull(
                embeddingService,
                "EmbeddingService cannot be null"
        );
    }

    public List<Document> filterDuplicates(
            List<Document> candidates,
            double similarityThreshold) {

        if (candidates == null) {
            throw new IllegalArgumentException(
                    "Candidates cannot be null"
            );
        }

        if (!Double.isFinite(similarityThreshold)
                || similarityThreshold < 0.0
                || similarityThreshold > 1.0) {

            throw new IllegalArgumentException(
                    "Similarity threshold must be between 0.0 and 1.0"
            );
        }

        if (candidates.isEmpty()) {
            return List.of();
        }

        if (candidates.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException(
                    "Candidates must not contain null documents"
            );
        }

        List<Document> original = List.copyOf(candidates);

        if (original.size() == 1) {
            validateDocumentText(original.get(0));
            return original;
        }

        List<String> texts = original.stream()
                .map(document -> {
                    validateDocumentText(document);
                    return document.getText();
                })
                .toList();

        List<float[]> embeddings =
                embeddingService.generateEmbeddings(texts);

        validateEmbeddings(embeddings, original.size());

        List<Document> uniqueDocuments = new ArrayList<>();
        List<float[]> uniqueEmbeddings = new ArrayList<>();

        for (int candidateIndex = 0;
                candidateIndex < original.size();
                candidateIndex++) {

            float[] candidateEmbedding = embeddings.get(candidateIndex);

            boolean duplicate = false;

            for (float[] acceptedEmbedding : uniqueEmbeddings) {

                double similarity = cosineSimilarity(
                        candidateEmbedding,
                        acceptedEmbedding
                );

                if (similarity >= similarityThreshold) {
                    duplicate = true;
                    break;
                }
            }

            if (!duplicate) {
                uniqueDocuments.add(original.get(candidateIndex));
                uniqueEmbeddings.add(candidateEmbedding);
            }
        }

        return List.copyOf(uniqueDocuments);
    }

    private void validateDocumentText(Document document) {

        if (document.getText() == null
                || document.getText().isBlank()) {

            throw new IllegalArgumentException(
                    "Candidate documents must contain non-empty text"
            );
        }
    }

    private void validateEmbeddings(
            List<float[]> embeddings,
            int expectedCount) {

        if (embeddings == null
                || embeddings.size() != expectedCount) {

            throw new IllegalStateException(
                    "Semantic filtering received an invalid number of embeddings"
            );
        }

        int expectedDimensions = -1;

        for (float[] embedding : embeddings) {

            if (embedding == null || embedding.length == 0) {
                throw new IllegalStateException(
                        "Semantic filtering received an empty embedding"
                );
            }

            if (expectedDimensions == -1) {
                expectedDimensions = embedding.length;
            } else if (embedding.length != expectedDimensions) {
                throw new IllegalStateException(
                        "Semantic filtering embedding dimensions do not match"
                );
            }

            double magnitudeSquared = 0.0;

            for (float value : embedding) {

                if (!Float.isFinite(value)) {
                    throw new IllegalStateException(
                            "Semantic filtering embedding contains an invalid value"
                    );
                }

                magnitudeSquared += (double) value * value;
            }

            if (!Double.isFinite(magnitudeSquared)
                    || magnitudeSquared <= 0.0) {

                throw new IllegalStateException(
                        "Semantic filtering embedding has zero or invalid magnitude"
                );
            }
        }
    }

    private double cosineSimilarity(
            float[] first,
            float[] second) {

        if (first.length != second.length) {
            throw new IllegalArgumentException(
                    "Embedding dimensions must match"
            );
        }

        double dotProduct = 0.0;
        double firstMagnitude = 0.0;
        double secondMagnitude = 0.0;

        for (int i = 0; i < first.length; i++) {

            dotProduct += (double) first[i] * second[i];
            firstMagnitude += (double) first[i] * first[i];
            secondMagnitude += (double) second[i] * second[i];
        }

        double denominator =
                Math.sqrt(firstMagnitude) * Math.sqrt(secondMagnitude);

        if (!Double.isFinite(denominator) || denominator == 0.0) {
            throw new IllegalStateException(
                    "Cannot calculate semantic cosine similarity"
            );
        }

        return dotProduct / denominator;
    }
}