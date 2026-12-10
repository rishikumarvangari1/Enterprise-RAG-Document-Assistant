package com.enterprise.embeddingvectordatabase.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class QueryNormalizationServiceTest {

    private final QueryNormalizationService service =
            new QueryNormalizationService();

    @Test
    void shouldTrimLeadingAndTrailingWhitespace() {
        assertEquals(
                "Spring AI retrieval",
                service.normalize("   Spring AI retrieval   "));
    }

    @Test
    void shouldCollapseRepeatedSpaces() {
        assertEquals(
                "Spring AI retrieval",
                service.normalize("Spring    AI     retrieval"));
    }

    @Test
    void shouldNormalizeTabsAndNewlines() {
        assertEquals(
                "Spring AI retrieval",
                service.normalize("Spring\tAI\nretrieval"));
    }

    @Test
    void shouldNormalizeMixedWhitespace() {
        assertEquals(
                "Hybrid search query",
                service.normalize("  Hybrid\t  search\r\n query  "));
    }

    @Test
    void shouldPreserveCapitalization() {
        assertEquals(
                "Spring AI PostgreSQL",
                service.normalize("Spring AI PostgreSQL"));
    }

    @Test
    void shouldPreservePunctuation() {
        assertEquals(
                "What is RAG? Explain RRF!",
                service.normalize("What is RAG? Explain RRF!"));
    }

    @Test
    void shouldReturnEmptyStringForNull() {
        assertEquals("", service.normalize(null));
    }

    @Test
    void shouldReturnEmptyStringForWhitespaceOnlyInput() {
        assertEquals("", service.normalize(" \t\r\n "));
    }

    @Test
    void shouldPreserveAlreadyNormalizedQuery() {
        assertEquals(
                "vector database search",
                service.normalize("vector database search"));
    }
}