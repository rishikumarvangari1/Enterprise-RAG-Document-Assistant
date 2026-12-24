
package com.enterprise.embeddingvectordatabase.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.math.BigDecimal;
import java.util.UUID;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VectorStoreService {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private final VectorStore vectorStore;
    private final EmbeddingModelVersionService modelVersionService;
    private final QueryNormalizationService queryNormalizationService;
    private JdbcTemplate jdbcTemplate;

    @Autowired(required = false)
    public void setJdbcTemplate(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Value("${app.vector-storage.batch-size:100}")
    private int storageBatchSize = 100;

    @Autowired
    public VectorStoreService(
            VectorStore vectorStore,
            EmbeddingModelVersionService modelVersionService,
            QueryNormalizationService queryNormalizationService) {

        this.vectorStore = vectorStore;
        this.modelVersionService = modelVersionService != null
                ? modelVersionService
                : new EmbeddingModelVersionService();
        this.queryNormalizationService = queryNormalizationService != null
                ? queryNormalizationService
                : new QueryNormalizationService();
    }

    // Backward-compatible constructor for existing tests.
    public VectorStoreService(
            VectorStore vectorStore,
            EmbeddingModelVersionService modelVersionService) {
        this(vectorStore, modelVersionService, new QueryNormalizationService());
    }

    // Backward-compatible constructor for existing tests.
    public VectorStoreService(VectorStore vectorStore) {
        this(vectorStore, new EmbeddingModelVersionService(),
                new QueryNormalizationService());
    }

    /**
     * Stores text and returns its generated document ID.
     */
    @Transactional
    public String storeText(String text, Map<String, Object> metadata) {

        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException(
                    "Text cannot be null or empty"
            );
        }

        Map<String, Object> validatedMetadata =
                validateAndCopyMetadata(metadata);

        Map<String, Object> trackedMetadata =
                modelVersionService.addModelVersionMetadata(
                        validatedMetadata
                );

        String documentId = UUID.randomUUID().toString();

        Document document = new Document(
                documentId,
                text,
                trackedMetadata
        );

        vectorStore.add(List.of(document));

        return documentId;
    }

    /**
     * Stores multiple documents with embedding model tracking metadata.
     */
    @Transactional
    public String storeText(
            String text,
            Map<String, Object> metadata,
            Long collectionId) {

        Map<String, Object> collectionMetadata =
                addCollectionMetadata(metadata, collectionId);

        return storeText(text, collectionMetadata);
    }
    @Transactional
    public void storeDocuments(List<Document> documents) {

        if (documents == null || documents.isEmpty()) {
            throw new IllegalArgumentException(
                    "No documents to store"
            );
        }

        List<Document> validatedDocuments =
                new ArrayList<>(documents.size());

        for (Document document : documents) {

            if (document == null) {
                throw new IllegalArgumentException(
                        "Document list cannot contain null values"
                );
            }

            Map<String, Object> validatedMetadata =
                    validateAndCopyMetadata(document.getMetadata());

            Map<String, Object> trackedMetadata =
                    modelVersionService.addModelVersionMetadata(
                            validatedMetadata
                    );

            validatedDocuments.add(
                    new Document(
                            document.getId(),
                            document.getText(),
                            trackedMetadata
                    )
            );
        }

        if (storageBatchSize <= 0) {
            throw new IllegalStateException(
                    "Vector storage batch size must be greater than zero");
        }

        for (int start = 0; start < validatedDocuments.size(); start += storageBatchSize) {
            int end = Math.min(start + storageBatchSize, validatedDocuments.size());
            vectorStore.add(validatedDocuments.subList(start, end));
        }
    }

    /**
     * Updates an existing document using its ID.
     */
    @Transactional
    public void storeDocuments(
            List<Document> documents,
            Long collectionId) {

        validateCollectionId(collectionId);

        if (documents == null || documents.isEmpty()) {
            throw new IllegalArgumentException("No documents to store");
        }

        List<Document> collectionDocuments =
                new ArrayList<>(documents.size());

        for (Document document : documents) {
            if (document == null) {
                throw new IllegalArgumentException(
                        "Document list cannot contain null values");
            }

            Map<String, Object> metadata =
                    addCollectionMetadata(
                            document.getMetadata(), collectionId);

            collectionDocuments.add(
                    new Document(document.getId(), document.getText(), metadata));
        }

        storeDocuments(collectionDocuments);
    }
    @Transactional
    public void updateDocument(
            String id,
            String text,
            Map<String, Object> metadata,
            Long collectionId) {

        Map<String, Object> collectionMetadata =
                addCollectionMetadata(metadata, collectionId);

        updateDocument(id, text, collectionMetadata);
    }

    @Transactional
    public void updateDocument(
            String id,
            String text,
            Map<String, Object> metadata) {

        String validatedId = validateDocumentId(id);

        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException(
                    "Text cannot be null or empty"
            );
        }

        Map<String, Object> validatedMetadata =
                validateAndCopyMetadata(metadata);

        Map<String, Object> trackedMetadata =
                modelVersionService.addModelVersionMetadata(
                        validatedMetadata
                );

        Document updatedDocument = new Document(
                validatedId,
                text,
                trackedMetadata
        );

        vectorStore.add(List.of(updatedDocument));
    }

    /**
     * Batch-updates multiple existing documents transactionally.
     */
    @Transactional
    public void updateDocuments(List<Document> documents) {
        storeDocuments(documents);
    }

    /**
     * Checks whether a vector document with the given ID exists in public.vector_store.
     */
    public boolean existsById(String id) {
        String validatedId = validateDocumentId(id);
        JdbcTemplate template = requireJdbcTemplate();
        Boolean exists = template.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM public.vector_store WHERE id::text = ?)",
                Boolean.class,
                validatedId);
        return Boolean.TRUE.equals(exists);
    }

    /**
     * Returns total stored vector count, optionally scoped to one collection.
     */
    public long countVectors(Long collectionId) {
        JdbcTemplate template = requireJdbcTemplate();
        if (collectionId == null) {
            Long count = template.queryForObject(
                    "SELECT COUNT(*) FROM public.vector_store",
                    Long.class);
            return count == null ? 0L : count;
        }
        validateCollectionId(collectionId);
        Long count = template.queryForObject(
                "SELECT COUNT(*) FROM public.vector_store "
                        + "WHERE json_typeof(metadata -> 'collection_id') = 'number' "
                        + "AND metadata ->> 'collection_id' = ?",
                Long.class,
                String.valueOf(collectionId));
        return count == null ? 0L : count;
    }

    /**
     * Returns a paginated list of stored vector documents.
     */
    public List<Document> listVectors(int page, int size, Long collectionId) {
        if (page < 0) {
            throw new IllegalArgumentException("Page index must be non-negative");
        }
        if (size < 1 || size > 100) {
            throw new IllegalArgumentException("Page size must be between 1 and 100");
        }
        if (collectionId != null) {
            validateCollectionId(collectionId);
        }
        JdbcTemplate template = requireJdbcTemplate();
        int offset = page * size;

        String sql = collectionId == null
                ? "SELECT id::text AS document_id, content, metadata::text AS metadata_json "
                        + "FROM public.vector_store ORDER BY id LIMIT ? OFFSET ?"
                : "SELECT id::text AS document_id, content, metadata::text AS metadata_json "
                        + "FROM public.vector_store "
                        + "WHERE json_typeof(metadata -> 'collection_id') = 'number' "
                        + "AND metadata ->> 'collection_id' = ? "
                        + "ORDER BY id LIMIT ? OFFSET ?";

        if (collectionId == null) {
            return template.query(sql, (rs, rowNum) -> mapStoredDocument(
                    rs.getString("document_id"),
                    rs.getString("content"),
                    rs.getString("metadata_json")), size, offset);
        }
        return template.query(sql, (rs, rowNum) -> mapStoredDocument(
                rs.getString("document_id"),
                rs.getString("content"),
                rs.getString("metadata_json")), String.valueOf(collectionId), size, offset);
    }

    private JdbcTemplate requireJdbcTemplate() {
        if (jdbcTemplate == null) {
            throw new IllegalStateException("JdbcTemplate is not configured for vector queries");
        }
        return jdbcTemplate;
    }

    private Document mapStoredDocument(String id, String content, String metadataJson) {
        try {
            Map<String, Object> metadata = metadataJson == null
                    ? new LinkedHashMap<>()
                    : OBJECT_MAPPER.readValue(
                            metadataJson,
                            new TypeReference<LinkedHashMap<String, Object>>() {});
            return new Document(id, content == null ? "" : content, metadata);
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to read stored vector metadata", exception);
        }
    }

    /**
     * Deletes one document using its ID.
     */
    @Transactional
    public void deleteDocument(String id) {

        String validatedId = validateDocumentId(id);

        vectorStore.delete(List.of(validatedId));
    }

    /**
     * Deletes multiple documents using their IDs.
     */
    @Transactional
    public void deleteDocuments(List<String> ids) {

        if (ids == null || ids.isEmpty()) {
            throw new IllegalArgumentException(
                    "Document IDs cannot be null or empty"
            );
        }

        List<String> validatedIds = new ArrayList<>(ids.size());

        for (String id : ids) {

            String validatedId = validateDocumentId(id);

            if (validatedIds.contains(validatedId)) {
                throw new IllegalArgumentException(
                        "Duplicate document ID: " + validatedId
                );
            }

            validatedIds.add(validatedId);
        }

        vectorStore.delete(validatedIds);
    }

    /**
     * Deletes all vector documents belonging to one collection.
     * Documents in other collections and legacy documents are unaffected.
     */
    @Transactional
    public void deleteDocumentsByCollection(Long collectionId) {

        validateCollectionId(collectionId);

        Filter.Expression collectionFilter = new Filter.Expression(
                Filter.ExpressionType.EQ,
                new Filter.Key("collection_id"),
                new Filter.Value(collectionId)
        );

        vectorStore.delete(collectionFilter);
    }
    /**
     * Validates a document ID and returns its trimmed value.

     */
    private String validateDocumentId(String id) {

        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException(
                    "Document ID cannot be null or empty"
            );
        }

        return id.trim();
    }

    /**
     * Searches similar documents.
     */
    public List<Document> searchSimilarText(String query, int topK) {
        return searchSimilarText(query, topK, 0.0);
    }

    /**
     * Searches similar documents with a similarity threshold.
     */
    public List<Document> searchSimilarText(
            String query,
            int topK,
            double similarityThreshold) {

        validateSearchParameters(query, topK);
        validateSimilarityThreshold(similarityThreshold);

        SearchRequest searchRequest = SearchRequest.builder()
                .query(queryNormalizationService.normalize(query))
                .topK(topK)
                .similarityThreshold(similarityThreshold)
                .build();

        return vectorStore.similaritySearch(searchRequest);
    }

    /**
     * Searches documents using a metadata filter.
     */
    public List<Document> searchSimilarText(
            String query,
            int topK,
            String filterExpression) {

        return searchSimilarText(
                query,
                topK,
                filterExpression,
                0.0
        );
    }

    /**
     * Searches documents using metadata filter and similarity threshold.
     */
    public List<Document> searchSimilarText(
            String query,
            int topK,
            String filterExpression,
            double similarityThreshold) {

        validateSearchParameters(query, topK);
        validateSimilarityThreshold(similarityThreshold);

        if (filterExpression == null || filterExpression.isBlank()) {
            throw new IllegalArgumentException(
                    "Metadata filter expression cannot be null or empty"
            );
        }

        SearchRequest searchRequest = SearchRequest.builder()
                .query(queryNormalizationService.normalize(query))
                .topK(topK)
                .filterExpression(filterExpression.trim())
                .similarityThreshold(similarityThreshold)
                .build();

        return vectorStore.similaritySearch(searchRequest);
    }

    /**
     * Checks for exact and semantically similar documents.
     */
    public List<Document> searchSimilarText(
            String query,
            int topK,
            Long collectionId,
            double similarityThreshold) {

        validateCollectionId(collectionId);

        return searchSimilarText(
                query,
                topK,
                "collection_id == " + collectionId,
                similarityThreshold);
    }

    public Map<String, Object> checkForDuplicates(
            String text,
            int topK,
            double similarityThreshold,
            Long collectionId) {

        validateCollectionId(collectionId);
        validateSearchParameters(text, topK);
        validateSimilarityThreshold(similarityThreshold);

        List<Document> matches = searchSimilarText(
                text, topK, collectionId, similarityThreshold);

        return buildDuplicateCheckResponse(text, matches);
    }

    public Map<String, Object> checkForDuplicates(
            String text,
            int topK,
            double similarityThreshold) {

        validateSearchParameters(text, topK);
        validateSimilarityThreshold(similarityThreshold);

        List<Document> matches =
                searchSimilarText(text, topK, similarityThreshold);

        return buildDuplicateCheckResponse(text, matches);
    }

    private Map<String, Object> buildDuplicateCheckResponse(
            String text,
            List<Document> matches) {

        String normalizedText = normalizeDuplicateText(text);

        List<Map<String, Object>> exactDuplicates = new ArrayList<>();
        List<Map<String, Object>> semanticDuplicates = new ArrayList<>();

        for (Document document : matches) {
            if (document == null) {
                continue;
            }

            Map<String, Object> candidate = new LinkedHashMap<>();
            candidate.put("id", document.getId());
            candidate.put("text", document.getText());
            candidate.put("metadata", document.getMetadata());

            if (document.getScore() != null) {
                candidate.put("score", document.getScore());
            }

            if (normalizedText.equals(
                    normalizeDuplicateText(document.getText()))) {
                exactDuplicates.add(candidate);
            } else {
                semanticDuplicates.add(candidate);
            }
        }

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("duplicateFound",
                !exactDuplicates.isEmpty() || !semanticDuplicates.isEmpty());
        response.put("exactDuplicateFound", !exactDuplicates.isEmpty());
        response.put("semanticDuplicateFound", !semanticDuplicates.isEmpty());
        response.put("exactDuplicates", exactDuplicates);
        response.put("semanticDuplicates", semanticDuplicates);
        response.put("checkedCandidates", matches.size());

        return response;
    }

    private String normalizeDuplicateText(String text) {
        if (text == null) {
            return "";
        }

        return text.trim()
                .replaceAll("\\s+", " ")
                .toLowerCase(java.util.Locale.ROOT);
    }
    /**
     * Validates search parameters.
     */
    private void validateCollectionId(Long collectionId) {
        if (collectionId == null || collectionId <= 0) {
            throw new IllegalArgumentException(
                    "Collection ID must be a positive number");
        }
    }

    private static boolean matchesCollectionId(Number existingId, Long collectionId) {
        try {
            return new BigDecimal(existingId.toString())
                    .compareTo(BigDecimal.valueOf(collectionId)) == 0;
        } catch (NumberFormatException exception) {
            return false;
        }
    }

    private Map<String, Object> addCollectionMetadata(
            Map<String, Object> metadata,
            Long collectionId) {

        validateCollectionId(collectionId);

        Map<String, Object> result = validateAndCopyMetadata(metadata);
        Object existingId = result.get("collection_id");

        if (existingId != null) {
            if (!(existingId instanceof Number number)
                    || !matchesCollectionId(number, collectionId)) {
                throw new IllegalArgumentException(
                        "Metadata collection_id does not match the selected collection");
            }
        }

        result.put("collection_id", collectionId);
        return result;
    }
    private void validateSearchParameters(String query, int topK) {

        if (query == null || query.isBlank()) {
            throw new IllegalArgumentException(
                    "Search query cannot be null or empty"
            );
        }

        if (topK <= 0) {
            throw new IllegalArgumentException(
                    "Top K must be greater than zero"
            );
        }
    }

    /**
     * Validates the similarity threshold.
     */
    private void validateSimilarityThreshold(double similarityThreshold) {

        if (!Double.isFinite(similarityThreshold)
                || similarityThreshold < 0.0
                || similarityThreshold > 1.0) {

            throw new IllegalArgumentException(
                    "Similarity threshold must be between 0.0 and 1.0"
            );
        }
    }

    /**
     * Validates and copies metadata.
     */
    private Map<String, Object> validateAndCopyMetadata(
            Map<String, Object> metadata) {

        Map<String, Object> validatedMetadata =
                new LinkedHashMap<>();

        if (metadata == null) {
            return validatedMetadata;
        }

        for (Map.Entry<String, Object> entry : metadata.entrySet()) {

            String key = entry.getKey();
            Object value = entry.getValue();

            if (key == null || key.isBlank()) {
                throw new IllegalArgumentException(
                        "Metadata keys cannot be null or blank"
                );
            }

            String normalizedKey = key.trim();

            if (validatedMetadata.containsKey(normalizedKey)) {
                throw new IllegalArgumentException(
                        "Duplicate metadata key: " + normalizedKey
                );
            }

            if (value == null) {
                throw new IllegalArgumentException(
                        "Metadata values cannot be null"
                );
            }

            if (!(value instanceof String)
                    && !(value instanceof Boolean)
                    && !(value instanceof Number)) {

                throw new IllegalArgumentException(
                        "Unsupported metadata value type for key: "
                                + normalizedKey
                );
            }

            if (value instanceof Double number
                    && !Double.isFinite(number)) {

                throw new IllegalArgumentException(
                        "Metadata cannot contain NaN or infinity"
                );
            }

            if (value instanceof Float number
                    && !Float.isFinite(number)) {

                throw new IllegalArgumentException(
                        "Metadata cannot contain NaN or infinity"
                );
            }

            validatedMetadata.put(normalizedKey, value);
        }

        return validatedMetadata;
    }
}
