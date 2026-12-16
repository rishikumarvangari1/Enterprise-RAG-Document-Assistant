package com.enterprise.embeddingvectordatabase.controller;

import com.enterprise.embeddingvectordatabase.monitoring.VectorIntegrityResponse;
import com.enterprise.embeddingvectordatabase.service.VectorIntegrityService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VectorIntegrityControllerTest {

    private VectorIntegrityService vectorIntegrityService;

    private VectorIntegrityController vectorIntegrityController;

    @BeforeEach
    void setUp() {
        vectorIntegrityService = mock(VectorIntegrityService.class);

        vectorIntegrityController =
                new VectorIntegrityController(vectorIntegrityService);
    }

    @Test
    void shouldReturnVectorIntegrityInformation() {

        VectorIntegrityResponse expected = new VectorIntegrityResponse(
                "HEALTHY",
                10L,
                0L,
                0L,
                0L,
                768,
                Instant.now(),
                "All stored vectors passed the integrity checks."
        );

        when(vectorIntegrityService.validateIntegrity())
                .thenReturn(expected);

        VectorIntegrityResponse response =
                vectorIntegrityController.getVectorIntegrity();

        assertEquals("HEALTHY", response.status());
        assertEquals(10L, response.totalVectors());
        assertEquals(0L, response.nullEmbeddings());
        assertEquals(0L, response.dimensionMismatches());
        assertEquals(0L, response.zeroMagnitudeVectors());
        assertEquals(768, response.configuredDimensions());
        assertEquals(expected.checkedAt(), response.checkedAt());

        verify(vectorIntegrityService).validateIntegrity();
    }
}