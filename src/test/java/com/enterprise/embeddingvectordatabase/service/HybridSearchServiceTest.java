package com.enterprise.embeddingvectordatabase.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.document.Document;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.test.util.ReflectionTestUtils;

import java.sql.ResultSet;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HybridSearchServiceTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Mock
    private VectorStoreService vectorStoreService;

    @Test
    void shouldMergeSemanticAndKeywordResultsWithoutDuplicates() {

        Document shared = new Document(
                "shared-id", "Spring AI hybrid search", Map.of("source", "shared"));

        Document semanticOnly = new Document(
                "semantic-id", "Semantic vector result", Map.of("source", "vector"));

        Document keywordOnly = new Document(
                "keyword-id", "Keyword full text result", Map.of("source", "keyword"));

        when(vectorStoreService.searchSimilarText("Spring AI", 20, 0.0))
                .thenReturn(List.of(shared, semanticOnly));

        when(jdbcTemplate.query(
                anyString(),
                ArgumentMatchers.<RowMapper<Document>>any(),
                any(Object[].class)))
                .thenReturn(List.of(shared, keywordOnly));

        HybridSearchService service =
                new HybridSearchService(jdbcTemplate, vectorStoreService);

        List<Document> results = service.search("Spring AI", 10, null, 0.0);

        assertEquals(3, results.size());

        assertEquals(
                1,
                results.stream()
                        .filter(document -> "shared-id".equals(document.getId()))
                        .count(),
                "A document found by both search methods must appear only once");

        Document sharedResult = results.stream()
                .filter(document -> "shared-id".equals(document.getId()))
                .findFirst()
                .orElseThrow();

        assertTrue((Double) sharedResult.getMetadata().get("hybridScore") > 0);
        assertEquals(1, sharedResult.getMetadata().get("semanticRank"));
        assertEquals(1, sharedResult.getMetadata().get("keywordRank"));

        assertEquals("shared", sharedResult.getMetadata().get("source"));
    }

    @Test
    void shouldRespectRequestedTopK() {

        Document first = new Document("one", "First result", Map.of());
        Document second = new Document("two", "Second result", Map.of());

        when(vectorStoreService.searchSimilarText("test", 2, 0.0))
                .thenReturn(List.of(first, second));

        when(jdbcTemplate.query(
                anyString(),
                ArgumentMatchers.<RowMapper<Document>>any(),
                any(Object[].class)))
                .thenReturn(List.of());

        HybridSearchService service =
                new HybridSearchService(jdbcTemplate, vectorStoreService);

        List<Document> results = service.search("test", 1, null, 0.0);

        assertEquals(1, results.size());
    }

    @Test
    void shouldRejectBlankQuery() {

        HybridSearchService service =
                new HybridSearchService(jdbcTemplate, vectorStoreService);

        assertThrows(
                IllegalArgumentException.class,
                () -> service.search(" ", 5, null, 0.0));

        verifyNoInteractions(jdbcTemplate, vectorStoreService);
    }

    @Test
    void shouldRejectInvalidTopK() {

        HybridSearchService service =
                new HybridSearchService(jdbcTemplate, vectorStoreService);

        assertThrows(
                IllegalArgumentException.class,
                () -> service.search("test", 101, null, 0.0));

        verifyNoInteractions(jdbcTemplate, vectorStoreService);
    }

    @Test
    void shouldRejectInvalidCollectionId() {

        HybridSearchService service =
                new HybridSearchService(jdbcTemplate, vectorStoreService);

        assertThrows(
                IllegalArgumentException.class,
                () -> service.search("test", 5, 0L, 0.0));

        verifyNoInteractions(jdbcTemplate, vectorStoreService);
    }

    @Test
    void shouldRejectInvalidSimilarityThreshold() {

        HybridSearchService service =
                new HybridSearchService(jdbcTemplate, vectorStoreService);

        assertThrows(
                IllegalArgumentException.class,
                () -> service.search("test", 5, null, 1.5));

        verifyNoInteractions(jdbcTemplate, vectorStoreService);
    }

    @Test
    void shouldCalculateExactReciprocalRankFusionScores() {

        Document semanticFirst =
                new Document("semantic-first", "Semantic first", Map.of());

        Document shared =
                new Document("shared", "Shared document", Map.of());

        Document keywordOnly =
                new Document("keyword-only", "Keyword only", Map.of());

        when(vectorStoreService.searchSimilarText("test", 6, 0.0))
                .thenReturn(List.of(semanticFirst, shared));

        when(jdbcTemplate.query(
                anyString(),
                ArgumentMatchers.<RowMapper<Document>>any(),
                any(Object[].class)))
                .thenReturn(List.of(shared, keywordOnly));

        HybridSearchService service =
                new HybridSearchService(jdbcTemplate, vectorStoreService);

        ReflectionTestUtils.setField(service, "vectorWeight", 2.0);
        ReflectionTestUtils.setField(service, "keywordWeight", 3.0);
        ReflectionTestUtils.setField(service, "rankConstant", 10);

        List<Document> results = service.search("test", 3, null, 0.0);

        assertEquals(3, results.size());

        Map<String, Document> byId = results.stream()
                .collect(java.util.stream.Collectors.toMap(
                        Document::getId, document -> document));

        double semanticFirstScore = 2.0 / 11.0;
        double sharedScore = (2.0 / 12.0) + (3.0 / 11.0);
        double keywordOnlyScore = 3.0 / 12.0;

        assertEquals(
                semanticFirstScore,
                (Double) byId.get("semantic-first").getMetadata().get("hybridScore"),
                1.0e-9);

        assertEquals(
                sharedScore,
                (Double) byId.get("shared").getMetadata().get("hybridScore"),
                1.0e-9);

        assertEquals(
                keywordOnlyScore,
                (Double) byId.get("keyword-only").getMetadata().get("hybridScore"),
                1.0e-9);

        assertEquals("shared", results.get(0).getId());
        assertEquals(2, byId.get("shared").getMetadata().get("semanticRank"));
        assertEquals(1, byId.get("shared").getMetadata().get("keywordRank"));
    }

    @Test
    void shouldUseCollectionSpecificKeywordSearchSqlAndParameters() {

        when(vectorStoreService.searchSimilarText("test", 4, 7L, 0.0))
                .thenReturn(List.of());

        when(jdbcTemplate.query(
                anyString(),
                ArgumentMatchers.<RowMapper<Document>>any(),
                any(Object[].class)))
                .thenReturn(List.of());

        HybridSearchService service =
                new HybridSearchService(jdbcTemplate, vectorStoreService);

        service.search("test", 2, 7L, 0.0);

        ArgumentCaptor<String> sqlCaptor =
                ArgumentCaptor.forClass(String.class);

        ArgumentCaptor<Object[]> argumentsCaptor =
                ArgumentCaptor.forClass(Object[].class);

        verify(jdbcTemplate).query(
                sqlCaptor.capture(),
                ArgumentMatchers.<RowMapper<Document>>any(),
                argumentsCaptor.capture());

        assertTrue(sqlCaptor.getValue().contains("collection_id"));
        assertTrue(sqlCaptor.getValue().contains("json_typeof"));
        assertArrayEquals(
                new Object[]{"test", "test", "7", 4},
                argumentsCaptor.getValue());
    }

    @Test
    void shouldRejectHybridSearchWhenBothWeightsAreZero() {

        HybridSearchService service =
                new HybridSearchService(jdbcTemplate, vectorStoreService);

        ReflectionTestUtils.setField(service, "vectorWeight", 0.0);
        ReflectionTestUtils.setField(service, "keywordWeight", 0.0);

        assertThrows(
                IllegalStateException.class,
                () -> service.search("test", 5, null, 0.0));

        verifyNoInteractions(jdbcTemplate, vectorStoreService);
    }

    @Test
    void shouldRejectInvalidRankConstant() {

        HybridSearchService service =
                new HybridSearchService(jdbcTemplate, vectorStoreService);

        ReflectionTestUtils.setField(service, "rankConstant", 0);

        assertThrows(
                IllegalStateException.class,
                () -> service.search("test", 5, null, 0.0));

        verifyNoInteractions(jdbcTemplate, vectorStoreService);
    }

    @Test
    void shouldMapKeywordSearchResultAndPreserveMetadata() throws Exception {

        ResultSet resultSet = mock(ResultSet.class);

        when(resultSet.getString("document_id")).thenReturn("keyword-1");
        when(resultSet.getString("content")).thenReturn("PostgreSQL keyword result");
        when(resultSet.getString("metadata_json"))
                .thenReturn("{\"source\":\"keyword-test\",\"page\":2}");

        when(vectorStoreService.searchSimilarText("keyword query", 4, 0.0))
                .thenReturn(List.of());

        when(jdbcTemplate.query(
                anyString(),
                ArgumentMatchers.<RowMapper<Document>>any(),
                any(Object[].class)))
                .thenAnswer(invocation -> {
                    RowMapper<Document> mapper = invocation.getArgument(1);
                    return List.of(mapper.mapRow(resultSet, 0));
                });

        HybridSearchService service =
                new HybridSearchService(jdbcTemplate, vectorStoreService);

        List<Document> results =
                service.search("keyword query", 2, null, 0.0);

        assertEquals(1, results.size());
        assertEquals("keyword-1", results.get(0).getId());
        assertEquals("PostgreSQL keyword result", results.get(0).getText());
        assertEquals("keyword-test",
                results.get(0).getMetadata().get("source"));
        assertEquals(2,
                results.get(0).getMetadata().get("page"));
        assertTrue((Double) results.get(0).getMetadata().get("hybridScore") > 0);
    }

    @Test
    void shouldHandleNullKeywordResultMetadata() throws Exception {

        ResultSet resultSet = mock(ResultSet.class);

        when(resultSet.getString("document_id")).thenReturn("keyword-null-meta");
        when(resultSet.getString("content")).thenReturn("Result without metadata");
        when(resultSet.getString("metadata_json")).thenReturn(null);

        when(vectorStoreService.searchSimilarText("keyword query", 4, 0.0))
                .thenReturn(List.of());

        when(jdbcTemplate.query(
                anyString(),
                ArgumentMatchers.<RowMapper<Document>>any(),
                any(Object[].class)))
                .thenAnswer(invocation -> {
                    RowMapper<Document> mapper = invocation.getArgument(1);
                    return List.of(mapper.mapRow(resultSet, 0));
                });

        HybridSearchService service =
                new HybridSearchService(jdbcTemplate, vectorStoreService);

        List<Document> results =
                service.search("keyword query", 2, null, 0.0);

        assertEquals(1, results.size());
        assertEquals("keyword-null-meta", results.get(0).getId());
        assertTrue(results.get(0).getMetadata().containsKey("hybridScore"));
        assertFalse(results.get(0).getMetadata().containsKey("source"));
    }

    @Test
    void shouldRejectMalformedKeywordResultMetadata() throws Exception {

        ResultSet resultSet = mock(ResultSet.class);

        when(resultSet.getString("document_id")).thenReturn("keyword-invalid-meta");
        when(resultSet.getString("content")).thenReturn("Invalid metadata result");
        when(resultSet.getString("metadata_json")).thenReturn("{invalid-json");

        when(vectorStoreService.searchSimilarText("keyword query", 4, 0.0))
                .thenReturn(List.of());

        when(jdbcTemplate.query(
                anyString(),
                ArgumentMatchers.<RowMapper<Document>>any(),
                any(Object[].class)))
                .thenAnswer(invocation -> {
                    RowMapper<Document> mapper = invocation.getArgument(1);
                    return List.of(mapper.mapRow(resultSet, 0));
                });

        HybridSearchService service =
                new HybridSearchService(jdbcTemplate, vectorStoreService);

        assertThrows(
                IllegalStateException.class,
                () -> service.search("keyword query", 2, null, 0.0)
        );
    }

    @Test
    void shouldUseStandardKeywordSearchSqlAndParameters() {

        when(vectorStoreService.searchSimilarText("keyword query", 4, 0.0))
                .thenReturn(List.of());

        when(jdbcTemplate.query(
                anyString(),
                ArgumentMatchers.<RowMapper<Document>>any(),
                any(Object[].class)))
                .thenReturn(List.of());

        HybridSearchService service =
                new HybridSearchService(jdbcTemplate, vectorStoreService);

        service.search("keyword query", 2, null, 0.0);

        ArgumentCaptor<String> sqlCaptor =
                ArgumentCaptor.forClass(String.class);

        ArgumentCaptor<Object[]> argumentsCaptor =
                ArgumentCaptor.forClass(Object[].class);

        verify(jdbcTemplate).query(
                sqlCaptor.capture(),
                ArgumentMatchers.<RowMapper<Document>>any(),
                argumentsCaptor.capture()
        );

        String sql = sqlCaptor.getValue();

        assertTrue(sql.contains("to_tsvector"));
        assertTrue(sql.contains("websearch_to_tsquery"));
        assertTrue(sql.contains("ORDER BY keyword_score DESC"));

        assertArrayEquals(
                new Object[]{"keyword query", "keyword query", 4},
                argumentsCaptor.getValue()
        );
    }
    @Test
    void shouldHandleNullSemanticAndKeywordResultLists() {
        when(vectorStoreService.searchSimilarText("null results", 4, 0.0))
                .thenReturn(null);

        when(jdbcTemplate.query(
                anyString(),
                ArgumentMatchers.<RowMapper<Document>>any(),
                any(Object[].class)))
                .thenReturn(null);

        HybridSearchService service =
                new HybridSearchService(jdbcTemplate, vectorStoreService);

        List<Document> results =
                service.search("null results", 2, null, 0.0);

        assertTrue(results.isEmpty());
    }

    @Test
    void shouldHandleNullDocumentsFallbackKeysAndRepeatedCandidates() {
        Document fallback = mock(Document.class);
        when(fallback.getId()).thenReturn(null);
        when(fallback.getText()).thenReturn("fallback document");
        when(fallback.getMetadata()).thenReturn(Map.of());

        Document blankFallback = mock(Document.class);
        when(blankFallback.getId()).thenReturn(null);
        when(blankFallback.getText()).thenReturn("   ");

        Document nullKeyFallback = mock(Document.class);
        when(nullKeyFallback.getId()).thenReturn(null);
        when(nullKeyFallback.getText()).thenReturn(null);

        Document firstDuplicate = new Document("repeated-id", "First version", Map.of());
        Document secondDuplicate = new Document("repeated-id", "Second version", Map.of());

        when(vectorStoreService.searchSimilarText("edge cases", 8, 0.0))
                .thenReturn(java.util.Arrays.asList(
                        null, fallback, blankFallback, nullKeyFallback,
                        firstDuplicate, secondDuplicate));

        when(jdbcTemplate.query(
                anyString(),
                ArgumentMatchers.<RowMapper<Document>>any(),
                any(Object[].class)))
                .thenReturn(List.of());

        HybridSearchService service =
                new HybridSearchService(jdbcTemplate, vectorStoreService);

        List<Document> results =
                service.search("edge cases", 4, null, 0.0);

        assertEquals(2, results.size());

        Document fallbackResult = results.stream()
                .filter(document -> "fallback document".equals(document.getText()))
                .findFirst()
                .orElseThrow();

        Document duplicateResult = results.stream()
                .filter(document -> "repeated-id".equals(document.getId()))
                .findFirst()
                .orElseThrow();

        assertEquals(1, fallbackResult.getMetadata().get("semanticRank"));
        assertEquals(4, duplicateResult.getMetadata().get("semanticRank"));
    }

    @Test
    void shouldIgnoreRepeatedKeywordCandidatesWithoutDoubleCountingRank() {
        Document first = new Document(
                "repeated-keyword-id", "First keyword version", Map.of("source", "keyword"));

        Document repeated = new Document(
                "repeated-keyword-id", "Second keyword version", Map.of("source", "keyword"));

        when(vectorStoreService.searchSimilarText("repeated keyword", 8, 0.0))
                .thenReturn(List.of());

        when(jdbcTemplate.query(
                anyString(),
                ArgumentMatchers.<RowMapper<Document>>any(),
                any(Object[].class)))
                .thenReturn(List.of(first, repeated));

        HybridSearchService service =
                new HybridSearchService(jdbcTemplate, vectorStoreService);

        List<Document> results =
                service.search("repeated keyword", 4, null, 0.0);

        assertEquals(1, results.size());

        Document result = results.get(0);

        assertEquals("repeated-keyword-id", result.getId());
        assertEquals(1, result.getMetadata().get("keywordRank"));
        assertEquals(
                1.0 / 61.0,
                (Double) result.getMetadata().get("hybridScore"),
                0.0000001);
    }
    @Test
    void shouldRejectAdditionalInvalidHybridSearchParameters() {
        HybridSearchService service =
                new HybridSearchService(jdbcTemplate, vectorStoreService);

        assertThrows(IllegalArgumentException.class,
                () -> service.search(null, 5, null, 0.0));

        assertThrows(IllegalArgumentException.class,
                () -> service.search("valid query", 0, null, 0.0));

        assertThrows(IllegalArgumentException.class,
                () -> service.search("valid query", 5, null, Double.NaN));

        assertThrows(IllegalArgumentException.class,
                () -> service.search("valid query", 5, null, -0.1));

        verifyNoInteractions(jdbcTemplate, vectorStoreService);
    }

    @Test
    void shouldRejectNegativeAndNonFiniteHybridWeights() {
        for (double[] weights : new double[][] {
                {-1.0, 2.0},
                {2.0, -1.0},
                {Double.NaN, 1.0},
                {1.0, Double.POSITIVE_INFINITY}
        }) {
            HybridSearchService service =
                    new HybridSearchService(jdbcTemplate, vectorStoreService);

            ReflectionTestUtils.setField(service, "vectorWeight", weights[0]);
            ReflectionTestUtils.setField(service, "keywordWeight", weights[1]);

            assertThrows(IllegalStateException.class,
                    () -> service.search("valid query", 5, null, 0.0));
        }

        verifyNoInteractions(jdbcTemplate, vectorStoreService);
    }

    @Test
    void shouldGenerateFallbackIdForBlankDocumentId() {
        Document blankIdDocument = mock(Document.class);
        when(blankIdDocument.getId()).thenReturn("");
        when(blankIdDocument.getText()).thenReturn("blank-id fallback document");
        when(blankIdDocument.getMetadata()).thenReturn(Map.of());

        when(vectorStoreService.searchSimilarText("blank id", 6, 0.0))
                .thenReturn(List.of(blankIdDocument));

        when(jdbcTemplate.query(
                anyString(),
                ArgumentMatchers.<RowMapper<Document>>any(),
                any(Object[].class)))
                .thenReturn(List.of());

        HybridSearchService service =
                new HybridSearchService(jdbcTemplate, vectorStoreService);

        List<Document> results =
                service.search("blank id", 3, null, 0.0);

        assertEquals(1, results.size());
        assertEquals("blank-id fallback document", results.get(0).getText());
        assertTrue(
                results.get(0).getId() != null
                        && !results.get(0).getId().isBlank());
    }
    @Test
    void shouldExecuteCollectionSpecificKeywordRowMapper() throws Exception {

        ResultSet resultSet = mock(ResultSet.class);

        when(resultSet.getString("document_id"))
                .thenReturn("collection-keyword-1");
        when(resultSet.getString("content"))
                .thenReturn("Collection-specific PostgreSQL result");
        when(resultSet.getString("metadata_json"))
                .thenReturn("{\"source\":\"collection-keyword\",\"collection_id\":7}");

        when(vectorStoreService.searchSimilarText(
                "collection keyword", 4, 7L, 0.0))
                .thenReturn(List.of());

        when(jdbcTemplate.query(
                anyString(),
                ArgumentMatchers.<RowMapper<Document>>any(),
                any(Object[].class)))
                .thenAnswer(invocation -> {
                    RowMapper<Document> mapper = invocation.getArgument(1);
                    return List.of(mapper.mapRow(resultSet, 0));
                });

        HybridSearchService service =
                new HybridSearchService(jdbcTemplate, vectorStoreService);

        List<Document> results =
                service.search("collection keyword", 2, 7L, 0.0);

        assertEquals(1, results.size());
        assertEquals("collection-keyword-1", results.get(0).getId());
        assertEquals(
                "Collection-specific PostgreSQL result",
                results.get(0).getText());
        assertEquals(
                "collection-keyword",
                results.get(0).getMetadata().get("source"));
        assertEquals(
                7,
                results.get(0).getMetadata().get("collection_id"));
    }}
