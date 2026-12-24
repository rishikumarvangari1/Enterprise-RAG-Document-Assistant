package com.enterprise.embeddingvectordatabase.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Re-embeds stored vectors in public.vector_store using the active embedding model.
 * Preserves existing vectors whenever re-embedding fails for a specific document.
 */
@Service
public class VectorMigrationService {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private final JdbcTemplate jdbcTemplate;
    private final EmbeddingService embeddingService;
    private final EmbeddingModelVersionService modelVersionService;

    public VectorMigrationService(
            JdbcTemplate jdbcTemplate,
            EmbeddingService embeddingService,
            EmbeddingModelVersionService modelVersionService) {
        this.jdbcTemplate = jdbcTemplate;
        this.embeddingService = embeddingService;
        this.modelVersionService = modelVersionService != null
                ? modelVersionService
                : new EmbeddingModelVersionService();
    }

    public Map<String, Object> reembedVectors(Long collectionId, String requestedModel) {
        if (collectionId != null && collectionId <= 0) {
            throw new IllegalArgumentException("collectionId must be a positive number");
        }

        String selectSql = collectionId == null
                ? "SELECT id::text AS document_id, content, metadata::text AS metadata_json "
                        + "FROM public.vector_store ORDER BY id"
                : "SELECT id::text AS document_id, content, metadata::text AS metadata_json "
                        + "FROM public.vector_store "
                        + "WHERE json_typeof(metadata -> 'collection_id') = 'number' "
                        + "AND metadata ->> 'collection_id' = ? ORDER BY id";

        List<Map<String, Object>> rows = collectionId == null
                ? jdbcTemplate.queryForList(selectSql)
                : jdbcTemplate.queryForList(selectSql, String.valueOf(collectionId));

        int migrated = 0;
        int skipped = 0;
        List<String> failedIds = new ArrayList<>();
        int dimensions = 0;

        for (Map<String, Object> row : rows) {
            String id = row.get("document_id") == null ? null : row.get("document_id").toString();
            String content = row.get("content") == null ? null : row.get("content").toString();
            String metadataJson = row.get("metadata_json") == null ? null : row.get("metadata_json").toString();

            if (id == null || id.isBlank() || content == null || content.isBlank()) {
                skipped++;
                continue;
            }

            try {
                float[] embedding = (requestedModel == null || requestedModel.isBlank())
                        ? embeddingService.generateEmbedding(content)
                        : embeddingService.generateEmbedding(content, requestedModel);

                dimensions = embedding.length;
                Map<String, Object> existingMetadata = parseMetadata(metadataJson);
                Map<String, Object> updatedMetadata =
                        modelVersionService.addModelVersionMetadata(existingMetadata);
                String updatedMetadataJson = OBJECT_MAPPER.writeValueAsString(updatedMetadata);
                String vectorLiteral = toVectorLiteral(embedding);

                jdbcTemplate.update(
                        "UPDATE public.vector_store SET embedding = ?::vector, metadata = ?::json WHERE id::text = ?",
                        vectorLiteral,
                        updatedMetadataJson,
                        id);
                migrated++;
            } catch (Exception exception) {
                // Existing vector and metadata remain untouched on failure.
                failedIds.add(id);
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", failedIds.isEmpty());
        result.put("totalScanned", rows.size());
        result.put("migratedCount", migrated);
        result.put("skippedCount", skipped);
        result.put("failedCount", failedIds.size());
        result.put("failedIds", failedIds);
        if (dimensions > 0) {
            result.put("dimensions", dimensions);
        }
        if (collectionId != null) {
            result.put("collectionId", collectionId);
        }
        if (requestedModel != null && !requestedModel.isBlank()) {
            result.put("model", requestedModel.trim());
        }
        return result;
    }

    private Map<String, Object> parseMetadata(String metadataJson) throws Exception {
        if (metadataJson == null || metadataJson.isBlank()) {
            return new LinkedHashMap<>();
        }
        return OBJECT_MAPPER.readValue(
                metadataJson,
                new TypeReference<LinkedHashMap<String, Object>>() {});
    }

    static String toVectorLiteral(float[] embedding) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < embedding.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(embedding[i]);
        }
        sb.append(']');
        return sb.toString();
    }
}
