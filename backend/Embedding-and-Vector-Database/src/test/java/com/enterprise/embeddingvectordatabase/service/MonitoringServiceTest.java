package com.enterprise.embeddingvectordatabase.service;

import com.enterprise.embeddingvectordatabase.monitoring.HealthResponse;
import com.enterprise.embeddingvectordatabase.monitoring.MonitoringResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MonitoringServiceTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    private MonitoringService monitoringService;

    @BeforeEach
    void setUp() {
        monitoringService = new MonitoringService(
                jdbcTemplate,
                768
        );
    }

    private void mockHealthyDatabase() {

        when(jdbcTemplate.queryForObject(
                eq("SELECT 1"),
                eq(Integer.class)
        )).thenReturn(1);

        when(jdbcTemplate.queryForObject(
                eq("SELECT current_database()"),
                eq(String.class)
        )).thenReturn("enterprise_rag");

        when(jdbcTemplate.queryForObject(
                eq("SELECT pg_database_size(current_database())"),
                eq(Long.class)
        )).thenReturn(102400L);

        when(jdbcTemplate.queryForObject(
                eq("SELECT to_regclass('public.vector_store') IS NOT NULL"),
                eq(Boolean.class)
        )).thenReturn(true);
    }

    @Test
    void shouldReturnHealthyDatabaseDiagnostics() {

        mockHealthyDatabase();

        when(jdbcTemplate.queryForObject(
                eq("SELECT COUNT(*) FROM public.vector_store"),
                eq(Long.class)
        )).thenReturn(10L);

        when(jdbcTemplate.queryForObject(
                eq("""
                        SELECT COALESCE(
                            (
                                SELECT vector_dims(embedding)
                                FROM public.vector_store
                                WHERE embedding IS NOT NULL
                                LIMIT 1
                            ),
                            0
                        )
                        """),
                eq(Integer.class)
        )).thenReturn(768);

        MonitoringResponse response =
                monitoringService.getDiagnostics();

        assertEquals("UP", response.status());
        assertEquals("UP", response.databaseStatus());
        assertEquals("AVAILABLE", response.vectorTableStatus());
        assertEquals("enterprise_rag", response.databaseName());
        assertEquals(102400L, response.databaseSizeBytes());
        assertEquals(10L, response.documentCount());
        assertEquals(768, response.configuredDimensions());
        assertEquals(768, response.actualDimensions());
        assertNotNull(response.checkedAt());

        verify(jdbcTemplate).queryForObject(
                eq("SELECT 1"),
                eq(Integer.class)
        );
    }

    @Test
    void shouldReturnDegradedWhenVectorTableIsMissing() {

        when(jdbcTemplate.queryForObject(
                eq("SELECT 1"),
                eq(Integer.class)
        )).thenReturn(1);

        when(jdbcTemplate.queryForObject(
                eq("SELECT current_database()"),
                eq(String.class)
        )).thenReturn("enterprise_rag");

        when(jdbcTemplate.queryForObject(
                eq("SELECT pg_database_size(current_database())"),
                eq(Long.class)
        )).thenReturn(102400L);

        when(jdbcTemplate.queryForObject(
                eq("SELECT to_regclass('public.vector_store') IS NOT NULL"),
                eq(Boolean.class)
        )).thenReturn(false);

        MonitoringResponse response =
                monitoringService.getDiagnostics();

        assertEquals("DEGRADED", response.status());
        assertEquals("UP", response.databaseStatus());
        assertEquals("NOT_FOUND", response.vectorTableStatus());
        assertEquals(0L, response.documentCount());
        assertEquals(768, response.configuredDimensions());
    }

    @Test
    void shouldReturnDegradedWhenVectorDimensionsDoNotMatch() {

        mockHealthyDatabase();

        when(jdbcTemplate.queryForObject(
                eq("SELECT COUNT(*) FROM public.vector_store"),
                eq(Long.class)
        )).thenReturn(5L);

        when(jdbcTemplate.queryForObject(
                eq("""
                        SELECT COALESCE(
                            (
                                SELECT vector_dims(embedding)
                                FROM public.vector_store
                                WHERE embedding IS NOT NULL
                                LIMIT 1
                            ),
                            0
                        )
                        """),
                eq(Integer.class)
        )).thenReturn(384);

        MonitoringResponse response =
                monitoringService.getDiagnostics();

        assertEquals("DEGRADED", response.status());
        assertEquals(768, response.configuredDimensions());
        assertEquals(384, response.actualDimensions());
    }

    @Test
    void shouldReturnHealthyWhenVectorStoreIsEmpty() {

        mockHealthyDatabase();

        when(jdbcTemplate.queryForObject(
                eq("SELECT COUNT(*) FROM public.vector_store"),
                eq(Long.class)
        )).thenReturn(0L);

        when(jdbcTemplate.queryForObject(
                eq("""
                        SELECT COALESCE(
                            (
                                SELECT vector_dims(embedding)
                                FROM public.vector_store
                                WHERE embedding IS NOT NULL
                                LIMIT 1
                            ),
                            0
                        )
                        """),
                eq(Integer.class)
        )).thenReturn(0);

        MonitoringResponse response =
                monitoringService.getDiagnostics();

        assertEquals("UP", response.status());
        assertEquals(0L, response.documentCount());
        assertEquals(null, response.actualDimensions());
    }

    @Test
    void shouldReturnDownWhenDatabaseConnectionFails() {

        when(jdbcTemplate.queryForObject(
                eq("SELECT 1"),
                eq(Integer.class)
        )).thenThrow(
                new DataAccessResourceFailureException(
                        "Database unavailable"
                )
        );

        MonitoringResponse response =
                monitoringService.getDiagnostics();

        assertEquals("DOWN", response.status());
        assertEquals("DOWN", response.databaseStatus());
        assertEquals("UNKNOWN", response.vectorTableStatus());
        assertEquals(768, response.configuredDimensions());
        assertNotNull(response.checkedAt());
    }

    @Test
    void shouldReturnHealthyFromLightweightHealthCheck() {

        when(jdbcTemplate.queryForObject(
                eq("SELECT 1"),
                eq(Integer.class)
        )).thenReturn(1);

        HealthResponse response = monitoringService.getHealth();

        assertEquals("UP", response.status());
        assertNotNull(response.checkedAt());

        verify(jdbcTemplate).queryForObject(
                eq("SELECT 1"),
                eq(Integer.class)
        );
    }

    @Test
    void shouldReturnDownFromLightweightHealthCheck() {

        when(jdbcTemplate.queryForObject(
                eq("SELECT 1"),
                eq(Integer.class)
        )).thenThrow(
                new DataAccessResourceFailureException("Database unavailable")
        );

        HealthResponse response = monitoringService.getHealth();

        assertEquals("DOWN", response.status());
        assertNotNull(response.checkedAt());

        verify(jdbcTemplate).queryForObject(
                eq("SELECT 1"),
                eq(Integer.class)
        );
    }
}