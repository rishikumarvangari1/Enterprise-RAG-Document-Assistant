package com.enterprise.embeddingvectordatabase.rag;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StructuredRagOutputParserTest {

    private final StructuredRagOutputParser parser = new StructuredRagOutputParser();

    @Test
    void parseHandlesMarkdownJsonFences() {
        String raw = """
                ```json
                {
                  "answer": "Policies expire annually [S1].",
                  "foundInContext": true,
                  "confidenceScore": 0.91,
                  "citedSourceIds": ["S1"]
                }
                ```
                """;

        StructuredRagPayload payload = parser.parse(raw);

        assertNotNull(payload);
        assertEquals("Policies expire annually [S1].", payload.answer());
        assertTrue(payload.foundInContext());
        assertEquals(0.91, payload.confidenceScore());
        assertEquals(List.of("S1"), payload.citedSourceIds());
    }

    @Test
    void parseExtractsJsonObjectSurroundedByProse() {
        String raw = "Here is the structured response:\n"
                + "{\"answer\":\"MFA is mandatory [S2].\",\"foundInContext\":true,\"confidenceScore\":0.88,\"citedSourceIds\":[\"S2\"]}\n"
                + "Let me know if you need more.";

        StructuredRagPayload payload = parser.parse(raw);

        assertNotNull(payload);
        assertEquals("MFA is mandatory [S2].", payload.answer());
        assertEquals(List.of("S2"), payload.citedSourceIds());
    }

    @Test
    void parseReturnsNullForNonJsonOrBlankInput() {
        assertNull(parser.parse(null));
        assertNull(parser.parse("   "));
        assertNull(parser.parse("Just a plain sentence without JSON."));
    }

    @Test
    void indicatesAbstentionDetectsMissingEvidencePhrases() {
        assertTrue(parser.indicatesAbstention(""));
        assertTrue(parser.indicatesAbstention("I cannot answer this from the uploaded documents."));
        assertTrue(parser.indicatesAbstention("The context does not contain enough information."));
        assertFalse(parser.indicatesAbstention("Employees receive 20 PTO days [S1]."));
    }

    @Test
    void filterCitedSourcesPrefersModelIdsThenFallsBackGracefully() {
        List<StructuredCitation> all = List.of(
                new StructuredCitation("S1", "1", "hr.pdf", "excerpt 1", 0, 0.9),
                new StructuredCitation("S2", "2", "sec.pdf", "excerpt 2", 1, 0.8)
        );

        List<StructuredCitation> filtered = parser.filterCitedSources(all, List.of("S2"), List.of("S1"));
        assertEquals(1, filtered.size());
        assertEquals("S2", filtered.get(0).sourceId());

        List<StructuredCitation> fallback = parser.filterCitedSources(all, List.of("S99"), List.of());
        assertEquals(2, fallback.size());
    }

    @Test
    void parseRepairsUtf8BomAndTrailingCommasInJson() {
        String raw = "\uFEFF```JSON\n"
                + "{\n"
                + "  \"answer\": \"TLS 1.3 is required [S1].\",\n"
                + "  \"foundInContext\": true,\n"
                + "  \"confidenceScore\": 0.9,\n"
                + "  \"citedSourceIds\": [\"S1\",],\n"
                + "}\n"
                + "```";

        StructuredRagPayload payload = parser.parse(raw);

        assertNotNull(payload);
        assertEquals("TLS 1.3 is required [S1].", payload.answer());
        assertTrue(payload.foundInContext());
        assertEquals(List.of("S1"), payload.citedSourceIds());
    }
}
