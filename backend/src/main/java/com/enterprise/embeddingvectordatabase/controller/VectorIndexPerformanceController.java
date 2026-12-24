package com.enterprise.embeddingvectordatabase.controller;

import com.enterprise.embeddingvectordatabase.monitoring.VectorIndexPerformanceResponse;
import com.enterprise.embeddingvectordatabase.service.VectorIndexPerformanceService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/monitoring")
public class VectorIndexPerformanceController {

    private final VectorIndexPerformanceService performanceService;

    public VectorIndexPerformanceController(
            VectorIndexPerformanceService performanceService) {
        this.performanceService = performanceService;
    }

    @GetMapping("/vector-index-performance")
    public VectorIndexPerformanceResponse getIndexPerformance() {
        return performanceService.getIndexPerformance();
    }
}