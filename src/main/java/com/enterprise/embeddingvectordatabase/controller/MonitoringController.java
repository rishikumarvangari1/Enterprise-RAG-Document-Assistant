
package com.enterprise.embeddingvectordatabase.controller;

import com.enterprise.embeddingvectordatabase.monitoring.HealthResponse;
import com.enterprise.embeddingvectordatabase.monitoring.MonitoringResponse;
import com.enterprise.embeddingvectordatabase.service.MonitoringService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/monitoring")
public class MonitoringController {

    private final MonitoringService monitoringService;

    public MonitoringController(MonitoringService monitoringService) {
        this.monitoringService = monitoringService;
    }

    @GetMapping("/health")
    public HealthResponse getHealth() {
        return monitoringService.getHealth();
    }

    @GetMapping("/diagnostics")
    public MonitoringResponse getDiagnostics() {
        return monitoringService.getDiagnostics();
    }
}
