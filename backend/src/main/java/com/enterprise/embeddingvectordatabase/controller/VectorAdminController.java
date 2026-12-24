package com.enterprise.embeddingvectordatabase.controller;

import com.enterprise.embeddingvectordatabase.service.VectorIndexManagementService;
import com.enterprise.embeddingvectordatabase.service.VectorMigrationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * ADMIN-only endpoints (protected by /api/monitoring/** in SecurityConfig)
 * for vector re-embedding migrations and pgvector HNSW/IVFFlat index management.
 */
@RestController
@RequestMapping("/api/monitoring/vector-admin")
public class VectorAdminController {

    private final VectorMigrationService migrationService;
    private final VectorIndexManagementService indexManagementService;

    public VectorAdminController(
            VectorMigrationService migrationService,
            VectorIndexManagementService indexManagementService) {
        this.migrationService = migrationService;
        this.indexManagementService = indexManagementService;
    }

    @PostMapping("/migrate")
    public Map<String, Object> migrateVectors(@RequestBody(required = false) Map<String, Object> request) {
        Long collectionId = null;
        String model = null;

        if (request != null) {
            Object rawCollection = request.get("collectionId");
            if (rawCollection != null) {
                if (!(rawCollection instanceof Number num) || num.longValue() <= 0) {
                    throw new IllegalArgumentException("collectionId must be a positive whole number");
                }
                collectionId = num.longValue();
            }

            Object rawModel = request.get("model");
            if (rawModel != null) {
                if (!(rawModel instanceof String str)) {
                    throw new IllegalArgumentException("model must be a string");
                }
                model = str;
            }
        }

        return migrationService.reembedVectors(collectionId, model);
    }

    @GetMapping("/indexes")
    public List<Map<String, Object>> listIndexes() {
        return indexManagementService.listIndexes();
    }

    @PostMapping("/indexes/hnsw")
    public Map<String, Object> ensureHnswIndex(@RequestBody Map<String, Object> request) {
        if (request == null || request.isEmpty()) {
            throw new IllegalArgumentException("Request body cannot be empty");
        }
        String indexName = requireString(request, "indexName");
        VectorIndexManagementService.DistanceMetric metric =
                indexManagementService.parseMetric(optionalString(request, "metric"));
        int m = optionalInt(request, "m", 16);
        int efConstruction = optionalInt(request, "efConstruction", 64);
        return indexManagementService.ensureHnswIndex(indexName, metric, m, efConstruction);
    }

    @PostMapping("/indexes/ivfflat")
    public Map<String, Object> ensureIvfFlatIndex(@RequestBody Map<String, Object> request) {
        if (request == null || request.isEmpty()) {
            throw new IllegalArgumentException("Request body cannot be empty");
        }
        String indexName = requireString(request, "indexName");
        VectorIndexManagementService.DistanceMetric metric =
                indexManagementService.parseMetric(optionalString(request, "metric"));
        int lists = optionalInt(request, "lists", 100);
        return indexManagementService.ensureIvfFlatIndex(indexName, metric, lists);
    }

    private String requireString(Map<String, Object> request, String key) {
        Object value = request.get(key);
        if (!(value instanceof String str) || str.isBlank()) {
            throw new IllegalArgumentException(key + " is required");
        }
        return str;
    }

    private String optionalString(Map<String, Object> request, String key) {
        Object value = request.get(key);
        if (value == null) {
            return null;
        }
        if (!(value instanceof String str)) {
            throw new IllegalArgumentException(key + " must be a string");
        }
        return str;
    }

    private int optionalInt(Map<String, Object> request, String key, int defaultValue) {
        Object value = request.get(key);
        if (value == null) {
            return defaultValue;
        }
        if (!(value instanceof Number number)) {
            throw new IllegalArgumentException(key + " must be a whole number");
        }
        return number.intValue();
    }
}
