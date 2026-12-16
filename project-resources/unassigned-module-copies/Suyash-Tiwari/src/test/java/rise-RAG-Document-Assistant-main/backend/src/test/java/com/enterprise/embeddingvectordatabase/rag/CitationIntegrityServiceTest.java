package com.enterprise.embeddingvectordatabase.rag;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CitationIntegrityServiceTest {

    private final CitationIntegrityService service =
            new CitationIntegrityService();

    @Test
    void shouldAcceptCitationsMatchingRetrievedSources() {
        CitationIntegrity result = service.validate(
                "PGVector stores embeddings [S1]. Ollama generates answers [S2].",
                List.of("S1", "S2")
        );

        assertEquals("VALID", result.status());
        assertTrue(result.isValid());
        assertEquals(2, result.citationCount());
        assertEquals(List.of("S1", "S2"), result.citedSourceIds());
        assertTrue(result.unknownSourceIds().isEmpty());
        assertTrue(result.malformedCitationTokens().isEmpty());
    }

    @Test
    void shouldDetectUnknownSourceReferences() {
        CitationIntegrity result = service.validate(
                "This claim uses an unavailable source [S3].",
                List.of("S1", "S2")
        );

        assertEquals("UNKNOWN_SOURCE", result.status());
        assertFalse(result.isValid());
        assertEquals(List.of("S3"), result.unknownSourceIds());
    }

    @Test
    void shouldDetectMissingCitations() {
        CitationIntegrity result = service.validate(
                "The retrieved document discusses vector databases.",
                List.of("S1")
        );

        assertEquals("MISSING_CITATIONS", result.status());
        assertEquals(0, result.citationCount());
        assertFalse(result.isValid());
    }

    @Test
    void shouldDetectMalformedCitationTokens() {
        CitationIntegrity result = service.validate(
                "The claim uses [S0] and [S-1].",
                List.of("S1")
        );

        assertEquals("MALFORMED_CITATION", result.status());
        assertEquals(0, result.citationCount());
        assertEquals(2, result.malformedCitationTokens().size());
    }

    @Test
    void shouldDetectMixedUnknownAndMalformedCitations() {
        CitationIntegrity result = service.validate(
                "References [S9] and [S0].",
                List.of("S1")
        );

        assertEquals("INVALID_CITATIONS", result.status());
        assertEquals(List.of("S9"), result.unknownSourceIds());
        assertEquals(List.of("[S0]"), result.malformedCitationTokens());
    }

    @Test
    void shouldCountRepeatedCitationsButReturnUniqueSourceIds() {
        CitationIntegrity result = service.validate(
                "The first claim [S1] and another claim [S1].",
                List.of("S1")
        );

        assertEquals("VALID", result.status());
        assertEquals(2, result.citationCount());
        assertEquals(List.of("S1"), result.citedSourceIds());
    }

    @Test
    void shouldHandleNullAnswer() {
        CitationIntegrity result = service.validate(
                null,
                List.of("S1")
        );

        assertEquals("MISSING_CITATIONS", result.status());
        assertEquals(0, result.citationCount());
    }

    @Test
    void shouldHandleNullAvailableSources() {
        CitationIntegrity result = service.validate(
                "A claim references [S1].",
                null
        );

        assertEquals("UNKNOWN_SOURCE", result.status());
        assertEquals(List.of("S1"), result.unknownSourceIds());
    }

    @Test
    void shouldNotTreatOrdinaryBracketedTextAsCitation() {
        CitationIntegrity result = service.validate(
                "The configuration is [enabled] and uses [production].",
                List.of("S1")
        );

        assertEquals("MISSING_CITATIONS", result.status());
        assertTrue(result.malformedCitationTokens().isEmpty());
    }
}
