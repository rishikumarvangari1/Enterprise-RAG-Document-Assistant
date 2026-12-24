package com.enterprise.embeddingvectordatabase.config;

import jakarta.annotation.PostConstruct;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.Locale;

@Component
@ConfigurationProperties(prefix = "spring.ai.vectorstore.pgvector")
public class PgVectorIndexProperties {

    private String indexType = "HNSW";
    private String distanceType = "COSINE_DISTANCE";

    @PostConstruct
    public void validateConfiguration() {

        if (indexType == null || indexType.isBlank()) {
            throw new IllegalStateException(
                    "PGVector index type must not be empty"
            );
        }

        if (distanceType == null || distanceType.isBlank()) {
            throw new IllegalStateException(
                    "PGVector distance type must not be empty"
            );
        }

        indexType = indexType.trim().toUpperCase(Locale.ROOT);
        distanceType = distanceType.trim().toUpperCase(Locale.ROOT);

        try {
            PgVectorStore.PgIndexType.valueOf(indexType);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException(
                    "Unsupported PGVector index type: " + indexType
                    + ". Supported values: HNSW, IVFFLAT, NONE",
                    exception
            );
        }

        try {
            PgVectorStore.PgDistanceType.valueOf(distanceType);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException(
                    "Unsupported PGVector distance type: " + distanceType
                    + ". Supported values: COSINE_DISTANCE, "
                    + "EUCLIDEAN_DISTANCE, NEGATIVE_INNER_PRODUCT",
                    exception
            );
        }
    }

    public String getIndexType() {
        return indexType;
    }

    public void setIndexType(String indexType) {
        this.indexType = indexType;
    }

    public String getDistanceType() {
        return distanceType;
    }

    public void setDistanceType(String distanceType) {
        this.distanceType = distanceType;
    }
}