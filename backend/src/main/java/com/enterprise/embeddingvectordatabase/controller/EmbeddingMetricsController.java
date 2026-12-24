package com.enterprise.embeddingvectordatabase.controller;

import com.enterprise.embeddingvectordatabase.monitoring.EmbeddingMetrics;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/monitoring/embeddings")
public class EmbeddingMetricsController {

    private final EmbeddingMetrics metrics;

    public EmbeddingMetricsController(EmbeddingMetrics metrics) {
        this.metrics = metrics;
    }

    @GetMapping
    public Map<String, Object> getMetrics() {

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("totalRequests", metrics.getTotalRequests());
        response.put("successfulRequests", metrics.getSuccessfulRequests());
        response.put("failedRequests", metrics.getFailedRequests());
        response.put("generatedVectors", metrics.getGeneratedVectors());
        response.put("batchRequests", metrics.getBatchRequests());
        response.put("requestedBatchItems", metrics.getRequestedBatchItems());
        response.put("cacheHits", metrics.getCacheHits());
        response.put("totalDurationNanos", metrics.getTotalDurationNanos());
        response.put("maximumDurationNanos", metrics.getMaximumDurationNanos());
        response.put("averageDurationMillis", metrics.getAverageDurationMillis());

        return response;
    }
}