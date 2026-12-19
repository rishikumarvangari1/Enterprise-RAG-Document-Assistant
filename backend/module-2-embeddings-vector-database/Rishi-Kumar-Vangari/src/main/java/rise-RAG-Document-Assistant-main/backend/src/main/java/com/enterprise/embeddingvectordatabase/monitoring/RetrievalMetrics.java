package com.enterprise.embeddingvectordatabase.monitoring;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;

import org.springframework.stereotype.Component;

@Component
public class RetrievalMetrics {

    private final LongAdder successfulRequests = new LongAdder();
    private final LongAdder failedRequests = new LongAdder();

    private final AtomicLong totalDurationNanos = new AtomicLong();
    private final AtomicLong maximumDurationNanos = new AtomicLong();

    private final ConcurrentHashMap<String, StageAccumulator> stages =
            new ConcurrentHashMap<>();

    public Tracker startRequest() {
        return new Tracker(this);
    }

    private void recordRequest(
            boolean successful,
            long durationNanos) {

        if (successful) {
            successfulRequests.increment();
        } else {
            failedRequests.increment();
        }

        long safeDuration = Math.max(0L, durationNanos);

        totalDurationNanos.addAndGet(safeDuration);
        maximumDurationNanos.accumulateAndGet(
                safeDuration,
                Math::max
        );
    }

    private void recordStage(
            String name,
            long durationNanos,
            int inputDocuments,
            int outputDocuments) {

        stages.computeIfAbsent(
                name,
                ignored -> new StageAccumulator()
        ).record(
                durationNanos,
                inputDocuments,
                outputDocuments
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

    public long getTotalDurationNanos() {
        return totalDurationNanos.get();
    }

    public long getMaximumDurationNanos() {
        return maximumDurationNanos.get();
    }

    public double getAverageDurationMillis() {
        long count = getTotalRequests();

        return count == 0
                ? 0.0
                : totalDurationNanos.get() / 1_000_000.0 / count;
    }

    public Map<String, Object> getSnapshot() {

        Map<String, Object> result = new LinkedHashMap<>();

        result.put("totalRequests", getTotalRequests());
        result.put("successfulRequests", getSuccessfulRequests());
        result.put("failedRequests", getFailedRequests());
        result.put("totalDurationNanos", getTotalDurationNanos());
        result.put("maximumDurationNanos", getMaximumDurationNanos());
        result.put("averageDurationMillis", getAverageDurationMillis());

        Map<String, Object> stageResults = new LinkedHashMap<>();

        stages.forEach((name, accumulator) ->
                stageResults.put(name, accumulator.snapshot()));

        result.put("stages", stageResults);

        return result;
    }

    public void reset() {

        successfulRequests.reset();
        failedRequests.reset();

        totalDurationNanos.set(0L);
        maximumDurationNanos.set(0L);

        stages.clear();
    }

    private static class StageAccumulator {

        private final LongAdder calls = new LongAdder();
        private final LongAdder totalNanos = new LongAdder();
        private final LongAdder inputDocuments = new LongAdder();
        private final LongAdder outputDocuments = new LongAdder();

        private final AtomicLong maximumNanos = new AtomicLong();

        void record(
                long duration,
                int input,
                int output) {

            long safeDuration = Math.max(0L, duration);

            calls.increment();
            totalNanos.add(safeDuration);
            inputDocuments.add(Math.max(0, input));
            outputDocuments.add(Math.max(0, output));

            maximumNanos.accumulateAndGet(
                    safeDuration,
                    Math::max
            );
        }

        Map<String, Object> snapshot() {

            Map<String, Object> result = new LinkedHashMap<>();

            long count = calls.sum();
            long total = totalNanos.sum();

            result.put("calls", count);
            result.put("totalDurationNanos", total);
            result.put("maximumDurationNanos", maximumNanos.get());

            result.put(
                    "averageDurationMillis",
                    count == 0 ? 0.0 : total / 1_000_000.0 / count
            );

            result.put("inputDocuments", inputDocuments.sum());
            result.put("outputDocuments", outputDocuments.sum());

            return result;
        }
    }

    public static class Tracker {

        private final RetrievalMetrics owner;
        private final long startedAt = System.nanoTime();

        private boolean completed;

        private Tracker(RetrievalMetrics owner) {
            this.owner = owner;
        }

        public void recordStage(
                String name,
                long durationNanos,
                int inputDocuments,
                int outputDocuments) {

            if (completed) {
                return;
            }

            owner.recordStage(
                    name,
                    durationNanos,
                    inputDocuments,
                    outputDocuments
            );
        }

        public void complete(boolean successful) {

            if (completed) {
                return;
            }

            completed = true;

            owner.recordRequest(
                    successful,
                    System.nanoTime() - startedAt
            );
        }
    }
}
