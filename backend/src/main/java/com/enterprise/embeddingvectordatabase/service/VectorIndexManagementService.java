package com.enterprise.embeddingvectordatabase.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Safely manages pgvector HNSW and IVFFlat indexes on public.vector_store.
 * All identifiers and parameters are strictly allowlisted/bounded before SQL execution.
 */
@Service
public class VectorIndexManagementService {

    private static final Pattern INDEX_NAME_PATTERN =
            Pattern.compile("^[a-z][a-z0-9_]{2,62}$");

    public enum IndexType {
        HNSW,
        IVFFLAT
    }

    public enum DistanceMetric {
        COSINE("vector_cosine_ops"),
        L2("vector_l2_ops"),
        INNER_PRODUCT("vector_ip_ops");

        private final String opClass;

        DistanceMetric(String opClass) {
            this.opClass = opClass;
        }

        public String opClass() {
            return opClass;
        }
    }

    private final JdbcTemplate jdbcTemplate;

    public VectorIndexManagementService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<Map<String, Object>> listIndexes() {
        return jdbcTemplate.queryForList("""
                SELECT indexname AS index_name, indexdef AS index_definition
                FROM pg_indexes
                WHERE schemaname = 'public'
                  AND tablename = 'vector_store'
                ORDER BY indexname
                """);
    }

    public Map<String, Object> ensureHnswIndex(
            String indexName,
            DistanceMetric metric,
            int m,
            int efConstruction) {

        String safeName = validateIndexName(indexName);
        DistanceMetric safeMetric = metric == null ? DistanceMetric.COSINE : metric;
        if (m < 2 || m > 100) {
            throw new IllegalArgumentException("HNSW parameter m must be between 2 and 100");
        }
        if (efConstruction < 4 || efConstruction > 1000) {
            throw new IllegalArgumentException("HNSW parameter ef_construction must be between 4 and 1000");
        }

        String ddl = "CREATE INDEX IF NOT EXISTS " + safeName
                + " ON public.vector_store USING hnsw (embedding " + safeMetric.opClass() + ")"
                + " WITH (m = " + m + ", ef_construction = " + efConstruction + ")";

        jdbcTemplate.execute(ddl);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("indexName", safeName);
        response.put("indexType", IndexType.HNSW.name());
        response.put("metric", safeMetric.name());
        response.put("m", m);
        response.put("efConstruction", efConstruction);
        response.put("ddl", ddl);
        return response;
    }

    public Map<String, Object> ensureIvfFlatIndex(
            String indexName,
            DistanceMetric metric,
            int lists) {

        String safeName = validateIndexName(indexName);
        DistanceMetric safeMetric = metric == null ? DistanceMetric.COSINE : metric;
        if (lists < 1 || lists > 4096) {
            throw new IllegalArgumentException("IVFFlat parameter lists must be between 1 and 4096");
        }

        String ddl = "CREATE INDEX IF NOT EXISTS " + safeName
                + " ON public.vector_store USING ivfflat (embedding " + safeMetric.opClass() + ")"
                + " WITH (lists = " + lists + ")";

        jdbcTemplate.execute(ddl);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("indexName", safeName);
        response.put("indexType", IndexType.IVFFLAT.name());
        response.put("metric", safeMetric.name());
        response.put("lists", lists);
        response.put("ddl", ddl);
        return response;
    }

    public DistanceMetric parseMetric(String rawMetric) {
        if (rawMetric == null || rawMetric.isBlank()) {
            return DistanceMetric.COSINE;
        }
        try {
            return DistanceMetric.valueOf(rawMetric.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(
                    "Unsupported index metric: " + rawMetric
                            + ". Supported values: COSINE, L2, INNER_PRODUCT");
        }
    }

    private String validateIndexName(String indexName) {
        if (indexName == null || !INDEX_NAME_PATTERN.matcher(indexName.trim()).matches()) {
            throw new IllegalArgumentException(
                    "Index name must match ^[a-z][a-z0-9_]{2,62}$");
        }
        return indexName.trim();
    }
}
