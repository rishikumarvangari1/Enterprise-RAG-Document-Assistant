package com.enterprise.embeddingvectordatabase.service;

import com.enterprise.embeddingvectordatabase.monitoring.HealthResponse;
import com.enterprise.embeddingvectordatabase.monitoring.MonitoringResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class MonitoringService {

    private static final Logger logger =
            LoggerFactory.getLogger(MonitoringService.class);

    private static final String CONNECTION_QUERY = "SELECT 1";

    private static final String DATABASE_NAME_QUERY =
            "SELECT current_database()";

    private static final String DATABASE_SIZE_QUERY =
            "SELECT pg_database_size(current_database())";

    private static final String VECTOR_TABLE_EXISTS_QUERY =
            "SELECT to_regclass('public.vector_store') IS NOT NULL";

    private static final String DOCUMENT_COUNT_QUERY =
            "SELECT COUNT(*) FROM public.vector_store";

    private static final String VECTOR_DIMENSIONS_QUERY = """
            SELECT COALESCE(
                (
                    SELECT vector_dims(embedding)
                    FROM public.vector_store
                    WHERE embedding IS NOT NULL
                    LIMIT 1
                ),
                0
            )
            """;

    private final JdbcTemplate jdbcTemplate;
    private final int configuredDimensions;

    public MonitoringService(
            JdbcTemplate jdbcTemplate,
            @Value("${spring.ai.vectorstore.pgvector.dimensions:768}")
            int configuredDimensions) {

        this.jdbcTemplate = jdbcTemplate;
        this.configuredDimensions = configuredDimensions;
    }

    /**
     * Lightweight public health check.
     * Executes only a database connectivity query.
     */
    public HealthResponse getHealth() {

        String status = "UP";
        long startTime = System.nanoTime();

        try {
            jdbcTemplate.queryForObject(
                    CONNECTION_QUERY,
                    Integer.class
            );
        } catch (DataAccessException exception) {
            logger.error("Database health check failed", exception);
            status = "DOWN";
        } finally {
            long elapsedNanos = System.nanoTime() - startTime;

            logger.info(
                    "Health database query duration: {} ms",
                    elapsedNanos / 1_000_000.0
            );
        }

        return new HealthResponse(status, Instant.now());
    }

    /**
     * Detailed diagnostics for authorized administrators.
     */
    public MonitoringResponse getDiagnostics() {

        try {
            jdbcTemplate.queryForObject(
                    CONNECTION_QUERY,
                    Integer.class
            );

            String databaseName = jdbcTemplate.queryForObject(
                    DATABASE_NAME_QUERY,
                    String.class
            );

            Long databaseSize = jdbcTemplate.queryForObject(
                    DATABASE_SIZE_QUERY,
                    Long.class
            );

            Boolean tableExists = jdbcTemplate.queryForObject(
                    VECTOR_TABLE_EXISTS_QUERY,
                    Boolean.class
            );

            if (!Boolean.TRUE.equals(tableExists)) {
                return createResponse(
                        "DEGRADED",
                        "UP",
                        "NOT_FOUND",
                        databaseName,
                        databaseSize,
                        0L,
                        null,
                        "Database is connected, but the vector_store table was not found."
                );
            }

            Long documentCount = jdbcTemplate.queryForObject(
                    DOCUMENT_COUNT_QUERY,
                    Long.class
            );

            Integer actualDimensions = jdbcTemplate.queryForObject(
                    VECTOR_DIMENSIONS_QUERY,
                    Integer.class
            );

            if (actualDimensions != null && actualDimensions == 0) {
                actualDimensions = null;
            }

            boolean dimensionsMatch =
                    actualDimensions == null
                            || actualDimensions == configuredDimensions;

            String status = dimensionsMatch ? "UP" : "DEGRADED";

            String message = dimensionsMatch
                    ? "Database and vector store are operating normally."
                    : "Configured and actual vector dimensions do not match.";

            return createResponse(
                    status,
                    "UP",
                    "AVAILABLE",
                    databaseName,
                    databaseSize,
                    documentCount,
                    actualDimensions,
                    message
            );

        } catch (DataAccessException exception) {

            logger.error(
                    "Database monitoring check failed",
                    exception
            );

            return createResponse(
                    "DOWN",
                    "DOWN",
                    "UNKNOWN",
                    null,
                    0L,
                    0L,
                    null,
                    "Database connection or diagnostics query failed."
            );
        }
    }

    private MonitoringResponse createResponse(
            String status,
            String databaseStatus,
            String vectorTableStatus,
            String databaseName,
            Long databaseSize,
            Long documentCount,
            Integer actualDimensions,
            String message) {

        return new MonitoringResponse(
                status,
                databaseStatus,
                vectorTableStatus,
                databaseName,
                databaseSize == null ? 0L : databaseSize,
                documentCount == null ? 0L : documentCount,
                configuredDimensions,
                actualDimensions,
                Instant.now(),
                message
        );
    }
}