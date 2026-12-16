package com.enterprise.embeddingvectordatabase.service;

import com.enterprise.embeddingvectordatabase.monitoring.VectorIndexPerformanceResponse;
import com.enterprise.embeddingvectordatabase.monitoring.VectorIndexPerformanceResponse.IndexMetric;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class VectorIndexPerformanceService {

    private static final Logger logger =
            LoggerFactory.getLogger(VectorIndexPerformanceService.class);

    private static final String INDEX_METRICS_QUERY = """
            SELECT
                s.schemaname AS schema_name,
                s.relname AS table_name,
                s.indexrelname AS index_name,
                am.amname AS index_type,
                s.idx_scan AS index_scans,
                s.idx_tup_read AS tuples_read,
                s.idx_tup_fetch AS tuples_fetched,
                pg_relation_size(s.indexrelid) AS index_size_bytes,
                pg_size_pretty(pg_relation_size(s.indexrelid)) AS index_size,
                pg_get_indexdef(s.indexrelid) AS index_definition
            FROM pg_stat_user_indexes s
            JOIN pg_class idx ON idx.oid = s.indexrelid
            JOIN pg_am am ON am.oid = idx.relam
            WHERE s.schemaname = 'public'
              AND s.relname = 'vector_store'
            ORDER BY s.indexrelname
            """;

    private final JdbcTemplate jdbcTemplate;

    public VectorIndexPerformanceService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public VectorIndexPerformanceResponse getIndexPerformance() {

        try {
            String databaseName = jdbcTemplate.queryForObject(
                    "SELECT current_database()",
                    String.class
            );

            List<Map<String, Object>> rows =
                    jdbcTemplate.queryForList(INDEX_METRICS_QUERY);

            List<IndexMetric> indexes = new ArrayList<>();
            long totalIndexSizeBytes = 0L;

            for (Map<String, Object> row : rows) {

                long sizeBytes = getLong(row, "index_size_bytes");
                totalIndexSizeBytes += sizeBytes;

                indexes.add(new IndexMetric(
                        getString(row, "index_name"),
                        getString(row, "index_type"),
                        getLong(row, "index_scans"),
                        getLong(row, "tuples_read"),
                        getLong(row, "tuples_fetched"),
                        sizeBytes,
                        getString(row, "index_size"),
                        getString(row, "index_definition")
                ));
            }

            boolean indexesAvailable = !indexes.isEmpty();

            return new VectorIndexPerformanceResponse(
                    indexesAvailable ? "UP" : "DEGRADED",
                    databaseName,
                    "public",
                    "vector_store",
                    indexes.size(),
                    totalIndexSizeBytes,
                    List.copyOf(indexes),
                    Instant.now(),
                    indexesAvailable
                            ? "Vector index performance statistics retrieved successfully."
                            : "No user indexes were found for public.vector_store."
            );

        } catch (DataAccessException exception) {

            logger.error(
                    "Vector index performance monitoring failed",
                    exception
            );

            return new VectorIndexPerformanceResponse(
                    "DOWN",
                    null,
                    "public",
                    "vector_store",
                    0,
                    0L,
                    List.of(),
                    Instant.now(),
                    "Unable to retrieve vector index performance statistics."
            );
        }
    }

    private String getString(Map<String, Object> row, String key) {
        Object value = row.get(key);
        return value == null ? null : value.toString();
    }

    private long getLong(Map<String, Object> row, String key) {
        Object value = row.get(key);
        return value instanceof Number number ? number.longValue() : 0L;
    }
}