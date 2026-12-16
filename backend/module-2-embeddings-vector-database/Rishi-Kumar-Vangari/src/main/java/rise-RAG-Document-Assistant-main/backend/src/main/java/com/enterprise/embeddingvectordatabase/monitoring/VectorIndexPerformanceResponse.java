package com.enterprise.embeddingvectordatabase.monitoring;

import java.time.Instant;
import java.util.List;

public record VectorIndexPerformanceResponse(
        String status,
        String databaseName,
        String schemaName,
        String tableName,
        int indexCount,
        long totalIndexSizeBytes,
        List<IndexMetric> indexes,
        Instant checkedAt,
        String message
) {
    public record IndexMetric(
            String indexName,
            String indexType,
            long indexScans,
            long tuplesRead,
            long tuplesFetched,
            long indexSizeBytes,
            String indexSize,
            String indexDefinition
    ) {
    }
}