
package com.enterprise.embeddingvectordatabase.service;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.stereotype.Service;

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
}
