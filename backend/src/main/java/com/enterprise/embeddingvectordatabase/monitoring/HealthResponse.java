package com.enterprise.embeddingvectordatabase.monitoring;

import java.time.Instant;

/**
 * Minimal information exposed by the public health endpoint.
 */
public record HealthResponse(
        String status,
        Instant checkedAt
) {
}