package com.enterprise.embeddingvectordatabase.controller;

import com.enterprise.embeddingvectordatabase.monitoring.VectorIndexPerformanceResponse;
import com.enterprise.embeddingvectordatabase.service.VectorIndexPerformanceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class VectorIndexPerformanceControllerTest {

    private VectorIndexPerformanceService service;
    private VectorIndexPerformanceController controller;

    @BeforeEach
    void setUp() {
        service = mock(VectorIndexPerformanceService.class);
        controller = new VectorIndexPerformanceController(service);
    }

    @Test
    void shouldReturnVectorIndexPerformance() {

        VectorIndexPerformanceResponse expected =
                new VectorIndexPerformanceResponse(
                        "UP",
                        "neondb",
                        "public",
                        "vector_store",
                        1,
                        4096L,
                        List.of(),
                        Instant.now(),
                        "Vector index performance statistics retrieved successfully."
                );

        when(service.getIndexPerformance()).thenReturn(expected);

        VectorIndexPerformanceResponse response =
                controller.getIndexPerformance();

        assertEquals("UP", response.status());
        assertEquals("neondb", response.databaseName());
        assertEquals(1, response.indexCount());
        assertEquals(4096L, response.totalIndexSizeBytes());

        verify(service).getIndexPerformance();
    }
}