package com.enterprise.embeddingvectordatabase.controller;

import com.enterprise.embeddingvectordatabase.monitoring.VectorIntegrityResponse;
import com.enterprise.embeddingvectordatabase.service.VectorIntegrityService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/monitoring")
public class VectorIntegrityController {

    private final VectorIntegrityService vectorIntegrityService;

    public VectorIntegrityController(
            VectorIntegrityService vectorIntegrityService) {
        this.vectorIntegrityService = vectorIntegrityService;
    }

    @GetMapping("/vector-integrity")
    public VectorIntegrityResponse getVectorIntegrity() {
        return vectorIntegrityService.validateIntegrity();
    }
}