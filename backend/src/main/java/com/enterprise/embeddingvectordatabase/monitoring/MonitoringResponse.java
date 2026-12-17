package com.enterprise.embeddingvectordatabase.monitoring;

import java.time.Instant;

public record MonitoringResponse(
        String status,
        String databaseStatus,
        String vectorTableStatus,
        String databaseName,
        long databaseSizeBytes,
        long documentCount,
        int configuredDimensions,
        Integer actualDimensions,
        Instant checkedAt,
        String message
) {
}