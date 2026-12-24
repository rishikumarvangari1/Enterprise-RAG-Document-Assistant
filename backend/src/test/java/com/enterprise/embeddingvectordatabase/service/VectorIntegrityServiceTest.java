package com.enterprise.embeddingvectordatabase.service;

import com.enterprise.embeddingvectordatabase.monitoring.VectorIntegrityResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class VectorIntegrityServiceTest {

    private JdbcTemplate jdbcTemplate;
    private VectorIntegrityService service;

    @BeforeEach
    void setUp() {
        jdbcTemplate = mock(JdbcTemplate.class);
        service = new VectorIntegrityService(jdbcTemplate, 768);
    }

    private void mockExistingTable() {
        when(jdbcTemplate.queryForObject(
                eq("SELECT to_regclass('public.vector_store') IS NOT NULL"),
                eq(Boolean.class)
        )).thenReturn(true);
    }

    @Test
    void shouldReportHealthyWhenAllVectorsPassIntegrityChecks() {
        mockExistingTable();

        when(jdbcTemplate.queryForMap(anyString(), eq(768)))
                .thenReturn(Map.of(
                        "total_vectors", 10L,
                        "null_embeddings", 0L,
                        "dimension_mismatches", 0L,
                        "zero_magnitude_vectors", 0L
                ));

        VectorIntegrityResponse response = service.validateIntegrity();

        assertEquals("HEALTHY", response.status());
        assertEquals(10L, response.totalVectors());
        assertEquals(0L, response.nullEmbeddings());
        assertEquals(0L, response.dimensionMismatches());
        assertEquals(0L, response.zeroMagnitudeVectors());
        assertEquals(768, response.configuredDimensions());
    }

    @Test
    void shouldReportDegradedWhenVectorTableIsMissing() {
        when(jdbcTemplate.queryForObject(
                eq("SELECT to_regclass('public.vector_store') IS NOT NULL"),
                eq(Boolean.class)
        )).thenReturn(false);

        VectorIntegrityResponse response = service.validateIntegrity();

        assertEquals("DEGRADED", response.status());
        assertEquals(0L, response.totalVectors());
    }

    @Test
    void shouldReportDegradedWhenIntegrityProblemsAreFound() {
        mockExistingTable();

        when(jdbcTemplate.queryForMap(anyString(), eq(768)))
                .thenReturn(Map.of(
                        "total_vectors", 5L,
                        "null_embeddings", 1L,
                        "dimension_mismatches", 2L,
                        "zero_magnitude_vectors", 1L
                ));

        VectorIntegrityResponse response = service.validateIntegrity();

        assertEquals("DEGRADED", response.status());
        assertEquals(5L, response.totalVectors());
        assertEquals(1L, response.nullEmbeddings());
        assertEquals(2L, response.dimensionMismatches());
        assertEquals(1L, response.zeroMagnitudeVectors());
    }

    @Test
    void shouldReportDownWhenDatabaseQueryFails() {
        when(jdbcTemplate.queryForObject(
                eq("SELECT to_regclass('public.vector_store') IS NOT NULL"),
                eq(Boolean.class)
        )).thenThrow(
                new DataAccessResourceFailureException("Database unavailable")
        );

        VectorIntegrityResponse response = service.validateIntegrity();

        assertEquals("DOWN", response.status());
        assertEquals(0L, response.totalVectors());
    }

    @Test
    void shouldRejectNonPositiveConfiguredDimensions() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new VectorIntegrityService(jdbcTemplate, 0)
        );
    }

    @Test
    void shouldReportDegradedForSingleIntegrityFailureTypeAndFallbackNonNumericCounts() {
        mockExistingTable();

        when(jdbcTemplate.queryForMap(anyString(), eq(768)))
                .thenReturn(Map.of(
                        "total_vectors", 5L,
                        "null_embeddings", 0L,
                        "dimension_mismatches", 1L,
                        "zero_magnitude_vectors", 0L
                ));
        assertEquals("DEGRADED", service.validateIntegrity().status());

        when(jdbcTemplate.queryForMap(anyString(), eq(768)))
                .thenReturn(Map.of(
                        "total_vectors", 5L,
                        "null_embeddings", 0L,
                        "dimension_mismatches", 0L,
                        "zero_magnitude_vectors", 1L
                ));
        assertEquals("DEGRADED", service.validateIntegrity().status());

        when(jdbcTemplate.queryForMap(anyString(), eq(768)))
                .thenReturn(Map.of(
                        "total_vectors", "not-a-number",
                        "null_embeddings", 0L,
                        "dimension_mismatches", 0L,
                        "zero_magnitude_vectors", 0L
                ));
        VectorIntegrityResponse fallback = service.validateIntegrity();
        assertEquals("DEGRADED", fallback.status());
        assertEquals(0L, fallback.totalVectors());
    }
}