
package com.enterprise.embeddingvectordatabase.service;

import java.util.List;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class EmbeddingService {

    private final EmbeddingModel embeddingModel;

    @Value("${spring.ai.vectorstore.pgvector.dimensions:768}")
    private int expectedDimensions = 768;

    public EmbeddingService(EmbeddingModel embeddingModel) {
        this.embeddingModel = embeddingModel;
    }

    // Generate embedding for a single text
    public float[] generateEmbedding(String text) {

        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException(
                    "Input text cannot be null or empty"
            );
        }

        float[] embedding = embeddingModel.embed(text);

        validateEmbedding(embedding);

        return embedding;
    }

    // Generate embeddings for multiple texts
    public List<float[]> generateEmbeddings(List<String> texts) {

        if (texts == null || texts.isEmpty()) {
            throw new IllegalArgumentException(
                    "Input text list cannot be null or empty"
            );
        }

        for (String text : texts) {
            if (text == null || text.isBlank()) {
                throw new IllegalArgumentException(
                        "Input text list cannot contain null or blank values"
                );
            }
        }

        List<float[]> embeddings = embeddingModel.embed(texts);

        if (embeddings == null || embeddings.size() != texts.size()) {
            throw new IllegalStateException(
                    "Embedding model returned an unexpected number of vectors"
            );
        }

        for (float[] embedding : embeddings) {
            validateEmbedding(embedding);
        }

        return embeddings;
    }

    // Validate embedding vector
    private void validateEmbedding(float[] embedding) {

        if (embedding == null || embedding.length == 0) {
            throw new IllegalStateException(
                    "Embedding model returned an empty vector"
            );
        }

        if (expectedDimensions <= 0) {
            throw new IllegalStateException(
                    "Expected embedding dimensions must be positive"
            );
        }

        if (embedding.length != expectedDimensions) {
            throw new IllegalStateException(
                    "Invalid embedding dimensions. Expected "
                            + expectedDimensions
                            + " but received "
                            + embedding.length
            );
        }

        for (float value : embedding) {
            if (!Float.isFinite(value)) {
                throw new IllegalStateException(
                        "Embedding contains an invalid numeric value"
                );
            }
        }
    }
}
