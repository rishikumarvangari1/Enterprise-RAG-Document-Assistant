package com.enterprise.embeddingvectordatabase.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PgVectorIndexPropertiesTest {

    private PgVectorIndexProperties validConfiguration() {
        PgVectorIndexProperties properties =
                new PgVectorIndexProperties();

        properties.setIndexType("HNSW");
        properties.setDistanceType("COSINE_DISTANCE");

        return properties;
    }

    @Test
    void shouldAcceptDefaultHnswAndCosineConfiguration() {
        assertDoesNotThrow(
                () -> validConfiguration().validateConfiguration()
        );
    }

    @Test
    void shouldAcceptIvfflatIndex() {
        PgVectorIndexProperties properties = validConfiguration();
        properties.setIndexType("IVFFLAT");

        assertDoesNotThrow(properties::validateConfiguration);
    }

    @Test
    void shouldAcceptNoIndex() {
        PgVectorIndexProperties properties = validConfiguration();
        properties.setIndexType("NONE");

        assertDoesNotThrow(properties::validateConfiguration);
    }

    @Test
    void shouldAcceptEuclideanDistance() {
        PgVectorIndexProperties properties = validConfiguration();
        properties.setDistanceType("EUCLIDEAN_DISTANCE");

        assertDoesNotThrow(properties::validateConfiguration);
    }

    @Test
    void shouldAcceptNegativeInnerProduct() {
        PgVectorIndexProperties properties = validConfiguration();
        properties.setDistanceType("NEGATIVE_INNER_PRODUCT");

        assertDoesNotThrow(properties::validateConfiguration);
    }

    @Test
    void shouldNormalizeLowercaseConfiguration() {
        PgVectorIndexProperties properties = validConfiguration();
        properties.setIndexType("hnsw");
        properties.setDistanceType("cosine_distance");

        properties.validateConfiguration();

        assertEquals("HNSW", properties.getIndexType());
        assertEquals("COSINE_DISTANCE", properties.getDistanceType());
    }

    @Test
    void shouldRejectUnsupportedIndexType() {
        PgVectorIndexProperties properties = validConfiguration();
        properties.setIndexType("INVALID");

        assertThrows(
                IllegalStateException.class,
                properties::validateConfiguration
        );
    }

    @Test
    void shouldRejectUnsupportedDistanceType() {
        PgVectorIndexProperties properties = validConfiguration();
        properties.setDistanceType("INVALID");

        assertThrows(
                IllegalStateException.class,
                properties::validateConfiguration
        );
    }

    @Test
    void shouldRejectEmptyIndexType() {
        PgVectorIndexProperties properties = validConfiguration();
        properties.setIndexType(" ");

        assertThrows(
                IllegalStateException.class,
                properties::validateConfiguration
        );
    }

    @Test
    void shouldRejectEmptyDistanceType() {
        PgVectorIndexProperties properties = validConfiguration();
        properties.setDistanceType("");

        assertThrows(
                IllegalStateException.class,
                properties::validateConfiguration
        );
    }

    @Test
    void shouldRejectNullIndexAndDistanceTypes() {
        PgVectorIndexProperties nullIndex = validConfiguration();
        nullIndex.setIndexType(null);
        assertThrows(IllegalStateException.class, nullIndex::validateConfiguration);

        PgVectorIndexProperties nullDistance = validConfiguration();
        nullDistance.setDistanceType(null);
        assertThrows(IllegalStateException.class, nullDistance::validateConfiguration);
    }
}