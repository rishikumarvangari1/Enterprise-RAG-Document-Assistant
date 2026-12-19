package com.enterprise.embeddingvectordatabase.monitoring;

import java.time.Instant;

public record VectorIntegrityResponse(
        String status,
        long totalVectors,
        long nullEmbeddings,
        long dimensionMismatches,
        long zeroMagnitudeVectors,
        int configuredDimensions,
        Instant checkedAt,
        String message
) {
}