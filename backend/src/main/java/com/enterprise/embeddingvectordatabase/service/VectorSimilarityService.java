package com.enterprise.embeddingvectordatabase.service;

import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Computes vector similarity and distance metrics with strict validation
 * for dimensions, finiteness (no NaN/Infinity), and zero-magnitude protection.
 */
@Service
public class VectorSimilarityService {

    public enum Metric {
        COSINE,
        EUCLIDEAN,
        DOT_PRODUCT
    }

    public Metric parseMetric(String rawMetric) {
        if (rawMetric == null || rawMetric.isBlank()) {
            return Metric.COSINE;
        }
        try {
            return Metric.valueOf(rawMetric.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(
                    "Unsupported similarity metric: " + rawMetric
                            + ". Supported values: COSINE, EUCLIDEAN, DOT_PRODUCT");
        }
    }

    public double cosineSimilarity(float[] first, float[] second) {
        validatePair(first, second);
        double dot = 0.0;
        double normA = 0.0;
        double normB = 0.0;
        for (int i = 0; i < first.length; i++) {
            dot += (double) first[i] * second[i];
            normA += (double) first[i] * first[i];
            normB += (double) second[i] * second[i];
        }
        double denom = Math.sqrt(normA) * Math.sqrt(normB);
        if (!Double.isFinite(denom) || denom == 0.0) {
            throw new IllegalArgumentException("Cannot compute cosine similarity for a zero vector");
        }
        return dot / denom;
    }

    public double euclideanDistance(float[] first, float[] second) {
        validatePair(first, second);
        double sum = 0.0;
        for (int i = 0; i < first.length; i++) {
            double diff = (double) first[i] - second[i];
            sum += diff * diff;
        }
        return Math.sqrt(sum);
    }

    public double dotProduct(float[] first, float[] second) {
        validatePair(first, second);
        double dot = 0.0;
        for (int i = 0; i < first.length; i++) {
            dot += (double) first[i] * second[i];
        }
        return dot;
    }

    public Map<String, Object> compare(float[] first, float[] second, Metric metric) {
        validatePair(first, second);
        Metric effectiveMetric = metric == null ? Metric.COSINE : metric;
        double score = switch (effectiveMetric) {
            case COSINE -> cosineSimilarity(first, second);
            case EUCLIDEAN -> euclideanDistance(first, second);
            case DOT_PRODUCT -> dotProduct(first, second);
        };
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("metric", effectiveMetric.name());
        result.put("score", score);
        result.put("dimensions", first.length);
        return result;
    }

    public void validatePair(float[] first, float[] second) {
        validateVector(first, "First vector");
        validateVector(second, "Second vector");
        if (first.length != second.length) {
            throw new IllegalArgumentException(
                    "Vector dimensions must match: " + first.length + " vs " + second.length);
        }
    }

    private void validateVector(float[] vector, String label) {
        if (vector == null || vector.length == 0) {
            throw new IllegalArgumentException(label + " cannot be null or empty");
        }
        for (float value : vector) {
            if (!Float.isFinite(value)) {
                throw new IllegalArgumentException(label + " contains NaN or Infinity");
            }
        }
    }
}
