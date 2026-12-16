package com.enterprise.embeddingvectordatabase.controller;

import com.enterprise.embeddingvectordatabase.monitoring.RetrievalMetrics;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/monitoring/retrieval")
public class RetrievalMetricsController {

    private final RetrievalMetrics metrics;

    public RetrievalMetricsController(RetrievalMetrics metrics) {
        this.metrics = metrics;
    }

    @GetMapping
    public Map<String, Object> getMetrics() {
        return metrics.getSnapshot();
    }
}
