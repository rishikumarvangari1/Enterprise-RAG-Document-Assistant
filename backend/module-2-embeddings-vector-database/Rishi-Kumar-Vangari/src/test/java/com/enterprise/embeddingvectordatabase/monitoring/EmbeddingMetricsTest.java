package com.enterprise.embeddingvectordatabase.monitoring;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EmbeddingMetricsTest {

    private EmbeddingMetrics metrics;

    @BeforeEach
    void setUp() {
        metrics = new EmbeddingMetrics();
    }

    @Test
    void shouldStartWithZeroMetrics() {
        assertEquals(0, metrics.getTotalRequests());
        assertEquals(0, metrics.getSuccessfulRequests());
        assertEquals(0, metrics.getFailedRequests());
        assertEquals(0, metrics.getGeneratedVectors());
        assertEquals(0, metrics.getCacheHits());
        assertEquals(0.0, metrics.getAverageDurationMillis());
    }

    @Test
    void shouldRecordSuccessfulGeneration() {
        metrics.recordSuccess(2_000_000L, 3, false, 1, 0);

        assertEquals(1, metrics.getTotalRequests());
        assertEquals(1, metrics.getSuccessfulRequests());
        assertEquals(0, metrics.getFailedRequests());
        assertEquals(3, metrics.getGeneratedVectors());
        assertEquals(2_000_000L, metrics.getTotalDurationNanos());
        assertEquals(2_000_000L, metrics.getMaximumDurationNanos());
        assertEquals(2.0, metrics.getAverageDurationMillis());
    }

    @Test
    void shouldRecordFailedGeneration() {
        metrics.recordFailure(3_000_000L, false, 1, 0);

        assertEquals(1, metrics.getTotalRequests());
        assertEquals(0, metrics.getSuccessfulRequests());
        assertEquals(1, metrics.getFailedRequests());
        assertEquals(0, metrics.getGeneratedVectors());
        assertEquals(3_000_000L, metrics.getTotalDurationNanos());
    }

    @Test
    void shouldRecordBatchRequestsAndItems() {
        metrics.recordSuccess(2_000_000L, 3, true, 5, 0);
        metrics.recordFailure(4_000_000L, true, 2, 0);

        assertEquals(2, metrics.getTotalRequests());
        assertEquals(2, metrics.getBatchRequests());
        assertEquals(7, metrics.getRequestedBatchItems());
        assertEquals(3, metrics.getGeneratedVectors());
    }

    @Test
    void shouldRecordCacheHits() {
        metrics.recordCacheHits(4);
        metrics.recordCacheHits(0);
        metrics.recordCacheHits(-1);

        assertEquals(4, metrics.getCacheHits());
        assertEquals(0, metrics.getTotalRequests());
    }

    @Test
    void shouldCalculateAverageAndMaximumDuration() {
        metrics.recordSuccess(2_000_000L, 1, false, 1, 0);
        metrics.recordFailure(4_000_000L, false, 1, 0);

        assertEquals(6_000_000L, metrics.getTotalDurationNanos());
        assertEquals(4_000_000L, metrics.getMaximumDurationNanos());
        assertEquals(3.0, metrics.getAverageDurationMillis());
    }

    @Test
    void shouldResetAllMetrics() {
        metrics.recordSuccess(2_000_000L, 3, true, 5, 0);
        metrics.recordFailure(4_000_000L, false, 1, 0);
        metrics.recordCacheHits(2);

        metrics.reset();

        assertEquals(0, metrics.getTotalRequests());
        assertEquals(0, metrics.getSuccessfulRequests());
        assertEquals(0, metrics.getFailedRequests());
        assertEquals(0, metrics.getGeneratedVectors());
        assertEquals(0, metrics.getBatchRequests());
        assertEquals(0, metrics.getRequestedBatchItems());
        assertEquals(0, metrics.getCacheHits());
        assertEquals(0, metrics.getTotalDurationNanos());
        assertEquals(0, metrics.getMaximumDurationNanos());
        assertEquals(0.0, metrics.getAverageDurationMillis());
    }
}