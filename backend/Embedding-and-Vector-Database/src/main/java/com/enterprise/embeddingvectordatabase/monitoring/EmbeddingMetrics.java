package com.enterprise.embeddingvectordatabase.monitoring;

import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;

import org.springframework.stereotype.Component;

@Component
public class EmbeddingMetrics {

    private final LongAdder successfulRequests = new LongAdder();
    private final LongAdder failedRequests = new LongAdder();
    private final LongAdder generatedVectors = new LongAdder();
    private final LongAdder batchRequests = new LongAdder();
    private final LongAdder requestedBatchItems = new LongAdder();
    private final LongAdder cacheHits = new LongAdder();

    private final AtomicLong totalDurationNanos = new AtomicLong();
    private final AtomicLong maximumDurationNanos = new AtomicLong();

    public void recordSuccess(
            long durationNanos,
            int generatedCount,
            boolean batch,
            int requestedCount,
            int cacheHitCount) {

        successfulRequests.increment();
        generatedVectors.add(generatedCount);
        cacheHits.add(cacheHitCount);
        recordDuration(durationNanos);

        if (batch) {
            batchRequests.increment();
            requestedBatchItems.add(requestedCount);
        }
    }

    public void recordFailure(
            long durationNanos,
            boolean batch,
            int requestedCount,
            int cacheHitCount) {

        failedRequests.increment();
        cacheHits.add(cacheHitCount);
        recordDuration(durationNanos);

        if (batch) {
            batchRequests.increment();
            requestedBatchItems.add(requestedCount);
        }
    }

    private void recordDuration(long durationNanos) {
        long safeDuration = Math.max(0L, durationNanos);
        totalDurationNanos.addAndGet(safeDuration);
        maximumDurationNanos.accumulateAndGet(
                safeDuration,
                Math::max
        );
    }

    public long getTotalRequests() {
        return successfulRequests.sum() + failedRequests.sum();
    }

    public long getSuccessfulRequests() {
        return successfulRequests.sum();
    }

    public long getFailedRequests() {
        return failedRequests.sum();
    }

    public long getGeneratedVectors() {
        return generatedVectors.sum();
    }

    public long getBatchRequests() {
        return batchRequests.sum();
    }

    public long getRequestedBatchItems() {
        return requestedBatchItems.sum();
    }

    public long getCacheHits() {
        return cacheHits.sum();
    }

    public void recordCacheHits(int count) {
        if (count > 0) {
            cacheHits.add(count);
        }
    }

    public long getTotalDurationNanos() {
        return totalDurationNanos.get();
    }

    public long getMaximumDurationNanos() {
        return maximumDurationNanos.get();
    }

    public double getAverageDurationMillis() {
        long requests = getTotalRequests();

        if (requests == 0) {
            return 0.0;
        }

        return totalDurationNanos.get()
                / 1_000_000.0 / requests;
    }

    public void reset() {
        successfulRequests.reset();
        failedRequests.reset();
        generatedVectors.reset();
        batchRequests.reset();
        requestedBatchItems.reset();
        cacheHits.reset();
        totalDurationNanos.set(0L);
        maximumDurationNanos.set(0L);
    }
}