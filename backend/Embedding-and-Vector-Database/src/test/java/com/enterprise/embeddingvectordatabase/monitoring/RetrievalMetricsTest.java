package com.enterprise.embeddingvectordatabase.monitoring;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RetrievalMetricsTest {

    private RetrievalMetrics metrics;

    @BeforeEach
    void setUp() {
        metrics = new RetrievalMetrics();
    }

    @Test
    void shouldStartWithZeroMetrics() {
        Map<String, Object> snapshot = metrics.getSnapshot();

        assertEquals(0L, snapshot.get("totalRequests"));
        assertEquals(0L, snapshot.get("successfulRequests"));
        assertEquals(0L, snapshot.get("failedRequests"));
        assertEquals(0.0, snapshot.get("averageDurationMillis"));
    }

    @Test
    void shouldRecordSuccessfulRequestAndStages() {
        RetrievalMetrics.Tracker tracker = metrics.startRequest();

        tracker.recordStage("vectorSearch", 2_000_000L, 0, 10);
        tracker.recordStage("semanticDeduplication", 1_000_000L, 10, 8);
        tracker.recordStage("mmr", 500_000L, 8, 5);
        tracker.recordStage("reranking", 750_000L, 5, 3);

        tracker.complete(true);

        Map<String, Object> snapshot = metrics.getSnapshot();

        assertEquals(1L, snapshot.get("totalRequests"));
        assertEquals(1L, snapshot.get("successfulRequests"));
        assertEquals(0L, snapshot.get("failedRequests"));

        @SuppressWarnings("unchecked")
        Map<String, Object> stages =
                (Map<String, Object>) snapshot.get("stages");

        @SuppressWarnings("unchecked")
        Map<String, Object> vector =
                (Map<String, Object>) stages.get("vectorSearch");

        assertEquals(1L, vector.get("calls"));
        assertEquals(10L, vector.get("outputDocuments"));
    }

    @Test
    void shouldRecordFailedRequest() {
        RetrievalMetrics.Tracker tracker = metrics.startRequest();

        tracker.recordStage("vectorSearch", 1_000_000L, 0, 4);
        tracker.complete(false);

        Map<String, Object> snapshot = metrics.getSnapshot();

        assertEquals(1L, snapshot.get("totalRequests"));
        assertEquals(0L, snapshot.get("successfulRequests"));
        assertEquals(1L, snapshot.get("failedRequests"));
    }

    @Test
    void shouldNotCompleteRequestTwice() {
        RetrievalMetrics.Tracker tracker = metrics.startRequest();

        tracker.complete(true);
        tracker.complete(false);

        assertEquals(1L, metrics.getTotalRequests());
        assertEquals(1L, metrics.getSuccessfulRequests());
        assertEquals(0L, metrics.getFailedRequests());
    }

    @Test
    void shouldAggregateMultipleStageCalls() {
        RetrievalMetrics.Tracker first = metrics.startRequest();
        first.recordStage("vectorSearch", 2_000_000L, 0, 5);
        first.complete(true);

        RetrievalMetrics.Tracker second = metrics.startRequest();
        second.recordStage("vectorSearch", 4_000_000L, 0, 7);
        second.complete(true);

        @SuppressWarnings("unchecked")
        Map<String, Object> stages =
                (Map<String, Object>) metrics.getSnapshot().get("stages");

        @SuppressWarnings("unchecked")
        Map<String, Object> vector =
                (Map<String, Object>) stages.get("vectorSearch");

        assertEquals(2L, vector.get("calls"));
        assertEquals(6_000_000L, vector.get("totalDurationNanos"));
        assertEquals(4_000_000L, vector.get("maximumDurationNanos"));
        assertEquals(12L, vector.get("outputDocuments"));
    }

    @Test
    void shouldResetAllMetrics() {
        RetrievalMetrics.Tracker tracker = metrics.startRequest();
        tracker.recordStage("vectorSearch", 2_000_000L, 0, 5);
        tracker.complete(true);

        metrics.reset();

        Map<String, Object> snapshot = metrics.getSnapshot();

        assertEquals(0L, snapshot.get("totalRequests"));
        assertEquals(0L, snapshot.get("successfulRequests"));
        assertEquals(0L, snapshot.get("failedRequests"));

        @SuppressWarnings("unchecked")
        Map<String, Object> stages =
                (Map<String, Object>) snapshot.get("stages");

        assertTrue(stages.isEmpty());
    }
}
