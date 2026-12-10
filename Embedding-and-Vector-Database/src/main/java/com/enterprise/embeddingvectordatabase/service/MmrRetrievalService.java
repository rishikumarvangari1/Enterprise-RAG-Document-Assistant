package com.enterprise.embeddingvectordatabase.service;

import org.springframework.ai.document.Document;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Feature 26: Maximal Marginal Relevance retrieval.
 *
 * Balances query relevance against redundancy between selected documents.
 */
@Service
public class MmrRetrievalService {

    private final EmbeddingService embeddingService;

    public MmrRetrievalService(EmbeddingService embeddingService) {
        this.embeddingService = Objects.requireNonNull(
                embeddingService,
                "EmbeddingService cannot be null"
        );
    }

    public List<Document> selectDiversified(
            String query,
            List<Document> candidates,
            int topK,
            double lambda) {

        if (query == null || query.isBlank()) {
            throw new IllegalArgumentException("Query cannot be empty");
        }

        if (candidates == null) {
            throw new IllegalArgumentException("Candidates cannot be null");
        }

        if (topK < 1) {
            throw new IllegalArgumentException("topK must be positive");
        }

        if (!Double.isFinite(lambda) || lambda < 0.0 || lambda > 1.0) {
            throw new IllegalArgumentException(
                    "MMR lambda must be between 0.0 and 1.0"
            );
        }

        if (candidates.isEmpty()) {
            return List.of();
        }

        int selectionCount = Math.min(topK, candidates.size());

        if (selectionCount == candidates.size()) {
            return List.copyOf(candidates);
        }

        List<String> texts = candidates.stream()
                .map(document -> {
                    if (document == null
                            || document.getText() == null
                            || document.getText().isBlank()) {
                        throw new IllegalArgumentException(
                                "MMR candidates must contain non-empty document text"
                        );
                    }
                    return document.getText();
                })
                .toList();

        float[] queryEmbedding =
                embeddingService.generateEmbedding(query);

        List<float[]> documentEmbeddings =
                embeddingService.generateEmbeddings(texts);

        if (documentEmbeddings == null
                || documentEmbeddings.size() != candidates.size()) {
            throw new IllegalStateException(
                    "MMR received an invalid number of document embeddings"
            );
        }

        validateVector(queryEmbedding);

        for (float[] embedding : documentEmbeddings) {
            validateVector(embedding);

            if (embedding.length != queryEmbedding.length) {
                throw new IllegalStateException(
                        "MMR embedding dimensions do not match"
                );
            }
        }

        List<Double> relevanceScores = new ArrayList<>();

        for (float[] embedding : documentEmbeddings) {
            relevanceScores.add(cosineSimilarity(queryEmbedding, embedding));
        }

        List<Integer> selectedIndexes = new ArrayList<>();
        boolean[] selected = new boolean[candidates.size()];

        // The first document is the most relevant to the query.
        int firstIndex = 0;

        for (int i = 1; i < relevanceScores.size(); i++) {
            if (relevanceScores.get(i) > relevanceScores.get(firstIndex)) {
                firstIndex = i;
            }
        }

        selectedIndexes.add(firstIndex);
        selected[firstIndex] = true;

        // Select remaining documents using relevance minus redundancy.
        while (selectedIndexes.size() < selectionCount) {

            int bestIndex = -1;
            double bestScore = Double.NEGATIVE_INFINITY;

            for (int candidateIndex = 0;
                    candidateIndex < candidates.size();
                    candidateIndex++) {

                if (selected[candidateIndex]) {
                    continue;
                }

                double maximumRedundancy = Double.NEGATIVE_INFINITY;

                for (int selectedIndex : selectedIndexes) {
                    double similarity = cosineSimilarity(
                            documentEmbeddings.get(candidateIndex),
                            documentEmbeddings.get(selectedIndex)
                    );

                    maximumRedundancy = Math.max(
                            maximumRedundancy,
                            similarity
                    );
                }

                double mmrScore =
                        lambda * relevanceScores.get(candidateIndex)
                        - (1.0 - lambda) * maximumRedundancy;

                // Strict comparison preserves original order for ties.
                if (mmrScore > bestScore) {
                    bestScore = mmrScore;
                    bestIndex = candidateIndex;
                }
            }

            if (bestIndex < 0) {
                break;
            }

            selected[bestIndex] = true;
            selectedIndexes.add(bestIndex);
        }

        return selectedIndexes.stream()
                .map(candidates::get)
                .toList();
    }

    private void validateVector(float[] vector) {

        if (vector == null || vector.length == 0) {
            throw new IllegalStateException(
                    "MMR received an empty embedding"
            );
        }

        double magnitudeSquared = 0.0;

        for (float value : vector) {
            if (!Float.isFinite(value)) {
                throw new IllegalStateException(
                        "MMR embedding contains an invalid numeric value"
                );
            }

            magnitudeSquared += (double) value * value;
        }

        if (!Double.isFinite(magnitudeSquared)
                || magnitudeSquared <= 0.0) {
            throw new IllegalStateException(
                    "MMR embedding has zero or invalid magnitude"
            );
        }
    }

    private double cosineSimilarity(float[] first, float[] second) {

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
                    "Cannot calculate cosine similarity"
            );
        }

        return dotProduct / denominator;
    }
}
