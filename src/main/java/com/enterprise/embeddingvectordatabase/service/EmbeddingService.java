
package com.enterprise.embeddingvectordatabase.service;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class EmbeddingService {

    private final EmbeddingModel embeddingModel;

    public EmbeddingService(EmbeddingModel embeddingModel) {
        this.embeddingModel = embeddingModel;
    }

    public float[] generateEmbedding(String text) {

        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException(
                    "Input text cannot be null or empty"
            );
        }

        float[] embedding = embeddingModel.embed(text);

        if (embedding == null || embedding.length == 0) {
            throw new IllegalStateException(
                    "Embedding model returned an empty vector"
            );
        }

        return embedding;
    }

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
            if (embedding == null || embedding.length == 0) {
                throw new IllegalStateException(
                        "Embedding model returned an empty vector"
                );
            }
        }

        return embeddings;
    }
}
