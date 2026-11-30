
package com.enterprise.embeddingvectordatabase.service;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class EmbeddingService {

    private static final Logger logger =
            LoggerFactory.getLogger(EmbeddingService.class);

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

        logger.debug("Starting embedding generation for single text");

        float[] embedding;

        try {
            embedding = embeddingModel.embed(text);
        } catch (RuntimeException exception) {
            logger.error("Failed to generate embedding for single text",
                    exception);

            throw new IllegalStateException(
                    "Embedding generation failed",
                    exception
            );
        }

        validateEmbedding(embedding);

        logger.debug("Successfully generated embedding with {} dimensions",
                embedding.length);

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

        logger.debug("Starting batch embedding generation for {} texts",
                texts.size());

        List<float[]> embeddings;

        try {
            embeddings = embeddingModel.embed(texts);
        } catch (RuntimeException exception) {
            logger.error("Failed to generate embeddings for batch of {} texts",
                    texts.size(), exception);

            throw new IllegalStateException(
                    "Batch embedding generation failed",
                    exception
            );
        }

        if (embeddings == null || embeddings.size() != texts.size()) {
            throw new IllegalStateException(
                    "Embedding model returned an unexpected number of vectors"
            );
        }

        for (float[] embedding : embeddings) {
            validateEmbedding(embedding);
        }

        logger.debug("Successfully generated {} embeddings",
                embeddings.size());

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
