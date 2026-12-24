package com.enterprise.embeddingvectordatabase.service;

import com.enterprise.embeddingvectordatabase.monitoring.VectorIntegrityResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;

@Service
public class VectorIntegrityService {

    private static final Logger logger =
            LoggerFactory.getLogger(VectorIntegrityService.class);

    private static final String TABLE_EXISTS_QUERY =
            "SELECT to_regclass('public.vector_store') IS NOT NULL";

    private static final String INTEGRITY_QUERY =
            """
            SELECT
                COUNT(*) AS total_vectors,
                COUNT(*) FILTER (
                    WHERE embedding IS NULL
                ) AS null_embeddings,
                COUNT(*) FILTER (
                    WHERE embedding IS NOT NULL
                    AND vector_dims(embedding) <> ?
                ) AS dimension_mismatches,
                COUNT(*) FILTER (
                    WHERE embedding IS NOT NULL
                    AND vector_norm(embedding) <= 1e-12
                ) AS zero_magnitude_vectors
            FROM public.vector_store
            """;

    private final JdbcTemplate jdbcTemplate;
    private final int configuredDimensions;

    public VectorIntegrityService(
            JdbcTemplate jdbcTemplate,
            @Value("${spring.ai.vectorstore.pgvector.dimensions:768}")
            int configuredDimensions) {

        if (configuredDimensions <= 0) {
            throw new IllegalArgumentException(
                    "Configured vector dimensions must be positive"
            );
        }

        this.jdbcTemplate = jdbcTemplate;
        this.configuredDimensions = configuredDimensions;
    }

    public VectorIntegrityResponse validateIntegrity() {

        try {
            Boolean tableExists = jdbcTemplate.queryForObject(
                    TABLE_EXISTS_QUERY,
                    Boolean.class
            );

            if (!Boolean.TRUE.equals(tableExists)) {
                return createResponse(
                        "DEGRADED",
                        0L,
                        0L,
                        0L,
                        0L,
                        "The vector_store table was not found."
                );
            }

            Map<String, Object> result = jdbcTemplate.queryForMap(
                    INTEGRITY_QUERY,
                    configuredDimensions
            );

            if (!hasValidCounts(result)) {
                return createResponse(
                        "DEGRADED",
                        0L,
                        0L,
                        0L,
                        0L,
                        "Vector integrity data contains missing or invalid counts."
                );
            }

            long totalVectors = getCount(result, "total_vectors");
            long nullEmbeddings = getCount(result, "null_embeddings");
            long dimensionMismatches =
                    getCount(result, "dimension_mismatches");
            long zeroMagnitudeVectors =
                    getCount(result, "zero_magnitude_vectors");

            boolean healthy =
                    nullEmbeddings == 0
                    && dimensionMismatches == 0
                    && zeroMagnitudeVectors == 0;

            String status = healthy ? "HEALTHY" : "DEGRADED";

            String message = healthy
                    ? "All stored vectors passed the integrity checks."
                    : "One or more stored vectors failed integrity checks.";

            return createResponse(
                    status,
                    totalVectors,
                    nullEmbeddings,
                    dimensionMismatches,
                    zeroMagnitudeVectors,
                    message
            );

        } catch (DataAccessException exception) {

            logger.error(
                    "Vector integrity validation failed",
                    exception
            );

            return createResponse(
                    "DOWN",
                    0L,
                    0L,
                    0L,
                    0L,
                    "Vector integrity validation could not be completed."
            );
        }
    }

    private boolean hasValidCounts(Map<String, Object> result) {
        String[] keys = {
                "total_vectors",
                "null_embeddings",
                "dimension_mismatches",
                "zero_magnitude_vectors"
        };

        for (String key : keys) {
            Object value = result.get(key);

            if (!(value instanceof Number number)
                    || number.longValue() < 0
                    || number.doubleValue() != number.longValue()) {
                return false;
            }
        }

        return true;
    }

    private long getCount(Map<String, Object> result, String key) {
        return ((Number) result.get(key)).longValue();
    }

    private VectorIntegrityResponse createResponse(
            String status,
            long totalVectors,
            long nullEmbeddings,
            long dimensionMismatches,
            long zeroMagnitudeVectors,
            String message) {

        return new VectorIntegrityResponse(
                status,
                totalVectors,
                nullEmbeddings,
                dimensionMismatches,
                zeroMagnitudeVectors,
                configuredDimensions,
                Instant.now(),
                message
        );
    }
}