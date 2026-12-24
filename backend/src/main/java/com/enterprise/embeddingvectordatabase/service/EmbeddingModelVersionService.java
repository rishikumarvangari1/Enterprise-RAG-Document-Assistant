package com.enterprise.embeddingvectordatabase.service;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class EmbeddingModelVersionService {

    @Value("${app.embedding.default-model:nomic-embed-text:latest}")
    private String modelName = "nomic-embed-text:latest";

    @Value("${app.embedding.model-version:1}")
    private String modelVersion = "1";

    @Value("${app.embedding.provider:ollama}")
    private String provider = "ollama";

    @Value("${spring.ai.vectorstore.pgvector.dimensions:768}")
    private int dimensions = 768;

    /**
     * Adds embedding model information to document metadata.
     *
     * Reserved tracking keys are always overwritten with
     * the currently configured embedding model information.
     */
    public Map<String, Object> addModelVersionMetadata(
            Map<String, Object> metadata) {

        if (dimensions <= 0) {
            throw new IllegalStateException(
                    "Embedding dimensions must be greater than zero"
            );
        }

        if (modelName == null || modelName.isBlank()) {
            throw new IllegalStateException(
                    "Embedding model name is not configured"
            );
        }

        if (modelVersion == null || modelVersion.isBlank()) {
            throw new IllegalStateException(
                    "Embedding model version is not configured"
            );
        }

        Map<String, Object> trackedMetadata =
                new LinkedHashMap<>();

        if (metadata != null) {
            trackedMetadata.putAll(metadata);
        }

        trackedMetadata.put(
                "embedding_model",
                modelName.trim()
        );

        trackedMetadata.put(
                "embedding_model_version",
                modelVersion.trim()
        );

        trackedMetadata.put(
                "embedding_provider",
                provider == null || provider.isBlank()
                        ? "unknown"
                        : provider.trim()
        );

        trackedMetadata.put(
                "embedding_dimensions",
                dimensions
        );

        return trackedMetadata;
    }
}