package com.enterprise.embeddingvectordatabase.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Service
public class HybridSearchService {

    private static final String KEYWORD_SEARCH_SQL =
            "SELECT id::text AS document_id, content, metadata::text AS metadata_json, " +
            "ts_rank_cd(to_tsvector('simple', COALESCE(content, '')), " +
            "websearch_to_tsquery('simple', ?)) AS keyword_score " +
            "FROM public.vector_store " +
            "WHERE to_tsvector('simple', COALESCE(content, '')) " +
            "@@ websearch_to_tsquery('simple', ?) " +
            "ORDER BY keyword_score DESC LIMIT ?";

    private static final String COLLECTION_KEYWORD_SEARCH_SQL =
            "SELECT id::text AS document_id, content, metadata::text AS metadata_json, " +
            "ts_rank_cd(to_tsvector('simple', COALESCE(content, '')), " +
            "websearch_to_tsquery('simple', ?)) AS keyword_score " +
            "FROM public.vector_store " +
            "WHERE to_tsvector('simple', COALESCE(content, '')) " +
            "@@ websearch_to_tsquery('simple', ?) " +
            "AND json_typeof(metadata -> 'collection_id') = 'number' " +
            "AND metadata ->> 'collection_id' = ? " +
            "ORDER BY keyword_score DESC LIMIT ?";

    private final JdbcTemplate jdbcTemplate;
    private final VectorStoreService vectorStoreService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${app.hybrid-search.vector-weight:1.0}")
    private double vectorWeight = 1.0;

    @Value("${app.hybrid-search.keyword-weight:1.0}")
    private double keywordWeight = 1.0;

    @Value("${app.hybrid-search.rank-constant:60}")
    private int rankConstant = 60;

    public HybridSearchService(
            JdbcTemplate jdbcTemplate,
            VectorStoreService vectorStoreService) {

        this.jdbcTemplate = jdbcTemplate;
        this.vectorStoreService = vectorStoreService;
    }

    public List<Document> search(
            String query,
            int topK,
            Long collectionId,
            double similarityThreshold) {

        validateParameters(query, topK, collectionId, similarityThreshold);
        validateWeights();

        int candidateLimit = Math.min(500, topK * 2);

        List<Document> semanticDocuments = collectionId == null
                ? vectorStoreService.searchSimilarText(
                        query, candidateLimit, similarityThreshold)
                : vectorStoreService.searchSimilarText(
                        query, candidateLimit, collectionId, similarityThreshold);

        List<Document> keywordDocuments = searchKeywords(
                query, candidateLimit, collectionId);

        Map<String, Candidate> candidates = new LinkedHashMap<>();

        addRankedDocuments(candidates, semanticDocuments, true);
        addRankedDocuments(candidates, keywordDocuments, false);

        return candidates.values().stream()
                .sorted(Comparator.comparingDouble(
                        (Candidate candidate) -> candidate.score).reversed())
                .limit(topK)
                .map(this::toRankedDocument)
                .toList();
    }

    private List<Document> searchKeywords(
            String query,
            int limit,
            Long collectionId) {

        if (collectionId == null) {
            return jdbcTemplate.query(
                    KEYWORD_SEARCH_SQL,
                    (rs, rowNum) -> mapDocument(
                            rs.getString("document_id"),
                            rs.getString("content"),
                            rs.getString("metadata_json")),
                    query,
                    query,
                    limit);
        }

        return jdbcTemplate.query(
                COLLECTION_KEYWORD_SEARCH_SQL,
                (rs, rowNum) -> mapDocument(
                        rs.getString("document_id"),
                        rs.getString("content"),
                        rs.getString("metadata_json")),
                query,
                query,
                String.valueOf(collectionId),
                limit);
    }

    private Document mapDocument(
            String id,
            String content,
            String metadataJson) {

        try {
            Map<String, Object> metadata = metadataJson == null
                    ? new LinkedHashMap<>()
                    : objectMapper.readValue(
                            metadataJson,
                            new TypeReference<LinkedHashMap<String, Object>>() {});

            return new Document(id, content, metadata);

        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Unable to read document metadata during keyword search",
                    exception);
        }
    }

    private void addRankedDocuments(
            Map<String, Candidate> candidates,
            List<Document> documents,
            boolean semantic) {

        if (documents == null) {
            return;
        }

        int rank = 0;

        for (Document document : documents) {
            if (document == null) {
                continue;
            }

            rank++;

            String documentId = document.getId();

            String key = documentId == null || documentId.isBlank()
                    ? document.getText()
                    : documentId;

            if (key == null || key.isBlank()) {
                continue;
            }

            Candidate candidate = candidates.computeIfAbsent(
                    key,
                    ignored -> new Candidate(document));

            if (semantic && candidate.semanticRank == 0) {
                candidate.semanticRank = rank;
                candidate.score += vectorWeight / (rankConstant + rank);
            } else if (!semantic && candidate.keywordRank == 0) {
                candidate.keywordRank = rank;
                candidate.score += keywordWeight / (rankConstant + rank);
            }
        }
    }

    private Document toRankedDocument(Candidate candidate) {

        Map<String, Object> metadata =
                new LinkedHashMap<>(candidate.document.getMetadata());

        metadata.put("hybridScore", candidate.score);
        metadata.put("semanticRank", candidate.semanticRank);
        metadata.put("keywordRank", candidate.keywordRank);

        String documentId = candidate.document.getId();

        if (documentId == null || documentId.isBlank()) {
            documentId = UUID.nameUUIDFromBytes(
                    candidate.document.getText().getBytes(StandardCharsets.UTF_8))
                    .toString();
        }

        return new Document(
                documentId,
                candidate.document.getText(),
                metadata);
    }

    private void validateParameters(
            String query,
            int topK,
            Long collectionId,
            double similarityThreshold) {

        if (query == null || query.isBlank()) {
            throw new IllegalArgumentException("Search query cannot be empty");
        }

        if (topK < 1 || topK > 100) {
            throw new IllegalArgumentException("topK must be between 1 and 100");
        }

        if (collectionId != null && collectionId <= 0) {
            throw new IllegalArgumentException("Collection ID must be positive");
        }

        if (!Double.isFinite(similarityThreshold)
                || similarityThreshold < 0
                || similarityThreshold > 1) {
            throw new IllegalArgumentException(
                    "Similarity threshold must be between 0 and 1");
        }
    }

    private void validateWeights() {

        if (!Double.isFinite(vectorWeight)
                || !Double.isFinite(keywordWeight)
                || vectorWeight < 0
                || keywordWeight < 0
                || vectorWeight + keywordWeight <= 0) {
            throw new IllegalStateException(
                    "Hybrid search weights must be non-negative and their sum must be positive");
        }

        if (rankConstant < 1) {
            throw new IllegalStateException(
                    "Hybrid search rank constant must be at least 1");
        }
    }

    private static class Candidate {

        private final Document document;
        private int semanticRank;
        private int keywordRank;
        private double score;

        private Candidate(Document document) {
            this.document = document;
        }
    }
}
