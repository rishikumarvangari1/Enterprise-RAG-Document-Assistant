package com.enterprise.embeddingvectordatabase.controller;

import com.enterprise.embeddingvectordatabase.monitoring.HealthResponse;
import com.enterprise.embeddingvectordatabase.monitoring.MonitoringResponse;
import com.enterprise.embeddingvectordatabase.service.MonitoringService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MonitoringControllerTest {

    private MonitoringService monitoringService;
    private MonitoringController monitoringController;

    @BeforeEach
    void setUp() {
        monitoringService = mock(MonitoringService.class);
        monitoringController = new MonitoringController(monitoringService);
    }

    @Test
    void shouldReturnMinimalPublicHealthInformation() {
        Instant checkedAt = Instant.now();
        HealthResponse expected = new HealthResponse("UP", checkedAt);

        when(monitoringService.getHealth()).thenReturn(expected);

        HealthResponse response = monitoringController.getHealth();

        assertNotNull(response);
        assertEquals("UP", response.status());
        assertEquals(checkedAt, response.checkedAt());

        verify(monitoringService).getHealth();
    }

    @Test
    void shouldReturnDetailedDiagnosticsForAdminEndpoint() {
        MonitoringResponse expected = new MonitoringResponse(
                "UP",
                "UP",
                "AVAILABLE",
                "enterprise_rag",
                102400L,
                10L,
                768,
                768,
                Instant.now(),
                "Database and vector store are operating normally."
        );

        when(monitoringService.getDiagnostics()).thenReturn(expected);

        MonitoringResponse response = monitoringController.getDiagnostics();

        assertEquals("UP", response.status());
        assertEquals("enterprise_rag", response.databaseName());
        assertEquals(102400L, response.databaseSizeBytes());
        assertEquals(10L, response.documentCount());
        assertEquals(768, response.configuredDimensions());
        assertEquals(768, response.actualDimensions());

        verify(monitoringService).getDiagnostics();
    }
}