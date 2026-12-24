package com.enterprise.embeddingvectordatabase.service;

import com.enterprise.embeddingvectordatabase.monitoring.VectorIndexPerformanceResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VectorIndexPerformanceServiceTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    private VectorIndexPerformanceService service;

    @BeforeEach
    void setUp() {
        service = new VectorIndexPerformanceService(jdbcTemplate);
    }

    @Test
    void shouldReturnIndexPerformanceSuccessfully() {

        when(jdbcTemplate.queryForObject(
                "SELECT current_database()", String.class
        )).thenReturn("neondb");

        when(jdbcTemplate.queryForList(anyString())).thenReturn(List.of(
                Map.of(
                        "index_name", "vector_store_embedding_idx",
                        "index_type", "hnsw",
                        "index_scans", 25L,
                        "tuples_read", 100L,
                        "tuples_fetched", 80L,
                        "index_size_bytes", 4096L,
                        "index_size", "4096 bytes",
                        "index_definition", "CREATE INDEX vector_store_embedding_idx"
                )
        ));

        VectorIndexPerformanceResponse response =
                service.getIndexPerformance();

        assertEquals("UP", response.status());
        assertEquals("neondb", response.databaseName());
        assertEquals("public", response.schemaName());
        assertEquals("vector_store", response.tableName());
        assertEquals(1, response.indexCount());
        assertEquals(4096L, response.totalIndexSizeBytes());
        assertEquals(1, response.indexes().size());

        var index = response.indexes().get(0);
        assertEquals("vector_store_embedding_idx", index.indexName());
        assertEquals("hnsw", index.indexType());
        assertEquals(25L, index.indexScans());
        assertEquals(100L, index.tuplesRead());
        assertEquals(80L, index.tuplesFetched());
        assertEquals(4096L, index.indexSizeBytes());
        assertNotNull(response.checkedAt());

        verify(jdbcTemplate).queryForList(anyString());
    }

    @Test
    void shouldReturnDegradedWhenNoIndexesExist() {

        when(jdbcTemplate.queryForObject(
                "SELECT current_database()", String.class
        )).thenReturn("neondb");

        when(jdbcTemplate.queryForList(anyString()))
                .thenReturn(List.of());

        VectorIndexPerformanceResponse response =
                service.getIndexPerformance();

        assertEquals("DEGRADED", response.status());
        assertEquals("neondb", response.databaseName());
        assertEquals(0, response.indexCount());
        assertEquals(0L, response.totalIndexSizeBytes());
        assertTrue(response.indexes().isEmpty());
    }

    @Test
    void shouldReturnDownWhenDatabaseQueryFails() {

        when(jdbcTemplate.queryForObject(
                "SELECT current_database()", String.class
        )).thenThrow(
                new DataAccessResourceFailureException(
                        "Database unavailable"
                )
        );

        VectorIndexPerformanceResponse response =
                service.getIndexPerformance();

        assertEquals("DOWN", response.status());
        assertNull(response.databaseName());
        assertEquals(0, response.indexCount());
        assertTrue(response.indexes().isEmpty());
        assertNotNull(response.checkedAt());
    }

    @Test
    void shouldCalculateTotalSizeForMultipleIndexes() {

        when(jdbcTemplate.queryForObject(
                "SELECT current_database()", String.class
        )).thenReturn("neondb");

        when(jdbcTemplate.queryForList(anyString())).thenReturn(List.of(
                Map.of(
                        "index_name", "index_one",
                        "index_type", "btree",
                        "index_scans", 10L,
                        "tuples_read", 20L,
                        "tuples_fetched", 15L,
                        "index_size_bytes", 1000L,
                        "index_size", "1000 bytes",
                        "index_definition", "definition one"
                ),
                Map.of(
                        "index_name", "index_two",
                        "index_type", "hnsw",
                        "index_scans", 30L,
                        "tuples_read", 40L,
                        "tuples_fetched", 35L,
                        "index_size_bytes", 2000L,
                        "index_size", "2000 bytes",
                        "index_definition", "definition two"
                )
        ));

        VectorIndexPerformanceResponse response =
                service.getIndexPerformance();

        assertEquals("UP", response.status());
        assertEquals(2, response.indexCount());
        assertEquals(3000L, response.totalIndexSizeBytes());
    }

    @Test
    void shouldHandleNullStringAndNonNumericIndexValuesGracefully() {
        when(jdbcTemplate.queryForObject(
                "SELECT current_database()", String.class
        )).thenReturn("neondb");

        java.util.Map<String, Object> row = new java.util.HashMap<>();
        row.put("index_name", null);
        row.put("index_type", "hnsw");
        row.put("index_scans", "invalid");
        row.put("tuples_read", 0L);
        row.put("tuples_fetched", 0L);
        row.put("index_size_bytes", null);
        row.put("index_size", "0 bytes");
        row.put("index_definition", "CREATE INDEX");

        when(jdbcTemplate.queryForList(anyString())).thenReturn(List.of(row));

        VectorIndexPerformanceResponse response = service.getIndexPerformance();
        assertEquals("UP", response.status());
        assertNull(response.indexes().get(0).indexName());
        assertEquals(0L, response.indexes().get(0).indexScans());
        assertEquals(0L, response.indexes().get(0).indexSizeBytes());
    }
}